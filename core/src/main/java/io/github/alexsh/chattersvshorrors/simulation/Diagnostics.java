package io.github.alexsh.chattersvshorrors.simulation;

import java.util.Arrays;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import io.github.alexsh.chattersvshorrors.navigation.HorrorCycle;

public final class Diagnostics {
    private Diagnostics() {}

    static void checkpoint(Simulation.Snapshot state) {
        long tick = state.tick();
        if (tick == 1 || tick == 5 || tick == 100 || tick == 600) {
            System.out.println("CHECKPOINT " + state);
        }
    }

    public static void main(String[] args) {
        if (Demo.accepts(args)) {
            var root = java.nio.file.Path.of(System.getProperty("assetsDir", "assets"));
            var demo = new Demo(root,args);
            boolean events = !args[0].equals("--navigation");
            long ticks = switch (args[0]) {
                case "--cycle" -> Arrays.asList(args).contains("--refill") ? 2400 : demo.frame().cycle().remainingTicks()+600;
                case "--demo" -> demo.frame().cycle().remainingTicks()+600;
                case "--tavern", "--camp", "--fishing", "--hunt" -> 2600;
                case "--boss" -> 1200;
                case "--events" -> 2100;
                default -> 600;
            };
            new Simulation(Scenario.parse(0, "EMPTY")).run(ticks, state -> {
                var old = demo.frame().cycle().phase();
                demo.tick(state.tick());
                var phase = demo.frame().cycle().phase();
                if (old!=phase) System.out.println("PHASE tick="+state.tick()+" "+old+" -> "+phase
                    +" survivors="+demo.frame().actors().size());
            });
            var cycle = demo.frame().cycle();
            if (cycle.phase()!=HorrorCycle.Phase.OFF)
                System.out.println("CYCLE phase="+cycle.phase()+" remainingTicks="+cycle.remainingTicks()
                    +" participants="+cycle.participants().size()+" arrived="+cycle.arrived().size()
                    +(cycle.boss()==null ? "" : " bossHP="+cycle.boss().hp()+"/"+cycle.boss().maxHp()));
            if (events) System.out.println("FINAL survivors="+demo.frame().actors().size()
                +" messages="+demo.frame().messages().size());
            return;
        }
        if (args.length < 2) throw new IllegalArgumentException("Usage: seed ticks [tick:ACTION ... | EMPTY]");
        long seed = Long.parseLong(args[0]);
        long ticks = Long.parseLong(args[1]);
        Scenario scenario = Scenario.parse(seed, Arrays.copyOfRange(args, 2, args.length));
        System.out.println(scenario.replayInput());
        var simulation = new Simulation(scenario);
        simulation.run(ticks, Diagnostics::checkpoint);
        System.out.println("FINAL seed=" + seed + " " + simulation.snapshot());
    }
}
