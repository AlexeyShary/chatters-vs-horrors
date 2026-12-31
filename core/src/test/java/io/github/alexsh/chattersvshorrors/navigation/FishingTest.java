package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.events.Attempt;
import io.github.alexsh.chattersvshorrors.events.EventData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static io.github.alexsh.chattersvshorrors.events.Attempt.State.*;
import static io.github.alexsh.chattersvshorrors.events.EventData.*;
import static io.github.alexsh.chattersvshorrors.navigation.Navigation.Activity.FISH;
import static org.junit.jupiter.api.Assertions.*;

class FishingTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    private static final Catalog CATALOG = Catalog.load(ROOT,false);
    private static final EventData DATA = EventData.load(ROOT,false);
    private static final Activity FISHING_DATA = DATA.activities().get("FISH");

    private Event event(String id) {
        return FISHING_DATA.events().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
    }

    private Demo scenario(Event event,int budget,Timing timing,String... options) {
        var pool = new HashMap<>(DATA.activities());
        pool.put("FISH",new Activity("FISH",budget,50,50,List.of(event)));
        var args = new ArrayList<>(List.of("--fishing"));
        args.addAll(List.of(options));
        var demo = new Demo(ROOT,args.toArray(String[]::new),CATALOG,new EventData(pool,DATA.effects(),timing));
        demo.heroes.subList(1,demo.heroes.size()).clear();
        return demo;
    }

    private Demo.Hero arrive(Demo demo,Navigation.Direction direction) {
        var hero = demo.heroes.getFirst();
        var place = demo.nav.targets.stream().filter(t -> t.activity()==FISH).findFirst().orElseThrow();
        hero.feet = place.point();
        assertTrue(demo.reserve(hero,new Navigation.Target(place.id(),place.point(),FISH,direction)));
        demo.tick(20);
        assertEquals(FISHING,hero.state());
        assertEquals(70,hero.attempt.due());
        return hero;
    }

    private void through(Demo demo,int last) {
        for (long tick=demo.frame().tick()+1;tick<=last;tick++) demo.tick(tick);
    }

    @Test void weightedBoundaries() {
        var world = new Attempt.Availability(false,false,false);
        var attempt = new Attempt(FISHING_DATA,20,new SplittableRandom(42),DATA.timing());
        assertEquals("SMALL_FISH",attempt.select(world,Math.nextDown(10d/13)).id());
        assertEquals("GPU_5090",attempt.select(world,10d/13).id());
        assertEquals("GPU_5090",attempt.select(world,Math.nextDown(12d/13)).id());
        assertEquals("CTHULHU_DEATH",attempt.select(world,12d/13).id());
        var off = new Event("OFF",Type.XP,BigDecimal.ZERO,0,null,"off","off");
        assertFalse(world.allows(off));
    }

    @Test void waitCelebrateAndResumeInEveryDirection() {
        for (var dir : Navigation.Direction.values()) {
            var demo = scenario(event("SMALL_FISH"),1200,DATA.timing());
            var hero = arrive(demo,dir);
            var target = hero.goal;
            through(demo,69);
            assertEquals(0,hero.character.xp());
            assertTrue(demo.frame().messages().isEmpty());
            assertEquals(dir.ordinal(),demo.frame().actors().getFirst().direction());
            through(demo,70);
            assertEquals(5,hero.character.xp());
            assertEquals(70,hero.since);
            assertEquals(List.of("Hero1 поймал маленькую рыбу! +5 xp"),demo.frame().messages());
            assertTrue(demo.frame().flashes().isEmpty());
            through(demo,109);
            assertEquals(CELEBRATING,hero.state());
            through(demo,110);
            assertEquals(FISHING,hero.state());
            assertEquals(110,hero.since);
            assertEquals(160,hero.attempt.due());
            assertEquals(target,hero.goal);
            assertEquals(dir,hero.facing);
            through(demo,160);
            assertEquals(10,hero.character.xp());
            assertEquals(2,demo.frame().messages().size());
        }
    }

    @Test void rareCatchBeforeAtOrAfterBudgetEnd() {
        for (int budget : List.of(40,50,65)) {
            var demo = scenario(event("GPU_5090"),budget,DATA.timing(),"EN");
            var hero = arrive(demo,Navigation.Direction.LEFT);
            through(demo,70);
            assertEquals(List.of("Hero1 caught an Nvidia GeForce 5090! +150 xp"),demo.frame().messages());
            assertEquals(150,hero.character.xp());
            assertEquals(3,hero.character.level());
            assertEquals(hero.character.stats().maxHp(),demo.frame().labels().get(hero.id).hp());
            var flash = demo.frame().flashes().getFirst();
            assertEquals("GOLDEN_SPARKLES",flash.effect().id());
            assertEquals(70,flash.tick());
            assertEquals(hero.feet,flash.anchor());
            through(demo,109);
            assertEquals(CELEBRATING,hero.state());
            assertEquals(1,demo.owners.size());
            through(demo,110);
            assertEquals(TO_CAMP,hero.state());
            assertTrue(demo.owners.isEmpty());
            through(demo,111);
            assertEquals(Navigation.Activity.REST,hero.goal.activity());
            while (hero.state()!=FISHING && demo.frame().tick()<700) demo.tick(demo.frame().tick()+1);
            assertEquals(FISHING,hero.state());
            assertEquals(150,hero.character.xp());
        }
    }

    @Test void deathFreesPlaceWithOrWithoutEffect() {
        var death = event("CTHULHU_DEATH");
        for (boolean fx : List.of(false,true)) {
            var e = fx ? death : new Event(death.id(),death.type(),death.weight(),0,null,death.ru(),death.en());
            var demo = scenario(e,50,DATA.timing());
            var hero = arrive(demo,Navigation.Direction.TOP);
            var target = hero.goal;
            through(demo,70);
            assertEquals(0,hero.character.xp());
            assertEquals(0,hero.character.hp());
            assertEquals(DEAD,hero.state());
            assertTrue(demo.heroes.isEmpty());
            assertTrue(demo.owners.isEmpty());
            assertTrue(demo.frame().labels().isEmpty());
            assertTrue(demo.frame().actors().isEmpty());
            assertEquals(List.of("Hero1 погиб от щупалец Ктулху!"),demo.frame().messages());
            assertEquals(fx ? 1 : 0,demo.frame().flashes().size());
            if (fx) assertEquals("CTHULHU_TENTACLES",demo.frame().flashes().getFirst().effect().id());
            var body = demo.frame().corpses().getFirst();
            assertEquals(70,body.since());
            assertEquals(target.point(),body.feet());
            var next = new Demo.Hero(2,target.point(),CATALOG.generate(new SplittableRandom(42)));
            demo.heroes.add(next);
            assertTrue(demo.reserve(next,target));
            demo.tick(71);
            assertEquals(FISHING,next.state());
            demo.remove(next);
            through(demo,369);
            assertEquals(List.of(body),demo.frame().corpses());
            through(demo,370);
            assertTrue(demo.frame().corpses().isEmpty());
            assertEquals(1,demo.frame().messages().size());
        }
    }

    @Test void alarmTakesPriority() {
        for (String id : List.of("CTHULHU_DEATH","GPU_5090")) {
            for (int tick : List.of(2,70,71)) {
                if (tick==71 && id.equals("CTHULHU_DEATH")) continue;
                var demo = scenario(event(id),1200,DATA.timing(),"RU",Integer.toString(tick));
                var hero = demo.heroes.getFirst();
                if (tick>2) arrive(demo,Navigation.Direction.DOWN);
                through(demo,150);
                assertEquals(CANCELLED,hero.state());
                assertEquals(tick==71 ? 150 : 0,hero.character.xp());
                assertEquals(tick==71 ? 1 : 0,demo.frame().messages().size());
                assertTrue(demo.frame().corpses().isEmpty());
                assertTrue(demo.owners.isEmpty());
            }
        }
    }

    @Test void configuredDurationsAndDiagnostics(@TempDir Path temp) throws Exception {
        Path csv = temp.resolve("simulation.csv");
        String base = "id,value\nCELEBRATING_SECONDS,2.5\nPLAYER_CORPSE_SECONDS,6\n";
        Files.writeString(csv,base);
        var timing = Timing.load(csv);
        var caught = scenario(event("SMALL_FISH"),1200,timing);
        var hero = arrive(caught,Navigation.Direction.RIGHT);
        through(caught,94);
        assertEquals(CELEBRATING,hero.state());
        through(caught,95);
        assertEquals(FISHING,hero.state());
        var death = scenario(event("CTHULHU_DEATH"),1200,timing);
        arrive(death,Navigation.Direction.TOP);
        through(death,129);
        assertEquals(1,death.frame().corpses().size());
        through(death,130);
        assertTrue(death.frame().corpses().isEmpty());
        for (String key : List.of("CELEBRATING_SECONDS","PLAYER_CORPSE_SECONDS")) {
            String row = base.lines().filter(line -> line.startsWith(key)).findFirst().orElseThrow();
            for (String replacement : List.of("",row+"\n"+row,key+",0",key+",-1",key+",0.15",key+",abc")) {
                Files.writeString(csv,base.replace(row,replacement));
                var error = assertThrows(IllegalArgumentException.class,() -> Timing.load(csv));
                assertTrue(error.getMessage().contains("simulation.csv row ") && error.getMessage().contains(key),
                    error.getMessage());
            }
        }
    }

    @Test void allPlacesAndDeterministicReplay() {
        var a = new Demo(ROOT,new String[]{"--fishing"});
        var b = new Demo(ROOT,new String[]{"--fishing"});
        var seen = new HashSet<String>();
        boolean reused = false;
        for (int tick=1;tick<=2600;tick++) {
            a.tick(tick);
            b.tick(tick);
            assertEquals(a.frame().actors(),b.frame().actors());
            assertEquals(a.frame().labels(),b.frame().labels());
            assertEquals(a.frame().messages(),b.frame().messages());
            assertEquals(a.frame().corpses(),b.frame().corpses());
            assertEquals(a.owners,b.owners);
            if (tick==1) {
                assertEquals(13,a.owners.size());
                assertEquals(IDLE,a.heroes.getLast().state());
            }
            for (var h : a.heroes) {
                if (h.goal!=null) assertEquals(h.id,a.owners.get(h.goal.id()));
                if (h.state()!=FISHING) continue;
                assertEquals(FISH,h.goal.activity());
                assertEquals(h.goal.direction(),h.facing);
                seen.add(h.goal.id());
                if (a.frame().corpses().stream().anyMatch(c -> c.feet().equals(h.feet))) reused = true;
            }
        }
        assertEquals(13,seen.size());
        assertTrue(reused);
    }
}
