package io.github.alexsh.chattersvshorrors.simulation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;

class SimulationTest {
    private static Simulation empty() {
        return new Simulation(Scenario.parse(42, "EMPTY"));
    }

    @Test
    void exactTicksAndRemainder() {
        for (long[] intervals : List.of(new long[]{1000}, new long[]{99, 1, 250, 650},
                LongStream.generate(() -> 100).limit(10).toArray())) {
            var sim = empty();
            var ticks = new ArrayList<Long>();
            for (long ms : intervals) sim.advance(ms * 1_000_000, s -> ticks.add(s.tick()));
            assertEquals(LongStream.rangeClosed(1, 10).boxed().toList(), ticks);
        }
        var sim = empty();
        for (long ms : new long[]{99, 1, 250, 50}) {
            sim.advance(ms * 1_000_000, s -> {});
            assertEquals(switch ((int) ms) {
                case 99 -> 0;
                case 1 -> 1;
                case 250 -> 3;
                default -> 4;
            }, sim.snapshot().tick());
        }
        assertEquals(5, Simulation.intervalTicks(0.5));
        assertThrows(IllegalArgumentException.class, () -> Simulation.intervalTicks(0.15));
        assertThrows(IllegalArgumentException.class, () -> sim.advance(-1, s -> {}));
    }

    @Test
    void noTicksAndInvalidInput() {
        var sim = empty();
        var before = sim.snapshot();
        sim.run(0, s -> fail());
        assertSame(before, sim.snapshot());
        assertThrows(IllegalArgumentException.class, () -> sim.run(-1, s -> {}));
        assertThrows(IllegalArgumentException.class, () -> Scenario.parse(42, "0:MOVE"));
        assertThrows(IllegalArgumentException.class, () -> Scenario.parse(42, "5:UNKNOWN"));
    }

    @Test
    void replayIndependentOfSamplingAndRenderRate() {
        var scenario = Scenario.parse(1234);
        var expected = new ArrayList<Simulation.Snapshot>();
        new Simulation(scenario).run(600, expected::add);
        var actual = new ArrayList<Simulation.Snapshot>();
        var realtime = new Simulation(scenario);
        for (int i = 0; i < 80; i++) {
            realtime.advance(750_000_000, actual::add);
            assertSame(realtime.snapshot(), realtime.snapshot());
        }
        assertEquals(expected, actual);
        assertEquals(600, realtime.snapshot().tick());
        var replay = new ArrayList<Simulation.Snapshot>();
        new Simulation(scenario).run(600, replay::add);
        assertEquals(expected, replay);
    }

    @Test
    void alarmCancelsOnlyPendingPeaceAndKeepsStableOrder() {
        var sim = new Simulation(Scenario.parse(3, "5:ATTACK", "5:START", "5:PEACE", "4:PEACE",
            "5:FINISH", "5:MOVE", "5:ALARM", "5:MOVE"));
        sim.run(5, s -> {});
        assertEquals(List.of("4:PEACE", "5:ALARM", "5:MOVE", "5:MOVE", "5:FINISH", "5:START", "5:ATTACK"),
            sim.snapshot().results());
        var normal = new Simulation(Scenario.parse(3, "4:PEACE", "5:PEACE", "5:FINISH"));
        normal.run(6, s -> {});
        assertEquals(List.of("4:PEACE", "5:PEACE", "5:FINISH"), normal.snapshot().results());
    }

    @Test
    void tieBreaksDoNotShiftWaits() {
        var a = new Simulation.RandomStreams(123);
        var b = new Simulation.RandomStreams(123);
        for (int i = 0; i < 100; i++) b.tie(7);
        var values = new java.util.HashSet<Integer>();
        for (int i = 0; i < 100; i++) {
            int value = a.waitTicks(2, 5);
            assertEquals(value, b.waitTicks(2, 5));
            values.add(value);
        }
        assertEquals(java.util.Set.of(2, 3, 4, 5), values);
        assertEquals(3, a.waitTicks(3, 3));
        assertThrows(IllegalArgumentException.class, () -> a.waitTicks(5, 2));
    }

    @Test
    void runsWithoutRenderAndStopsOnClose() throws InterruptedException {
        var ready = new CountDownLatch(3);
        var session = new LiveSession(empty(), s -> ready.countDown());
        try (session) {
            assertTrue(ready.await(3, TimeUnit.SECONDS));
            assertTrue(session.snapshot().tick() >= 3);
        }
        assertFalse(session.isRunning());
    }
}
