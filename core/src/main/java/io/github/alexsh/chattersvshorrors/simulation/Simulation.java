package io.github.alexsh.chattersvshorrors.simulation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.Consumer;

import static io.github.alexsh.chattersvshorrors.simulation.Scenario.*;

/** Single writer. Observers only see immutable results of completed ticks. */
public final class Simulation {
    static final long TICK_NANOS = 100_000_000L;

    public record Snapshot(long tick, List<String> results) {
        public Snapshot {
            results = List.copyOf(results);
        }

        @Override public String toString() {
            return "tick=" + tick + " seconds=" + tick / 10 + "." + tick % 10
                + " count=" + results.size() + " results=" + results;
        }
    }

    static final class RandomStreams {
        private final SplittableRandom waits;
        private final SplittableRandom ties;

        RandomStreams(long seed) {
            var root = new SplittableRandom(seed);
            waits = root.split();
            ties = root.split();
        }

        int waitTicks(int min, int max) {
            if (min < 0 || max < min) throw new IllegalArgumentException("Expected 0 <= min <= max");
            return (int) waits.nextLong(min, (long) max + 1);
        }

        int tie(int choices) {
            return ties.nextInt(choices);
        }
    }

    private final RandomStreams random;
    private final List<Command> commands;
    private int next;
    private long remainder;
    private volatile Snapshot state = new Snapshot(0, List.of());

    public Simulation(Scenario scenario) {
        random = new RandomStreams(scenario.seed());
        // Stable sort preserves submission order within each phase.
        commands = scenario.commands().stream().sorted(Comparator.comparingLong(Command::tick)
            .thenComparing(c -> c.action().phase)).toList();
    }

    public static long intervalTicks(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0) throw new IllegalArgumentException("Invalid interval " + seconds);
        try {
            return BigDecimal.valueOf(seconds).movePointRight(1).longValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Expected whole 100 ms ticks, got " + seconds + " seconds", e);
        }
    }

    public Snapshot snapshot() {
        return state;
    }

    public void advance(long elapsedNanos, Consumer<Snapshot> observer) {
        if (elapsedNanos < 0) throw new IllegalArgumentException("Negative elapsed time");
        long total = remainder + elapsedNanos % TICK_NANOS;
        remainder = total % TICK_NANOS;
        run(elapsedNanos / TICK_NANOS + total / TICK_NANOS, observer);
    }

    long untilNextTick() {
        return TICK_NANOS - remainder;
    }

    public void run(long ticks, Consumer<Snapshot> observer) {
        if (ticks < 0) throw new IllegalArgumentException("Tick count must be non-negative");
        for (long i = 0; i < ticks; i++) {
            step();
            observer.accept(state);
        }
    }

    private void step() {
        long tick = Math.incrementExact(state.tick());
        List<String> results = state.results();
        if (next < commands.size() && commands.get(next).tick() == tick) {
            results = new ArrayList<>(results);
            boolean alarm = false;
            while (next < commands.size() && commands.get(next).tick() == tick) {
                Command command = commands.get(next++);
                if (command.action() == Action.ALARM) alarm = true;
                if (alarm && command.action() == Action.PEACE) continue;
                String value = switch (command.action()) {
                    case WAIT -> "=" + random.waitTicks(2, 5);
                    case TIE -> "=" + random.tie(2);
                    default -> "";
                };
                results.add(command + value);
            }
        }
        state = new Snapshot(tick, results);
    }
}
