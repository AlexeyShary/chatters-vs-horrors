package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.events.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static io.github.alexsh.chattersvshorrors.navigation.HorrorCycle.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

class HorrorCycleTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));

    @Test void timerFormatsPreserveCountAndSeed() {
        var a = Demo.Options.parse(new String[]{"--demo","30","-3","--timer","02:00"});
        var b = Demo.Options.parse(new String[]{"--demo","--timer","120","30","-3"});
        assertEquals(a,b);
        assertEquals(120,a.timer());
        assertEquals(-3,a.seed());
        assertEquals(30,a.count());
        assertEquals(10,Demo.Options.parse(new String[]{"--demo","--timer","120"}).count());
        for (String value : List.of("","-1","1:60","2:0","1.5","99999999999","-5:30"))
            assertThrows(IllegalArgumentException.class,() -> HorrorCycle.parseTimer(value));
        assertThrows(IllegalArgumentException.class,() -> Demo.Options.parse(new String[]{"--demo","--timer"}));
        assertThrows(IllegalArgumentException.class,() ->
            Demo.Options.parse(new String[]{"--demo","--timer","30","--timer","40"}));
        for (var value : List.of("0","00:15","14"))
            assertThrows(IllegalArgumentException.class,() -> new Demo(ROOT,new String[]{"--demo","--timer",value}));
    }

    @Test void csvIsValidatedAndSupportsTenths(@TempDir Path temp) throws Exception {
        var file = temp.resolve("simulation.csv");
        String base = "id,value\nPEACE_SECONDS,1.2\n";
        for (var bad : List.of("","ALERT_SECONDS,0","ALERT_SECONDS,1.02","ALERT_SECONDS,1\nALERT_SECONDS,2")) {
            Files.writeString(file,base+bad+"\n");
            var ex = assertThrows(IllegalArgumentException.class,() -> HorrorCycle.load(file,false,null));
            assertTrue(ex.getMessage().contains("simulation.csv") && ex.getMessage().contains("ALERT_SECONDS"),ex.getMessage());
        }
        Files.writeString(file,base+"ALERT_SECONDS,0.3\n");
        var demo = new Demo(ROOT,new String[]{"--demo","1"});
        var cycle = HorrorCycle.load(file,false,null);
        var events = new EventRun(new String[]{"--demo"},EventData.load(ROOT,false),Combat.load(ROOT,false),42);
        assertEquals(15,cycle.snapshot(demo,0).remainingTicks());
        assertFalse(cycle.advance(demo,events,11));
        assertTrue(cycle.advance(demo,events,12));
        assertEquals(ALERT,cycle.snapshot(demo,12).phase());
        cycle.advance(demo,events,15);
        assertEquals(BATTLE,cycle.snapshot(demo,15).phase());
        assertEquals(1200,HorrorCycle.load(file,false,120).snapshot(demo,0).remainingTicks());
    }

    @Test void streamerTimerIncludesAlertAndRespectsOverrides(@TempDir Path temp) throws Exception {
        var file = ROOT.resolve("data/simulation.csv");
        var settings = temp.resolve("settings.json");
        var demo = new Demo(ROOT,new String[]{"--demo","1","--timer","585"});
        assertEquals(585,HorrorCycle.load(file,false,null,settings).snapshot(demo,0).seconds());
        Files.writeString(settings,"{}");
        assertEquals(585,HorrorCycle.load(file,false,null,settings).snapshot(demo,0).seconds());
        Files.writeString(settings,"{\"bossTimerSeconds\":120}");
        var cycle = HorrorCycle.load(file,false,null,settings);
        assertEquals(120,cycle.snapshot(demo,0).seconds());
        assertEquals(90,HorrorCycle.load(file,false,90,settings).snapshot(demo,0).seconds());
        assertEquals(45,HorrorCycle.load(file,true,null,settings).snapshot(demo,0).seconds());
        var events = new EventRun(new String[]{"--demo"},EventData.load(ROOT,false),Combat.load(ROOT,false),42);
        assertFalse(cycle.advance(demo,events,1049));
        assertTrue(cycle.advance(demo,events,1050));
        assertEquals(ALERT,cycle.snapshot(demo,1050).phase());
        cycle.advance(demo,events,1200);
        assertEquals(BATTLE,cycle.snapshot(demo,1200).phase());
    }

    @Test void invalidStreamerTimerReportsFileAndKey(@TempDir Path temp) throws Exception {
        var settings = temp.resolve("settings.json");
        for (String value : List.of("15","-1","0","1.5","true","null","\"120\"","2147483648")) {
            Files.writeString(settings,"{\"bossTimerSeconds\":"+value+"}");
            var error = assertThrows(IllegalArgumentException.class,() ->
                HorrorCycle.load(ROOT.resolve("data/simulation.csv"),false,null,settings));
            assertTrue(error.getMessage().contains("settings.json") && error.getMessage().contains("bossTimerSeconds"));
        }
    }

    @Test void defaultCountdownAndEmptyWorldRepeat() {
        var demo = new Demo(ROOT,new String[]{"--demo","1"});
        demo.remove(demo.heroes.getFirst());
        assertEquals(585,demo.frame().cycle().seconds());
        demo.tick(5699);
        assertEquals(PEACE,demo.frame().cycle().phase());
        assertEquals(16,demo.frame().cycle().seconds());
        demo.tick(5700);
        assertEquals(ALERT,demo.frame().cycle().phase());
        assertEquals(15,demo.frame().cycle().seconds());
        demo.tick(5849);
        assertEquals(1,demo.frame().cycle().seconds());
        demo.tick(5850);
        assertEquals(PEACE,demo.frame().cycle().phase());
        assertEquals(5850,demo.frame().cycle().remainingTicks());
        demo.tick(5851);
        assertEquals(2,demo.frame().messages().size());
        demo.tick(11550);
        assertEquals(ALERT,demo.frame().cycle().phase());
        assertEquals(3,demo.frame().messages().size());
    }

    @Test void twoMinutesAndUnchangedPeacefulOutcomes() {
        var a = new Demo(ROOT,new String[]{"--demo","30","42","--timer","02:00"});
        var b = new Demo(ROOT,new String[]{"--demo","30","42"});
        assertEquals(120,a.frame().cycle().seconds());
        for (int tick=1;tick<1050;tick++) {
            a.tick(tick);
            b.tick(tick);
            assertEquals(b.frame().actors(),a.frame().actors());
            assertEquals(b.frame().labels(),a.frame().labels());
            assertEquals(b.frame().messages(),a.frame().messages());
        }
        var before = a.frame().labels();
        assertFalse(before.isEmpty());
        for (int tick=1050;tick<=1200;tick++) {
            a.tick(tick);
            var view = a.frame().cycle();
            assertEquals(tick<1200 ? ALERT : BATTLE,view.phase());
            assertEquals(Math.max(0,1200-tick),view.remainingTicks());
            assertEquals(tick<1200 ? Set.of() : before.keySet(),view.participants());
            assertTrue(a.owners.isEmpty());
            assertTrue(a.frame().combat().enemies().isEmpty());
            a.frame().labels().forEach((id,label) -> {
                assertEquals(before.get(id).hp(),label.hp());
                assertEquals(before.get(id).xp(),label.xp());
            });
        }
        assertEquals(100+50*before.size(),a.frame().cycle().boss().maxHp());
    }

    @Test void allThirtyReachPolygonWithoutTeleportOrLeaving() {
        var demo = new Demo(ROOT,new String[]{"--demo","30","--timer","16"});
        for (int tick=1;tick<10;tick++) demo.tick(tick);
        var waiting = demo.heroes.getFirst();
        waiting.feet = demo.nav.boss;
        var arrived = new HashSet<Integer>();
        for (int tick=10;tick<160;tick++) {
            demo.tick(tick);
            assertEquals(demo.nav.boss,waiting.feet);
            assertTrue(demo.frame().cycle().arrived().containsAll(arrived));
            arrived.addAll(demo.frame().cycle().arrived());
            for (var actor : demo.frame().actors()) {
                double distance = 0;
                var path = actor.trace();
                for (int i=1;i<path.size();i++) {
                    var p = path.get(i-1);
                    var q = path.get(i);
                    distance += p.distance(q);
                    assertFalse(demo.nav.grid.blocked.get(q.cell()));
                    if (demo.nav.arena.contains(p)) assertTrue(demo.nav.arena.covers(p,q));
                }
                assertTrue(distance<=demo.nav.speed/10+1e-7);
            }
        }
        assertEquals(30,arrived.size());
        assertTrue(demo.heroes.stream().allMatch(h -> demo.nav.arena.contains(h.feet)));
        demo.tick(160);
        assertEquals(arrived,demo.frame().cycle().participants());
        assertEquals(1600,demo.frame().cycle().boss().hp());
    }

    @Test void noHealingOrRewardOnFirstAlertTick() {
        var demo = new Demo(ROOT,new String[]{"--demo","2","--timer","16"});
        var resting = demo.heroes.getFirst();
        var fishing = demo.heroes.getLast();
        var rest = new Rest(0,10,1,resting.character.stats().maxHp());
        resting.rest = rest;
        resting.character.setHp(rest.hpAt(9));
        var data = EventData.load(ROOT,false);
        var fish = data.activities().get("FISH");
        var reward = fish.events().stream().filter(e -> e.type()==EventData.Type.XP).findFirst().orElseThrow();
        fishing.attempt = new Attempt(new EventData.Activity("FISH",100,1,1,List.of(reward)),
            9,new SplittableRandom(1),data.timing());
        fishing.character.grantXp(5);
        demo.tick(10);
        assertEquals(ALERT,demo.frame().cycle().phase());
        assertEquals(rest.hpAt(9),resting.character.hp());
        assertEquals(5,fishing.character.xp());
        assertNull(resting.rest);
        assertNull(fishing.attempt);
        assertEquals(1,demo.frame().messages().size());
    }

    @Test void lateArrivalsRemainParticipants() {
        var demo = new Demo(ROOT,new String[]{"--demo","2"});
        var cycle = new HorrorCycle(1,1);
        var events = new EventRun(new String[]{"--demo"},EventData.load(ROOT,false),Combat.load(ROOT,false),42);
        cycle.advance(demo,events,1);
        cycle.advance(demo,events,2);
        var start = cycle.snapshot(demo,2);
        assertEquals(2,start.participants().size());
        assertTrue(start.arrived().isEmpty());
        for (var hero : demo.heroes) hero.move(10000);
        assertEquals(start.participants(),cycle.snapshot(demo,600).arrived());
    }
}
