package io.github.alexsh.chattersvshorrors.simulation;

import java.util.Arrays;

public final class Diagnostics {
    private Diagnostics() {}

    static void checkpoint(Simulation.Snapshot state) {
        long tick = state.tick();
        if (tick == 1 || tick == 5 || tick == 100 || tick == 600) {
            System.out.println("CHECKPOINT " + state);
        }
    }

    public static void main(String[] args) {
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
