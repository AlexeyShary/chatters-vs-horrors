package io.github.alexsh.chattersvshorrors.simulation;

import java.util.Arrays;
import io.github.alexsh.chattersvshorrors.navigation.Demo;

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
                case "--cycle", "--demo" -> demo.frame().cycle().remainingTicks()+600;
                case "--tavern", "--camp", "--fishing", "--hunt" -> 2600;
                case "--events" -> 2100;
                default -> 600;
            };
            new Simulation(Scenario.parse(0, "EMPTY")).run(ticks, state -> demo.tick(state.tick()));
            if (demo.frame().cycle().phase()!=io.github.alexsh.chattersvshorrors.navigation.HorrorCycle.Phase.OFF)
                System.out.println("CYCLE "+demo.frame().cycle());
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
