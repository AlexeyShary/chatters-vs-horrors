package io.github.alexsh.chattersvshorrors;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.navigation.Point;
import java.nio.file.Path;
import java.util.*;

final class FighterView {
    private record Clip(TextureRegion[][] frames, int fps) {}
    private record Pose(Demo.Actor actor, Point feet, TextureRegion region) {
        void draw(SpriteBatch batch) {
            batch.draw(region,(float)feet.x()-region.getRegionWidth()/2f,(float)feet.y());
        }
    }

    private record Clips(Clip walk, Clip idle) {}
    private final Map<String,Clips> sets = new HashMap<>();
    private final List<Pose> poses = new ArrayList<>();
    private int cursor;

    FighterView(Path assets, Demo.Frame initial, List<Texture> textures) {
        for (var actor : initial.actors()) {
            sets.computeIfAbsent(actor.spriteSet(), key -> {
                Path dir = assets.resolve(key);
                var manifest = new JsonReader().parse(new FileHandle(dir.resolve("animations.json").toFile()));
                return new Clips(clip(dir,manifest,"walk",textures),clip(dir,manifest,"idle",textures));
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
        if (w<=0 || h<=0 || fps<=0 || data.getInt("directions")!=4
            || texture.getWidth()!=w*data.getInt("frames") || texture.getHeight()!=h*4)
            throw new IllegalArgumentException("Invalid fighter animation "+file);
        texture.setFilter(Texture.TextureFilter.Nearest,Texture.TextureFilter.Nearest);
        return new Clip(TextureRegion.split(texture,w,h),fps);
    }

    void prepare(Demo.Frame frame) {
        poses.clear();
        cursor = 0;
        double fraction = Math.clamp((System.nanoTime()-frame.published())/100_000_000d,0,1);
        for (var actor : frame.actors()) {
            Clips clips = sets.get(actor.spriteSet());
            Clip clip = actor.walking() ? clips.walk() : clips.idle();
            var row = clip.frames()[actor.direction()];
            double seconds = (frame.tick()-actor.since()+fraction)/10;
            var region = row[(int)((long)(seconds*clip.fps())%row.length)];
            poses.add(new Pose(actor,actor.position(fraction),region));
        }
        poses.sort(Comparator.comparingDouble((Pose p) -> p.feet.y()).reversed()
            .thenComparingInt(p -> p.actor.id()));
    }

    // Merge the moving actors into the already sorted static layer. Map objects win ties.
    void drawAbove(SpriteBatch batch, double y) {
        while (cursor<poses.size() && poses.get(cursor).feet.y()>y) poses.get(cursor++).draw(batch);
    }
}
