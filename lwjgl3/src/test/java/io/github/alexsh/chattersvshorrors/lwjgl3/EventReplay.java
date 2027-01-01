package io.github.alexsh.chattersvshorrors.lwjgl3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import io.github.alexsh.chattersvshorrors.Main;
import io.github.alexsh.chattersvshorrors.events.Attempt;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.navigation.BossBattle;
import io.github.alexsh.chattersvshorrors.simulation.LiveSession;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

// Optional desktop check. The normal Gradle test task never opens a window.
public final class EventReplay extends Main {
    private final String language;
    private final String mode;
    private final String[] inputs;
    private long limit;
    private final Set<String> captures = new HashSet<>();
    private Demo window, reference;
    private long tick;
    private Demo.Corpse firstDeath;

    private EventReplay(String language,String[] inputs) {
        super(inputs);
        this.language = language;
        this.inputs = inputs;
        this.mode = inputs[0];
        limit = mode.equals("--boss") ? 1200 : mode.equals("--events") ? 2100 : 2600;
    }

    @Override protected LiveSession startDemo(Demo demo) {
        window = demo;
        reference = new Demo(Path.of("").toAbsolutePath(),inputs);
        if (mode.equals("--cycle") || mode.equals("--demo"))
            limit = mode.equals("--cycle") && java.util.Arrays.asList(inputs).contains("--refill")
                ? 2400 : demo.frame().cycle().remainingTicks()+600;
        return null;
    }

    @Override protected long renderNanos() { return tick*100_000_000L; }

    @Override public void render() {
        for (int step=0;step<5 && tick<limit;step++) {
            var phase = window.frame().cycle().phase();
            reference.tick(++tick);
            window.tick(tick);
            var a = window.frame();
            var b = reference.frame();
            if (!a.cycle().equals(b.cycle()) || !a.labels().equals(b.labels()) || !a.attributes().equals(b.attributes())
                || !a.messages().equals(b.messages()) || !a.actors().equals(b.actors())
                || !a.corpses().equals(b.corpses()) || !a.flashes().equals(b.flashes()) || !a.combat().equals(b.combat()))
                throw new AssertionError("Replay mismatch at tick "+tick);
            if (!a.flashes().isEmpty() || a.cycle().phase()!=phase || tick%50==0) break;
        }
        super.render();
        if (tick==5) capture("start");
        switch (window.frame().cycle().phase()) {
            case ALERT -> {
                capture("alert");
                if (window.frame().cycle().seconds()<=10) capture("march");
            }
            case BATTLE -> {
                capture("battle");
                var warning = window.frame().cycle().boss().warning();
                if (warning!=null && tick-warning.start()>=warning.attack().warning()/2) capture(warning.attack().id());
            }
            case PEACE -> {
                if (window.frame().corpses().stream().anyMatch(c -> c.id()==BossBattle.ID && tick-c.since()>=9))
                    capture("victory");
                if (captures.contains("victory") && window.frame().labels().values().stream()
                    .anyMatch(l -> l.state()==Attempt.State.RESTING)) capture("return");
            }
            default -> {}
        }
        if (mode.equals("--demo") || mode.equals("--hunt")) {
            var frame = window.frame();
            if (frame.labels().values().stream().anyMatch(l -> l.state()==Attempt.State.SEEKING)) capture("seeking");
            if (!frame.combat().enemies().isEmpty()) capture("battle");
            for (var hit : frame.combat().hits()) capture(hit.damage()==0 ? "dodge" : "damage");
            if (frame.corpses().stream().anyMatch(c -> c.id()<0 && c.id()!=BossBattle.ID && tick-c.since()>=9)) capture("ghoul");
            if (frame.labels().values().stream().anyMatch(l -> l.state()==Attempt.State.RESTING)) capture("camp");
        }
        if (mode.equals("--tavern")) {
            var frame = window.frame();
            var labels = frame.labels().values();
            if (labels.stream().filter(l -> l.state()==Attempt.State.DRINKING).count()>=15) capture("drinking");
            if (labels.stream().filter(l -> l.state()==Attempt.State.PVP_COMBAT).count()==4) capture("pairs");
            if (!frame.combat().hits().isEmpty()) capture("brawl");
            if (labels.stream().anyMatch(l -> l.state()==Attempt.State.RESTING)) capture("rest");
        }
        if (mode.equals("--fishing")) {
            var frame = window.frame();
            if (firstDeath!=null && !frame.corpses().contains(firstDeath)) capture("expired");
            if (frame.labels().values().stream().filter(l -> l.state()==Attempt.State.FISHING).count()>=10)
                capture("fishing");
            if (frame.labels().values().stream().anyMatch(l -> l.state()==Attempt.State.CELEBRATING))
                capture("celebrating");
            if (frame.labels().values().stream().anyMatch(l -> l.state()==Attempt.State.RESTING))
                capture("camp");
            for (var body : frame.corpses()) {
                if (firstDeath==null) firstDeath = body;
                if (frame.actors().stream().anyMatch(a -> a.feet().equals(body.feet()))) capture("reuse");
                if (tick-body.since()>=15) capture("body");
            }
        }
        if (mode.equals("--camp")) {
            long resting = window.frame().labels().values().stream()
                .filter(l -> l.state()==Attempt.State.RESTING).count();
            if (resting==30) capture("arrival");
            if (tick==135) capture("healing");
            if (tick==205) capture("departure");
            if (tick>1200 && resting>0) capture("return");
        }
        for (var flash : window.frame().flashes()) {
            if (tick-flash.tick()==3) capture(flash.effect().id());
        }
        if (tick==limit) {
            capture("end");
            System.out.println("Verified "+tick+" ticks, "+language+", captures="+captures);
            Gdx.app.exit();
        }
    }

    private void capture(String name) {
        if (!captures.add(name)) return;
        var image = Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try {
            String prefix = mode.equals("--events") ? "" : mode.substring(2)+"-";
            var path = Path.of(System.getProperty("captures"),prefix+language+"-"+name+".png");
            PixmapIO.writePNG(Gdx.files.absolute(path.toString()),image,-1,true);
        } finally {
            image.dispose();
        }
    }

    public static void main(String[] args) {
        if (java.util.Arrays.asList(args).contains("--save"))
            throw new IllegalArgumentException("Use verifySave for isolated save checks");
        var config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1600,900);
        config.setTitle("ChattersVsHorrors — Event replay");
        config.disableAudio(true);
        config.useVsync(false);
        config.setForegroundFPS(0);
        String language = args.length==0 ? "RU" : args[0];
        String mode = args.length>1 ? args[1] : "--events";
        String[] inputs = mode.equals("--demo")
            ? (args.length>2 ? java.util.Arrays.copyOfRange(args,1,args.length) : new String[]{mode,"30","42"})
            : java.util.Arrays.copyOf(args,Math.max(2,args.length));
        if (!mode.equals("--demo")) {
            inputs[0] = mode;
            inputs[1] = language;
        }
        var replay = new EventReplay(language,inputs);
        new Lwjgl3Application(replay,config);
        if (replay.tick!=replay.limit) throw new AssertionError("Replay interrupted");
    }
}
