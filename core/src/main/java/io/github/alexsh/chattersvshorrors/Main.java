package io.github.alexsh.chattersvshorrors;

import io.github.alexsh.chattersvshorrors.simulation.LiveSession;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.characters.Catalog;
import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Main extends ApplicationAdapter {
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
    private FighterView fighters;

    public Main(String... arguments) {
        this.arguments = arguments.clone();
    }

    static Path mapPath(Path workingDirectory) {
        Path assets = workingDirectory.resolve("assets");
        return (Files.isDirectory(assets) ? assets : workingDirectory).resolve("maps/world.tmx");
    }

    @Override
    public void create() {
        Path file = mapPath(Path.of("").toAbsolutePath());
        Path assets = file.getParent().getParent();
        Catalog catalog = Catalog.load(assets,true);
        if (arguments.length > 0 && arguments[0].equals("--demo")) demo = new Demo(assets, arguments, catalog);
        WorldMap map = WorldLoader.load(file);
        try {
            viewport = new FitViewport(WorldMap.WIDTH, WorldMap.HEIGHT);
            batch = new SpriteBatch();
            var sheets = new java.util.HashMap<WorldMap.Atlas, TextureRegion[]>();
            for (var atlas : map.atlases()) sheets.put(atlas, loadSheet(atlas));
            for (var item : map.placements()) scene.add(new Draw(item, sheets.get(item.tile().atlas())));
            start = System.nanoTime();
            if (demo == null) {
                session = LiveSession.start(arguments);
            } else {
                fighters = new FighterView(assets, demo.frame(), textures);
                session = LiveSession.forDemo(demo);
            }
        } catch (RuntimeException e) {
            dispose();
            throw e;
        }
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
        if (fighters != null) fighters.prepare(demo.frame());
        batch.begin();
        for (Draw draw : scene) {
            var item = draw.item();
            if (fighters != null) {
                if (item.layer().equals("YSort")) fighters.drawAbove(batch, item.y());
                if (item.layer().equals("Foreground")) fighters.drawAbove(batch, Double.NEGATIVE_INFINITY);
            }
            batch.draw(draw.regions()[item.tile().frameAt(millis)], item.x(), item.y(), item.width(), item.height());
        }
        if (fighters != null) fighters.drawAbove(batch, Double.NEGATIVE_INFINITY);
        batch.end();
    }

    @Override
    public void dispose() {
        if (session != null) session.close();
        session = null;
        scene.clear();
        textures.forEach(Texture::dispose);
        textures.clear();
        if (batch != null) batch.dispose();
        batch = null;
    }
}
