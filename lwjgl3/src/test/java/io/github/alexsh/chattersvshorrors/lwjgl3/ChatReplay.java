package io.github.alexsh.chattersvshorrors.lwjgl3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.*;
import com.badlogic.gdx.graphics.*;
import io.github.alexsh.chattersvshorrors.Main;
import io.github.alexsh.chattersvshorrors.characters.*;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.events.*;
import io.github.alexsh.chattersvshorrors.simulation.LiveSession;
import io.github.alexsh.chattersvshorrors.twitch.Irc;
import java.nio.file.*;

public final class ChatReplay extends Main {
    private final Path dir;
    private Demo world, reference;
    private int tick;

    private ChatReplay(Path dir) { this.dir = dir; }
    @Override protected Path chatSettingsFile(Path assets) { return dir.resolve("settings.json"); }
    @Override protected CharacterSave saveFile(Path assets) { return new CharacterSave(dir.resolve("characters.json")); }

    @Override protected LiveSession startDemo(Demo demo) {
        world = demo;
        Path root = Path.of("").toAbsolutePath();
        var events = EventData.load(root,false);
        reference = new Demo(root,new String[0],Catalog.load(root,false),events,Combat.load(root,false),
            BossData.load(root,events,false),saveFile(root),world::seed);
        return null;
    }

    private void capture(String name) {
        var image = Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try {
            var path = Path.of(System.getProperty("captures"),name+".png");
            PixmapIO.writePNG(Gdx.files.absolute(path.toString()),image,-1,true);
        } finally { image.dispose(); }
    }

    @Override public void render() {
        var input = Gdx.input.getInputProcessor();
        if (tick==0) input.touchDown(24,876,0,0);
        if (tick==1) {
            input.touchDown(1000,428,0,0);
            input.touchDown(980,476,0,0);
            for (char c : "02:00".toCharArray()) input.keyTyped(c);
            input.touchDown(980,526,0,0);
            for (char c : "30".toCharArray()) input.keyTyped(c);
            reference.autoJoinLimit(30);
            input.touchDown(950,700,0,0);
            reference.timer(120);
            reference.language(true);
        }
        for (int step=0;step<4;step++) {
            tick++;
            if (tick<=16) {
                var message = new Irc.Input(tick==16 ? "Guest1" : "Guest"+tick,
                    tick==16 ? Irc.Action.FISH : Irc.Action.CHAT);
                world.receive(message);
                reference.receive(message);
            }
            world.tick(tick);
            reference.tick(tick);
            if (tick==17 && world.living().size()!=15) throw new AssertionError("Auto-join edit failed");
            if (!world.frame().actors().equals(reference.frame().actors())
                    || !world.frame().labels().equals(reference.frame().labels())
                    || !world.frame().messages().equals(reference.frame().messages()))
                throw new AssertionError("Chat replay mismatch at "+tick);
            if (tick==1) break;
        }
        super.render();
        if (tick==1) capture("settings");
        if (tick==401) {
            capture("game");
            if (!world.english()) throw new AssertionError("Language switch failed");
            if (world.frame().cycle().seconds()!=81) throw new AssertionError("Timer edit failed");
            input.keyDown(Input.Keys.F2);
            input.touchDown(630,700,0,0);
        } else if (tick==405) {
            capture("confirm");
            input.touchDown(936,500,0,0);
            reference.resetHeroes();
        } else if (tick==409) {
            if (!world.living().isEmpty()) throw new AssertionError("Reset failed");
            Gdx.app.exit();
        }
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("cvh-chat");
        var config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1600,900);
        config.disableAudio(true);
        config.useVsync(false);
        config.setForegroundFPS(0);
        new Lwjgl3Application(new ChatReplay(dir),config);
        Files.delete(dir.resolve("settings.json"));
        Files.delete(dir);
        System.out.println("Verified chat panel and 409 ticks offline");
    }
}
