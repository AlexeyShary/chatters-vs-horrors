package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.events.EventData;
import io.github.alexsh.chattersvshorrors.events.Rest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static io.github.alexsh.chattersvshorrors.events.Attempt.State.*;
import static io.github.alexsh.chattersvshorrors.navigation.Navigation.Activity.*;
import static org.junit.jupiter.api.Assertions.*;

class CampTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    private static final EventData DATA = EventData.load(ROOT,false);
    private static final Catalog CATALOG = Catalog.load(ROOT,false);

    private Demo camp(int count,EventData data,int alarm) {
        String[] args = alarm==0 ? new String[]{"--camp"} : new String[]{"--camp","RU",Integer.toString(alarm)};
        var demo = new Demo(ROOT,args,CATALOG,data);
        demo.heroes.subList(count,30).clear();
        return demo;
    }

    private Navigation.Target point(Demo demo,Navigation.Activity type) {
        return demo.nav.targets.stream().filter(t -> t.activity()==type).findFirst().orElseThrow();
    }

    private Demo.Hero place(Demo demo,Navigation.Activity type) {
        var h = demo.heroes.getFirst();
        h.returning = type==REST;
        var target = point(demo,type);
        h.feet = target.point();
        assertTrue(demo.reserve(h,target));
        return h;
    }

    @Test void cumulativeHealing() {
        var rest = new Rest(20,100,37,100);
        assertEquals(37,rest.hpAt(20));
        assertEquals(53,rest.hpAt(45));
        assertEquals(68,rest.hpAt(69));
        assertEquals(69,rest.hpAt(70));
        assertEquals(84,rest.hpAt(95));
        assertEquals(100,rest.hpAt(120));
        assertEquals(100,new Rest(20,1,1,100).hpAt(21));
        assertEquals(100,new Rest(20,100,99,100).hpAt(70));
        assertEquals(100,new Rest(20,100,100,100).hpAt(45));
        assertEquals(Long.MAX_VALUE/2+1,new Rest(0,100,1,Long.MAX_VALUE).hpAt(50));
    }

    @Test void durationFromCsvAndNoEarlyDeparture(@TempDir Path temp) throws Exception {
        for (String file : List.of("activities.csv","simulation.csv","effects.csv","events/hunting.csv","events/drinking.csv","events/fishing.csv")) {
            Path to = temp.resolve("data/"+file);
            Files.createDirectories(to.getParent());
            Files.copy(ROOT.resolve("data/"+file),to);
        }
        Path activities = temp.resolve("data/activities.csv");
        Files.writeString(activities,Files.readString(activities).replace(",10,,,",",2.5,,,"));
        var data = EventData.load(temp,false);
        for (int missing : List.of(0,1)) {
            var demo = camp(1,data,0);
            var h = place(demo,REST);
            long max = h.character.stats().maxHp();
            h.character.setHp(max-missing);
            for (int i=20;i<45;i++) {
                demo.tick(i);
                assertEquals(RESTING,h.state());
                assertEquals(max-(i<33 ? missing : 0),h.character.hp());
                assertEquals(1,demo.owners.size());
            }
            demo.tick(45);
            assertEquals(IDLE,h.state());
            assertEquals(max,h.character.hp());
            assertEquals(0,h.character.xp());
            assertTrue(demo.owners.isEmpty());
            assertTrue(demo.frame().messages().isEmpty());
        }
    }

    @Test void thirtyDistinctRestPointsAndReplay() {
        var a = camp(30,DATA,0);
        var b = camp(30,DATA,0);
        Set<Integer> arrived = new HashSet<>(), repeated = new HashSet<>();
        for (int tick=1;tick<=2600;tick++) {
            a.tick(tick);
            b.tick(tick);
            assertEquals(a.owners,b.owners);
            assertEquals(a.frame().labels(),b.frame().labels());
            assertEquals(a.frame().actors(),b.frame().actors());
            assertEquals(a.frame().messages(),b.frame().messages());
            if (tick==1) assertEquals(30,a.owners.size());
            for (var h : a.heroes) {
                if (h.goal!=null) assertEquals(h.id,a.owners.get(h.goal.id()));
                if (h.visits==0) assertEquals(Math.max(1,h.character.stats().maxHp()/4),h.character.hp());
                if (h.state()==RESTING) {
                    assertEquals(REST,h.goal.activity());
                    assertEquals(h.goal.point(),h.feet);
                    assertEquals(h.goal.direction(),h.facing);
                    assertFalse(h.walking);
                    arrived.add(h.id);
                }
                if (h.visits>=4 && h.attempt!=null) repeated.add(h.id);
            }
        }
        assertEquals(30,arrived.size());
        assertFalse(repeated.isEmpty());
    }

    @Test void occupiedRestAndBlockedNextChoice() {
        var demo = camp(2,DATA,0);
        demo.nav.targets.forEach(t -> demo.owners.put(t.id(),99));
        demo.tick(1);
        assertTrue(demo.heroes.stream().allMatch(h -> h.state()==TO_CAMP && h.goal==null));
        var target = point(demo,REST);
        demo.owners.remove(target.id());
        demo.tick(2);
        var h = demo.heroes.getFirst();
        assertEquals(h.id,demo.owners.get(target.id()));
        assertEquals(MOVING,h.state());
        assertNull(demo.heroes.getLast().goal);
        demo.remove(demo.heroes.getLast());
        int tick = 2;
        while (h.returning && tick<500) demo.tick(++tick);
        assertFalse(h.returning);
        demo.tick(++tick);
        assertEquals(IDLE,h.state());
        assertFalse(demo.owners.containsValue(h.id));
        var next = point(demo,FISH);
        demo.owners.remove(next.id());
        demo.tick(++tick);
        assertEquals(next,h.goal);
        assertEquals(MOVING,h.state());
        demo.remove(h);
        assertFalse(demo.owners.containsKey(next.id()));
    }

    @Test void alarmBeforeMovementArrivalHealingAndCompletion() {
        var control = camp(1,DATA,0);
        int arrival = 0;
        while (control.heroes.getFirst().rest==null && arrival<500) control.tick(++arrival);
        assertNotNull(control.heroes.getFirst().rest);
        for (int alarm : List.of(2,arrival,arrival+50,arrival+100)) {
            var demo = camp(1,DATA,alarm);
            var h = demo.heroes.getFirst();
            h.character.setHp(1);
            for (int tick=1;tick<alarm;tick++) demo.tick(tick);
            var before = h.feet;
            long hp = h.character.hp();
            assertFalse(demo.owners.isEmpty());
            for (int tick=alarm;tick<=alarm+120;tick++) demo.tick(tick);
            assertEquals(before,h.feet);
            assertEquals(hp,h.character.hp());
            assertEquals(0,h.character.xp());
            assertEquals(CANCELLED,h.state());
            assertTrue(demo.owners.isEmpty());
            assertNull(h.rest);
        }
    }

    private EventData shortActivities(EventData.Type type) {
        var activities = new HashMap<>(DATA.activities());
        for (var id : List.of("HUNT","FISH","DRINK")) {
            var pool = activities.get(id).events().stream().filter(e -> e.type()==type).limit(1).toList();
            activities.put(id,new EventData.Activity(id,1,2,2,pool));
        }
        return new EventData(activities,DATA.effects(),DATA.timing());
    }

    @Test void finishBeforeLeavingAndRepeatTwice() {
        for (var type : List.of(HUNT,FISH,DRINK)) {
            var demo = camp(1,shortActivities(EventData.Type.XP),0);
            var h = place(demo,type);
            h.character.setHp(h.character.stats().maxHp());
            int end = type==FISH ? 43 : 3;
            for (int tick=1;tick<end;tick++) {
                demo.tick(tick);
                assertEquals(type,h.goal.activity());
                if (tick>=3) assertEquals(CELEBRATING,h.state());
            }
            demo.tick(end);
            assertEquals(TO_CAMP,h.state());
            assertTrue(demo.owners.isEmpty());
            demo.tick(end+1);
            assertEquals(REST,h.goal.activity());
            for (int tick=end+2;tick<=1200 && h.visits<5;tick++) demo.tick(tick);
            assertEquals(5,h.visits);
            assertNotNull(h.attempt);
            assertEquals(h.character.stats().maxHp(),h.character.hp());
        }
    }

    @Test void unavailablePartnerOrDeath() {
        var alone = camp(1,shortActivities(EventData.Type.SOCIAL_XP),0);
        var h = place(alone,DRINK);
        for (int i=1;i<=3;i++) alone.tick(i);
        assertEquals(TO_CAMP,h.state());
        assertEquals(0,h.character.xp());
        var death = camp(1,shortActivities(EventData.Type.INSTANT_DEATH),0);
        place(death,FISH);
        for (int i=1;i<=4;i++) death.tick(i);
        assertTrue(death.heroes.isEmpty());
        assertTrue(death.owners.isEmpty());
    }
}
