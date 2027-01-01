package io.github.alexsh.chattersvshorrors.simulation;

import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;

public final class LiveSession implements AutoCloseable {
    private final Simulation simulation;
    private final Thread worker;
    private volatile boolean failed;

    public boolean failed() { return failed; }

    LiveSession(Simulation simulation, Consumer<Simulation.Snapshot> observer) {
        this.simulation = simulation;
        worker = Thread.ofPlatform().daemon().name("simulation").start(() -> {
            long previous = System.nanoTime();
            while (!Thread.currentThread().isInterrupted()) {
                long now = System.nanoTime();
                try {
                    simulation.advance(now - previous, observer);
                } catch (RuntimeException | Error failure) {
                    failed = true;
                    throw failure;
                }
                previous = now;
                long remaining = simulation.untilNextTick() - (System.nanoTime() - now);
                if (remaining > 0) LockSupport.parkNanos(remaining);
            }
        });
    }

    public static LiveSession forDemo(io.github.alexsh.chattersvshorrors.navigation.Demo demo) {
        return new LiveSession(new Simulation(Scenario.parse(0, "EMPTY")), state -> demo.tick(state.tick()));
    }

    public static LiveSession start(String... args) {
        if (args.length == 0) {
            return new LiveSession(new Simulation(Scenario.parse(0, "EMPTY")), ignored -> {});
        }
        Scenario scenario = Scenario.parse(Long.parseLong(args[0]), java.util.Arrays.copyOfRange(args, 1, args.length));
        System.out.println(scenario.replayInput());
        long start = System.nanoTime();
        return new LiveSession(new Simulation(scenario), snapshot -> {
            Diagnostics.checkpoint(snapshot);
            if (snapshot.tick() % 10 == 0) {
                System.out.println("CLOCK elapsedMs=" + (System.nanoTime() - start) / 1_000_000 + " tick=" + snapshot.tick());
            }
        });
    }

    public Simulation.Snapshot snapshot() {
        return simulation.snapshot();
    }

    boolean isRunning() {
        return worker.isAlive();
    }

    @Override public void close() {
        worker.interrupt();
        boolean interrupted = false;
        while (worker.isAlive()) {
            try {
                worker.join();
            } catch (InterruptedException e) {
                interrupted = true;
            }
        }
        if (interrupted) Thread.currentThread().interrupt();
    }
}
