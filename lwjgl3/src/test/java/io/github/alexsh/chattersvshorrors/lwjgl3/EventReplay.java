package io.github.alexsh.chattersvshorrors.lwjgl3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import io.github.alexsh.chattersvshorrors.Main;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.simulation.LiveSession;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

// Optional desktop check. The normal Gradle test task never opens a window.
public final class EventReplay extends Main {
    private final String language;
    private final Set<String> captures = new HashSet<>();
    private Demo window, reference;
    private int tick;

    private EventReplay(String language) {
        super("--events",language);
        this.language = language;
    }

    @Override protected LiveSession startDemo(Demo demo) {
        window = demo;
        reference = new Demo(Path.of("").toAbsolutePath(),new String[]{"--events",language});
        return null;
    }

    @Override protected long renderNanos() { return tick*100_000_000L; }

    @Override public void render() {
        for (int step=0;step<5 && tick<2100;step++) {
            reference.tick(++tick);
            window.tick(tick);
            var a = window.frame();
            var b = reference.frame();
            if (!a.labels().equals(b.labels()) || !a.messages().equals(b.messages()) || !a.actors().equals(b.actors()))
                throw new AssertionError("Replay mismatch at tick "+tick);
            if (!a.flashes().isEmpty()) break;
        }
        super.render();
        if (tick==5) capture("start");
        for (var flash : window.frame().flashes()) {
            if (tick-flash.tick()==3) capture(flash.effect().id());
        }
        if (tick==2100) {
            capture("end");
            System.out.println("Verified "+tick+" ticks, "+language+", captures="+captures);
            Gdx.app.exit();
        }
    }

    private void capture(String name) {
        if (!captures.add(name)) return;
        var image = Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try {
            var path = Path.of(System.getProperty("captures"),language+"-"+name+".png");
            PixmapIO.writePNG(Gdx.files.absolute(path.toString()),image,-1,true);
        } finally {
            image.dispose();
        }
    }

    public static void main(String[] args) {
        var config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1600,900);
        config.setTitle("ChattersVsHorrors — Event replay");
        config.disableAudio(true);
        config.useVsync(false);
        config.setForegroundFPS(0);
        var replay = new EventReplay(args.length==0 ? "RU" : args[0]);
        new Lwjgl3Application(replay,config);
        if (replay.tick!=2100) throw new AssertionError("Replay interrupted");
    }
}
