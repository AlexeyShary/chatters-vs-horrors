package io.github.alexsh.chattersvshorrors;

import io.github.alexsh.chattersvshorrors.simulation.LiveSession;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.navigation.HorrorCycle;
import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.events.EventData;
import io.github.alexsh.chattersvshorrors.events.Combat;
import io.github.alexsh.chattersvshorrors.events.BossData;
import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;

import io.github.alexsh.chattersvshorrors.characters.CharacterSave;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Main extends ApplicationAdapter {
    private static final Demo.Frame EMPTY = new Demo.Frame(0,0,List.of(),java.util.Map.of(),List.of(),List.of(),List.of(),Demo.CombatFrame.EMPTY,HorrorCycle.Snapshot.OFF,java.util.Map.of());
    private record Draw(WorldMap.Placement item, TextureRegion[] regions) {}

    private final List<Texture> textures = new ArrayList<>();
    private final List<Draw> scene = new ArrayList<>();
    private SpriteBatch batch;
    private FitViewport viewport;
    private long start;
    private boolean drawable;
    private final String[] arguments;
    private LiveSession session;
    private Demo demo;
    private CharacterSave save;
    private FighterView fighters;
    private Overlay overlay;
    private TwitchPanel twitch;
    private boolean english;

    protected Path chatSettingsFile(Path assets) { return assets.resolveSibling("config/settings.json"); }

    protected boolean interactive() { return arguments.length==0; }

    protected CharacterSave saveFile(Path assets) {
        return new CharacterSave(assets.resolveSibling("save/characters.json"));
    }

    public void closeRequested() {
        if (session==null || save==null) return;
        session.close();
        if (session.failed()) {
            System.err.println("Simulation failed, preserving "+save.file());
            return;
        }
        try {
            save.write(demo.living());
        } catch (java.io.IOException | RuntimeException e) {
            System.err.println("Cannot save "+save.file()+": "+e.getMessage());
        }
        save = null;
    }

    public Main(String... arguments) {
        this.arguments = arguments.clone();
    }

    static Path mapPath(Path workingDirectory) {
        Path assets = workingDirectory.resolve("assets");
        return (Files.isDirectory(assets) ? assets : workingDirectory).resolve("maps/world.tmx");
    }

    @Override
    public void create() {
        String launcher = System.getProperty("jpackage.app-path");
        Path root = launcher == null ? Path.of("").toAbsolutePath() : Path.of(launcher).getParent();
        Path file = mapPath(root);
        Path assets = file.getParent().getParent();
        Catalog catalog = Catalog.load(assets,true);
        EventData data = EventData.load(assets,true);
        Combat combat = Combat.load(assets,true);
        var bosses = BossData.load(assets,data,true);
        if (arguments.length==0 || List.of(arguments).contains("--save")) save = saveFile(assets);
        if (save!=null || Demo.accepts(arguments)) {
            demo = new Demo(assets,arguments,catalog,data,combat,bosses,save);
            english = demo.english();
        }
        WorldMap map = WorldLoader.load(file);
        try {
            viewport = new FitViewport(WorldMap.WIDTH, WorldMap.HEIGHT);
            batch = new SpriteBatch();
            overlay = new Overlay(data,textures,Overlay.Settings.load(assets.resolveSibling("config/settings.json")));
            var sheets = new java.util.HashMap<WorldMap.Atlas, TextureRegion[]>();
            for (var atlas : map.atlases()) sheets.put(atlas, loadSheet(atlas));
            for (var item : map.placements()) scene.add(new Draw(item, sheets.get(item.tile().atlas())));
            start = System.nanoTime();
            if (demo == null) {
                session = LiveSession.start(arguments);
            } else {
                fighters = new FighterView(assets, catalog, demo.frame(), textures,combat,bosses);
                if (interactive()) twitch = new TwitchPanel(chatSettingsFile(assets),demo,overlay,viewport);
                session = startDemo(demo);
            }
        } catch (RuntimeException e) {
            dispose();
            throw e;
        }
    }

    protected LiveSession startDemo(Demo demo) {
        return LiveSession.forDemo(demo);
    }

    private TextureRegion[] loadSheet(WorldMap.Atlas atlas) {
        try {
            Texture texture = new Texture(new FileHandle(atlas.image().toFile()));
            textures.add(texture);
            texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            if (texture.getWidth() != atlas.columns() * atlas.width()
                || texture.getHeight() / atlas.height() * atlas.columns() < atlas.count()) {
                throw new IllegalArgumentException("Image does not match TSX grid");
            }
            TextureRegion[] regions = new TextureRegion[atlas.count()];
            for (int i = 0; i < regions.length; i++) {
                regions[i] = new TextureRegion(texture, i % atlas.columns() * atlas.width(),
                    i / atlas.columns() * atlas.height(), atlas.width(), atlas.height());
            }
            return regions;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Cannot load " + atlas.image() + ": " + e.getMessage(), e);
        }
    }

    @Override
    public void resize(int width, int height) {
        drawable = width > 0 && height > 0;
        if (drawable) viewport.update(width, height, true);
    }

    @Override
    public void render() {
        if (!drawable) return;
        ScreenUtils.clear(0, 0, 0, 1);
        batch.setProjectionMatrix(viewport.getCamera().combined);
        long millis = (System.nanoTime() - start) / 1_000_000;
        var frame = demo==null ? EMPTY : demo.frame();
        if (fighters != null) fighters.prepare(frame);
        batch.begin();
        boolean warnings = frame.cycle().boss()!=null && frame.cycle().boss().warning()!=null;
        for (Draw draw : scene) {
            var item = draw.item();
            if (warnings && (item.layer().equals("YSort") || item.layer().equals("Foreground"))) {
                overlay.telegraph(batch,frame);
                warnings = false;
            }
            if (fighters != null) {
                if (item.layer().equals("YSort")) fighters.drawAbove(batch, item.y());
                if (item.layer().equals("Foreground")) fighters.drawAbove(batch, Double.NEGATIVE_INFINITY);
            }
            batch.draw(draw.regions()[item.tile().frameAt(millis)], item.x(), item.y(), item.width(), item.height());
        }
        if (warnings) overlay.telegraph(batch,frame);
        if (fighters != null) fighters.drawAbove(batch, Double.NEGATIVE_INFINITY);
        overlay.draw(batch,frame,twitch==null ? english : twitch.english(),renderNanos(),fighters==null ? null : fighters.portrait());
        if (twitch!=null) twitch.draw(batch);
        batch.end();
    }

    protected long renderNanos() { return System.nanoTime(); }

    @Override
    public void dispose() {
        if (twitch!=null) twitch.close();
        twitch = null;
        if (session != null) session.close();
        session = null;
        scene.clear();
        if (overlay!=null) overlay.dispose();
        textures.forEach(Texture::dispose);
        textures.clear();
        if (batch != null) batch.dispose();
        batch = null;
    }
}
