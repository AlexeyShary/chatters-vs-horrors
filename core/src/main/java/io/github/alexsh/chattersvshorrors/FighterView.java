package io.github.alexsh.chattersvshorrors;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.navigation.Point;
import io.github.alexsh.chattersvshorrors.events.Combat;
import io.github.alexsh.chattersvshorrors.events.BossData;
import io.github.alexsh.chattersvshorrors.navigation.BossBattle;
import java.nio.file.Path;
import java.util.*;

final class FighterView {
    record Clip(TextureRegion[][] frames, int fps, boolean loop) {
        TextureRegion at(int direction,double seconds) {
            var row = frames[frames.length==1 ? 0 : direction];
            long frame = (long)(seconds*fps);
            return row[(int)(loop ? frame%row.length : Math.min(frame,row.length-1))];
        }
    }

    private record Pose(int id, Point feet, TextureRegion region) {
        void draw(SpriteBatch batch) {
            batch.draw(region,(float)feet.x()-region.getRegionWidth()/2f,(float)feet.y());
        }
    }

    private record Clips(Clip walk, Clip idle, Clip fish, Clip celebrating, Clip death, Clip seeking, Clip attack, Clip drink) {}
    private final Map<String,Clips> sets = new HashMap<>();
    private final List<Pose> poses = new ArrayList<>();
    private int cursor;
    private TextureRegion portrait;

    TextureRegion portrait() { return portrait; }

    FighterView(Path assets, Catalog catalog, Demo.Frame initial, List<Texture> textures,Combat combat,BossData bosses) {
        var sprites = new java.util.LinkedHashSet<String>();
        catalog.jobs().forEach(job -> sprites.add(job.spriteSet()));
        initial.actors().forEach(actor -> sprites.add(actor.spriteSet()));
        for (String set : sprites) {
            sets.computeIfAbsent(set, key -> {
                Path dir = assets.resolve(key);
                var manifest = new JsonReader().parse(new FileHandle(dir.resolve("animations.json").toFile()));
                return new Clips(clip(dir,manifest,"walk",textures),clip(dir,manifest,"idle",textures),
                    clip(dir,manifest,"fish",textures),clip(dir,manifest,"celebrating",textures),
                    clip(dir,manifest,"death",textures),clip(dir,manifest,"seeking",textures),
                    clip(dir,manifest,"attack",textures),clip(dir,manifest,"drink",textures));
            });
        }
        for (var boss : bosses.bosses()) {
            sets.computeIfAbsent(boss.sprites(),key -> {
                Path dir = assets.resolve(key);
                var manifest = new JsonReader().parse(new FileHandle(dir.resolve("animations.json").toFile()));
                return new Clips(null,clip(dir,manifest,"idle",textures),null,null,clip(dir,manifest,"death",textures),
                    null,clip(dir,manifest,"attack",textures),null);
            });
        }
        for (var monster : combat.monsters()) {
            sets.computeIfAbsent(monster.sprites(),key -> {
                Path dir = assets.resolve(key);
                var manifest = new JsonReader().parse(new FileHandle(dir.resolve("animations.json").toFile()));
                return new Clips(clip(dir,manifest,"walk",textures),clip(dir,manifest,"idle",textures),
                    null,null,clip(dir,manifest,"death",textures),null,clip(dir,manifest,"attack",textures),null);
            });
        }
    }

    private static Clip clip(Path dir, JsonValue manifest, String name, List<Texture> textures) {
        int w = manifest.getInt("frameWidth"), h = manifest.getInt("frameHeight");
        var data = manifest.require("animations").require(name);
        var file = dir.resolve(data.getString("file"));
        var texture = new Texture(new FileHandle(file.toFile()));
        textures.add(texture);
        int fps = data.getInt("fps");
        int directions = data.getInt("directions");
        if (w<=0 || h<=0 || fps<=0 || (directions!=1 && directions!=4)
            || texture.getWidth()!=w*data.getInt("frames") || texture.getHeight()!=h*directions)
            throw new IllegalArgumentException("Invalid fighter animation "+file);
        texture.setFilter(Texture.TextureFilter.Nearest,Texture.TextureFilter.Nearest);
        return new Clip(TextureRegion.split(texture,w,h),fps,!name.equals("death"));
    }

    private Clip action(Clips clips,boolean walking,double seconds,int id,Demo.Frame frame) {
        if (walking) return clips.walk();
        Clip attack = clips.attack();
        if (seconds*attack.fps()<attack.frames()[0].length
            && frame.combat().hits().stream().anyMatch(hit -> hit.attacker()==id)) return attack;
        return clips.idle();
    }

    void prepare(Demo.Frame frame) {
        poses.clear();
        cursor = 0;
        double fraction = Math.clamp((System.nanoTime()-frame.published())/100_000_000d,0,1);
        for (var actor : frame.actors()) {
            Clips clips = sets.get(actor.spriteSet());
            double seconds = (frame.tick()-actor.since()+fraction)/10;
            Clip clip = switch (frame.labels().get(actor.id()).state()) {
                case FISHING -> clips.fish();
                case CELEBRATING -> clips.celebrating();
                case SEEKING -> clips.seeking();
                case DRINKING -> clips.drink();
                case PVE_COMBAT, PVP_COMBAT, BOSS_COMBAT -> action(clips,actor.walking(),seconds,actor.id(),frame);
                default -> actor.walking() ? clips.walk() : clips.idle();
            };
            poses.add(new Pose(actor.id(),actor.position(fraction),clip.at(actor.direction(),seconds)));
        }
        for (var enemy : frame.combat().enemies()) {
            double seconds = (frame.tick()-enemy.since()+fraction)/10;
            var clip = action(sets.get(enemy.sprites()),enemy.walking(),seconds,enemy.id(),frame);
            poses.add(new Pose(enemy.id(),enemy.feet(),clip.at(enemy.direction(),seconds)));
        }
        portrait = null;
        var boss = frame.cycle().boss();
        if (boss!=null) {
            var clips = sets.get(boss.sprites());
            var clip = boss.warning()==null ? clips.idle() : clips.attack();
            portrait = clip.at(0,(frame.tick()-boss.since()+fraction)/10);
            poses.add(new Pose(BossBattle.ID,boss.feet(),portrait));
        }
        for (var body : frame.corpses()) {
            var clip = sets.get(body.spriteSet()).death();
            double seconds = (frame.tick()-body.since()+fraction)/10;
            poses.add(new Pose(body.id(),body.feet(),clip.at(0,seconds)));
        }
        poses.sort(Comparator.comparingDouble((Pose p) -> p.feet.y()).reversed()
            .thenComparingInt(Pose::id));
    }

    // Merge the moving actors into the already sorted static layer. Map objects win ties.
    void drawAbove(SpriteBatch batch, double y) {
        while (cursor<poses.size() && poses.get(cursor).feet.y()>y) poses.get(cursor++).draw(batch);
    }
}
