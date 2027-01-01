package io.github.alexsh.chattersvshorrors.lwjgl3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.*;
import io.github.alexsh.chattersvshorrors.Main;
import io.github.alexsh.chattersvshorrors.characters.*;
import io.github.alexsh.chattersvshorrors.events.*;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.simulation.LiveSession;
import java.nio.file.*;
import java.util.*;

public final class SaveReplay extends Main {
    private final CharacterSave isolated;
    private final String[] inputs;
    private Demo live, reference;
    private boolean closed;
    private boolean ordinaryDemo() { return inputs.length>0 && !List.of(inputs).contains("--save"); }

    private SaveReplay(CharacterSave save,String... args) {
        super(args);
        inputs = args;
        isolated = save;
    }

    @Override protected boolean interactive() { return false; }

    @Override protected CharacterSave saveFile(Path assets) {
        if (ordinaryDemo()) throw new AssertionError("Ordinary demo accessed save");
        return isolated;
    }

    @Override protected LiveSession startDemo(Demo demo) {
        live = demo;
        Path root = Path.of("").toAbsolutePath();
        var events = EventData.load(root,false);
        reference = new Demo(root,inputs,Catalog.load(root,false),events,Combat.load(root,false),
            BossData.load(root,events,false),ordinaryDemo() ? null : isolated,live::seed);
        if (live.living().size()!=(ordinaryDemo() ? 2 : 15) || !live.living().equals(reference.living())
                || !live.frame().actors().equals(reference.frame().actors()))
            throw new AssertionError("Unexpected starting roster");
        return super.startDemo(live);
    }

    @Override public void render() {
        super.render();
        if (closed || live.frame().tick()<4) return;
        var window = ((Lwjgl3Graphics)Gdx.graphics).getWindow();
        if (!window.getWindowListener().closeRequested()) throw new AssertionError("Close rejected");
        closed = true;
        for (long tick=1;tick<=live.frame().tick();tick++) reference.tick(tick);
        if (!live.living().equals(reference.living()) || !live.frame().actors().equals(reference.frame().actors())
                || !live.frame().labels().equals(reference.frame().labels()))
            throw new AssertionError("Window and headless simulation diverged");
        window.closeWindow();
    }

    private void runWindow() {
        var config = Lwjgl3Launcher.configuration(this);
        config.disableAudio(true);
        config.setTitle("ChattersVsHorrors — Save verification");
        new Lwjgl3Application(this,config);
        if (!closed || (!ordinaryDemo() && !isolated.read(Path.of("").toAbsolutePath()).orElseThrow().equals(live.living())))
            throw new AssertionError("Save differs from last completed tick");
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("cvh-save-replay");
        var save = new CharacterSave(dir.resolve("characters.json"));
        new SaveReplay(save,"--demo","15","--save").runWindow();
        byte[] before = Files.readAllBytes(save.file());
        new SaveReplay(save,"--demo","2").runWindow();
        if (!Arrays.equals(before,Files.readAllBytes(save.file()))) throw new AssertionError("Ordinary demo wrote save");
        new SaveReplay(save).runWindow();
        new SaveReplay(save,"--demo","1","--save").runWindow();
        Files.delete(save.file());
        Files.delete(dir);
        System.out.println("Verified three save sessions, isolated ordinary demo and headless replays");
    }
}
