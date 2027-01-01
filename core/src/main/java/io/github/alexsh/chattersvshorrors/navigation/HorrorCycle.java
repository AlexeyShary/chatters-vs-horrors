package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Csv;
import io.github.alexsh.chattersvshorrors.events.EventData;
import com.badlogic.gdx.utils.JsonReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class HorrorCycle {
    public enum Phase { OFF, PEACE, ALERT, BATTLE }

    public record Snapshot(Phase phase,long remainingTicks,Set<Integer> participants,Set<Integer> arrived,BossBattle.View boss) {
        public static final Snapshot OFF = new Snapshot(Phase.OFF,0,Set.of(),Set.of(),null);
        public long seconds() { return (remainingTicks+9)/10; }
    }

    BossBattle battle;
    private long peace;
    private final long alert;
    private long start;
    private Phase phase = Phase.PEACE;
    private Set<Integer> participants = Set.of();

    HorrorCycle(long peace,long alert) {
        if (peace<=0 || alert<=0)
            throw new IllegalArgumentException("--timer must exceed ALERT_SECONDS ("+alert/10d+" seconds)");
        this.peace = peace;
        this.alert = alert;
    }

    static HorrorCycle load(Path file,boolean quick,Integer timer) {
        return load(file,quick,timer,null);
    }

    static HorrorCycle load(Path file,boolean quick,Integer timer,Path settings) {
        var rows = Csv.read(file,"id","value");
        long peace = EventData.Timing.duration(rows,"PEACE_SECONDS");
        long alert = EventData.Timing.duration(rows,"ALERT_SECONDS");
        if (quick) peace = 300;
        if (timer!=null) peace = timer*10L-alert;
        else if (!quick && settings!=null && !Files.notExists(settings)) {
            try {
                var json = new JsonReader().parse(Files.readString(settings));
                if (!json.isObject()) throw new IllegalArgumentException("Expected object");
                var seconds = json.get("bossTimerSeconds");
                if (seconds!=null) {
                    if (!seconds.isLong() || seconds.asLong()>Integer.MAX_VALUE || seconds.asLong()<=alert/10)
                        throw new IllegalArgumentException("bossTimerSeconds must be an integer greater than ALERT_SECONDS ("
                            +alert/10d+") and at most "+Integer.MAX_VALUE);
                    peace = seconds.asLong()*10-alert;
                }
            } catch (Exception ex) {
                throw new IllegalArgumentException(settings+": "+ex.getMessage(),ex);
            }
        }
        return new HorrorCycle(peace,alert);
    }

    public static int parseTimer(String value) {
        try {
            if (value.matches("[0-9]+")) return Integer.parseInt(value);
            if (value.matches("[0-9]+:[0-5][0-9]")) {
                int colon = value.indexOf(':');
                return Math.addExact(Math.multiplyExact(Integer.parseInt(value.substring(0,colon)),60),
                    Integer.parseInt(value.substring(colon+1)));
            }
        } catch (NumberFormatException | ArithmeticException ignored) {
            // Report the offending option for both formats.
        }
        throw new IllegalArgumentException("Invalid --timer "+value+" (expected seconds or mm:ss)");
    }

    long minimumSeconds() { return alert/10+1; }

    void timer(int seconds,long tick) {
        if (seconds<minimumSeconds()) throw new IllegalArgumentException("Timer shorter than alarm");
        long next = seconds*10L-alert;
        if (peace!=next) {
            peace = next;
            start = tick;
        }
    }

    boolean peaceful() { return phase==Phase.PEACE; }

    boolean advance(Demo demo,EventRun events,long tick) {
        long elapsed = tick-start;
        if (phase==Phase.PEACE && elapsed>=peace) {
            phase = Phase.ALERT;
            events.cancelAll(demo);
            events.journal.alert();
            rally(demo);
        }
        if (phase==Phase.ALERT && elapsed>=peace+alert) {
            if (demo.heroes.isEmpty()) {
                events.journal.skipBoss();
                start = tick;
                phase = Phase.PEACE;
            } else {
                begin(demo,events,tick);
            }
        }
        return phase!=Phase.PEACE;
    }

    void immediate(Demo demo,EventRun events) {
        rally(demo);
        for (var h : demo.heroes) {
            if (!h.path.isEmpty()) h.feet = h.path.getLast();
            h.path.clear();
        }
        begin(demo,events,0);
        fight(0);
    }

    private void begin(Demo demo,EventRun events,long tick) {
        phase = Phase.BATTLE;
        participants = Set.copyOf(demo.heroes.stream().map(h -> h.id).toList());
        battle = new BossBattle(demo,events,demo.bosses,tick);
    }

    void fight(long tick) {
        if (battle!=null && battle.advance(tick)) {
            battle = null;
            participants = Set.of();
            start = tick;
            phase = Phase.PEACE;
        }
    }

    private void rally(Demo demo) {
        var nav = demo.nav;
        var destinations = nav.arenaCells.stream().boxed().toList();
        var order = new ArrayList<>(demo.heroes);
        Collections.shuffle(order,new SplittableRandom(demo.seed));
        int index = 0;
        for (var h : order) {
            h.finished = false;
            h.returning = false;
            h.attempt = null;
            // Sample across the polygon without reserving cells or consuming event RNG.
            int target = destinations.get((2*index+1)*destinations.size()/(2*order.size()));
            index++;
            if (nav.arena.contains(h.feet)) continue;
            var entry = nav.entrance(h.feet);
            if (entry.isEmpty()) throw new IllegalStateException("BossArena unreachable for "+h.nick());
            h.path.addAll(entry);
            var inside = nav.inside(entry.getLast().cell(),target);
            if (!inside.isEmpty()) h.path.addAll(inside);
        }
    }

    Snapshot snapshot(Demo demo,long tick) {
        long remaining = Math.max(0,peace+alert-(tick-start));
        if (phase==Phase.PEACE) return new Snapshot(phase,remaining,participants,Set.of(),null);
        var arrived = new HashSet<Integer>();
        for (var h : demo.heroes) if (demo.nav.arena.contains(h.feet)) arrived.add(h.id);
        return new Snapshot(phase,battle==null ? remaining : 0,participants,
            Set.copyOf(arrived),battle==null ? null : battle.view());
    }
}
