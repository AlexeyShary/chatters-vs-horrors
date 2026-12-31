package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.*;
import io.github.alexsh.chattersvshorrors.events.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static io.github.alexsh.chattersvshorrors.events.Attempt.State.*;
import static io.github.alexsh.chattersvshorrors.navigation.Navigation.*;
import static org.junit.jupiter.api.Assertions.*;

class HuntTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    private static final Catalog CATALOG = Catalog.load(ROOT,false);
    private static final EventData DATA = EventData.load(ROOT,false);
    private static final Combat RULES = Combat.load(ROOT,false);
    private static final Combat.Monster GHOUL = RULES.monsters().getFirst();

    private Demo.Hero hero(String job,Point feet,int effects) {
        var selected = CATALOG.jobs().stream().filter(j -> j.id().equals(job)).findFirst().orElseThrow();
        // These scenarios require melee fighters to approach a target 20 px away.
        if (job.equals("FIGHTER")) {
            var fields = new HashMap<>(selected.fields());
            fields.put("attack_range","1");
            selected = new Catalog.Job(fields);
        }
        var modifiers = new ArrayList<Progression.Effect>();
        for (int i=0;i<effects;i++) modifiers.add(new Progression.Effect("CURSE_"+i,Map.of()));
        var snapshot = new Progression.Snapshot(CATALOG.base(),selected,CATALOG.personalities().getFirst(),
            CATALOG.thresholds(),modifiers);
        return new Demo.Hero(1,feet,new Progression(snapshot));
    }

    private Combat combat(long hp,long damage,int interval,long reward) {
        var m = new Combat.Monster(GHOUL.id(),GHOUL.name(),GHOUL.english(),hp,damage,damage,0,0,
            10,interval,reward,GHOUL.weight(),GHOUL.sprites());
        return new Combat(List.of(m),10,20,20);
    }

    private Demo scenario(String job,String id,int budget,Combat rules,int alarm,int effects) {
        var pool = new HashMap<>(DATA.activities());
        var events = pool.get("HUNT").events().stream().filter(e -> e.id().equals(id)).toList();
        assertEquals(1,events.size());
        pool.put("HUNT",new EventData.Activity("HUNT",budget,50,50,events));
        var demo = new Demo(ROOT,new String[]{"--hunt","RU",Integer.toString(alarm)},CATALOG,
            new EventData(pool,DATA.effects(),DATA.timing()),rules);
        demo.heroes.clear();
        var target = demo.nav.targets.stream().filter(t -> t.activity()==Activity.HUNT)
            .filter(t -> Hunt.spawn(demo.nav.grid,t,20).route().isEmpty()).findFirst().orElseThrow();
        var h = hero(job,target.point(),effects);
        demo.heroes.add(h);
        assertTrue(demo.reserve(h,target));
        demo.tick(20);
        return demo;
    }

    private void through(Demo demo,int last) {
        for (long tick=demo.frame().tick()+1;tick<=last;tick++) demo.tick(tick);
    }

    @Test void allHuntPointsAndDirections() {
        var nav = Navigation.load(ROOT);
        var points = nav.targets.stream().filter(t -> t.activity()==Activity.HUNT).toList();
        assertEquals(11,points.size());
        for (var target : points) {
            var spawn = Hunt.spawn(nav.grid,target,RULES.offset());
            assertNotNull(spawn,target.id());
            assertEquals(20,spawn.feet().distance(target.point()),1e-8);
        }
        var grid = new Grid();
        for (var direction : Direction.values()) {
            var target = new Target("H",new Point(105,105),Activity.HUNT,direction);
            var expected = switch (direction) {
                case DOWN -> new Point(105,85);
                case TOP -> new Point(105,125);
                case LEFT -> new Point(85,105);
                case RIGHT -> new Point(125,105);
            };
            assertEquals(expected,Hunt.spawn(grid,target,20).feet());
            assertNull(Hunt.spawn(grid,target,900));
        }
        var t = new Target("H",new Point(105,105),Activity.HUNT,Direction.RIGHT);
        var p = new Point(125,105);
        grid.blocked.set(p.cell());
        assertNull(Hunt.spawn(grid,t,20));
        grid.blocked.clear();
        for (int i : List.of(-80,-1,1,80)) grid.blocked.set(p.cell()+i);
        assertNull(Hunt.spawn(grid,t,20));
    }

    @Test void obstacleAndFirstAttack() {
        var grid = new Grid();
        grid.blocked.set(new Point(115,105).cell());
        var t = new Target("H",new Point(105,105),Activity.HUNT,Direction.RIGHT);
        var h = hero("FIGHTER",t.point(),0);
        var monster = combat(25,5,10,15).monsters().getFirst();
        var encounter = new Hunt(-1,h,Hunt.spawn(grid,t,20),monster,null,70,10);
        var due = new ArrayList<Hunt.Strike>();
        int reached = 0;
        for (int tick=71;tick<=120 && due.isEmpty();tick++) {
            var a = h.feet;
            var b = encounter.feet;
            encounter.move(tick,6);
            assertTrue(grid.clear(a,h.feet));
            assertTrue(grid.clear(b,encounter.feet));
            if (reached==0 && h.feet.distance(encounter.feet)<=10.000001) reached = tick;
            encounter.ready(tick,due);
            if (!due.isEmpty()) assertEquals(reached+10,tick);
        }
        assertEquals(2,due.size());
    }

    @Test void formulaDodgeAndFloor() {
        var rng = new SplittableRandom(42);
        assertEquals(10,Combat.hit(rng,12,12,20,0));
        assertEquals(0,Combat.hit(rng,12,12,20,100));
        assertEquals(1,Combat.hit(rng,1,1,9999,0));
        assertEquals(3,Combat.hit(rng,5,5,100,0));
    }

    @Test void monsterDataAndWeights(@TempDir Path temp) throws Exception {
        Combat.load(ROOT,true);
        var dir = Files.createDirectories(temp.resolve("data"));
        var file = dir.resolve("monsters.csv");
        Files.copy(ROOT.resolve("data/simulation.csv"),dir.resolve("simulation.csv"));
        var lines = Files.readAllLines(ROOT.resolve("data/monsters.csv"));
        String header = lines.getFirst()+"\n", row = lines.get(1);
        String other = row.replace("GHOUL","SECOND").replace(",15,1,",",23,3,");
        Files.writeString(file,header+row+"\n"+other);
        var data = Combat.load(temp,false);
        assertEquals("GHOUL",data.pick(0.249).id());
        assertEquals("SECOND",data.pick(0.25).id());
        assertEquals(23,data.pick(0.25).xp());
        Files.writeString(file,header+row.replace(",15,1,",",15,0,")+"\n"+other);
        assertEquals("SECOND",Combat.load(temp,false).pick(0).id());
        for (String[] bad : new String[][]{{"hp","0"},{"min_attack","0"},{"max_attack","1"},
            {"defense","-1"},{"dodge_chance","100"},{"attack_range","0"},{"attack_interval_seconds","0.15"},
            {"xp","-1"},{"spawn_weight","0"},{"spawn_weight","NaN"},{"sprite_set","../x"},{"id","lower"}}) {
            String[] fields = row.split(",",-1);
            fields[List.of(lines.getFirst().split(",")).indexOf(bad[0])] = bad[1];
            Files.writeString(file,header+String.join(",",fields));
            var error = assertThrows(IllegalArgumentException.class,() -> Combat.load(temp,false));
            assertTrue(error.getMessage().contains("row 2 field "+bad[0]),error.getMessage());
        }
        Files.writeString(file,header+row+"\n"+row);
        assertThrows(IllegalArgumentException.class,() -> Combat.load(temp,false));
        Files.writeString(file,header+row);
        assertThrows(IllegalArgumentException.class,() -> Combat.load(temp,true));
        var simulation = dir.resolve("simulation.csv");
        String original = Files.readString(simulation);
        for (String key : List.of("PLAYER_ATTACK_INTERVAL_SECONDS","MONSTER_CORPSE_SECONDS","MONSTER_SPAWN_DISTANCE_PIXELS")) {
            Files.writeString(simulation,original.replaceFirst(key+",[^,]+",key+",0"));
            assertTrue(assertThrows(IllegalArgumentException.class,() -> Combat.load(temp,false)).getMessage().contains(key));
        }
    }

    @Test void forestOutcomesAndLabels() {
        for (int count : List.of(0,1,3)) {
            var demo = scenario("FIGHTER","FOREST_XP",200,RULES,500,count);
            var h = demo.heroes.getFirst();
            through(demo,69);
            assertEquals(SEEKING,h.state());
            assertEquals(0,h.character.xp());
            through(demo,70);
            assertEquals(10,h.character.xp());
            assertEquals(120,h.attempt.due());
            var label = demo.frame().labels().get(1);
            assertEquals(count>0,label.corrupted());
            assertEquals("Hero1",label.nick());
            assertEquals("Боец Бухарь",label.description());
        }
        var wasp = scenario("MAGE","WASP_DEATH",200,RULES,500,0);
        through(wasp,70);
        assertTrue(wasp.owners.isEmpty());
        assertTrue(wasp.heroes.isEmpty());
        assertEquals("WASP_SWARM",wasp.frame().flashes().getFirst().effect().id());
        var noSpawn = scenario("MAGE","HUNT_MONSTER",200,new Combat(RULES.monsters(),10,20,900),500,0);
        through(noSpawn,70);
        assertTrue(noSpawn.frame().messages().isEmpty());
        assertEquals(120,noSpawn.heroes.getFirst().attempt.due());
    }

    @Test void mageRangeXpCorpseAndAlarm() {
        for (int xp : List.of(15,23)) {
            var demo = scenario("MAGE","HUNT_MONSTER",200,combat(1,1,5,xp),500,0);
            var h = demo.heroes.getFirst();
            var origin = h.feet;
            through(demo,70);
            assertEquals(PVE_COMBAT,h.state());
            assertEquals(20,origin.distance(demo.frame().combat().enemies().getFirst().feet()),1e-8);
            through(demo,76);
            assertTrue(demo.frame().combat().hits().isEmpty());
            through(demo,77);
            assertEquals(-1,demo.frame().combat().hits().getFirst().attacker());
            through(demo,79);
            assertEquals(0,h.character.xp());
            through(demo,80);
            assertEquals(origin,h.feet);
            assertEquals(SEEKING,h.state());
            assertEquals(xp,h.character.xp());
            assertEquals(2,demo.frame().messages().size());
            assertTrue(demo.frame().messages().getLast().endsWith("+"+xp+" xp"));
            assertTrue(demo.frame().combat().enemies().isEmpty());
            through(demo,89);
            assertEquals(1,demo.frame().combat().hits().size());
            through(demo,90);
            assertTrue(demo.frame().combat().hits().isEmpty());
            through(demo,99);
            assertEquals(1,demo.frame().corpses().size());
            through(demo,100);
            assertTrue(demo.frame().corpses().isEmpty());
        }
        for (int alarm : List.of(70,80,81)) {
            var demo = scenario("MAGE","HUNT_MONSTER",200,combat(1,1,10,15),alarm,0);
            through(demo,120);
            assertEquals(alarm==81 ? 15 : 0,demo.heroes.getFirst().character.xp());
            assertTrue(demo.owners.isEmpty());
            assertTrue(demo.frame().combat().enemies().isEmpty());
        }
    }

    @Test void meleeReturnAndExpiredBudget() {
        for (int budget : List.of(50,62,200)) {
            var demo = scenario("FIGHTER","HUNT_MONSTER",budget,combat(1,1,50,15),500,0);
            var h = demo.heroes.getFirst();
            var goal = h.goal;
            through(demo,80);
            assertEquals(PVE_COMBAT,h.state());
            assertNotEquals(goal.point(),h.feet);
            through(demo,81);
            assertEquals(15,h.character.xp());
            if (budget==50) assertEquals(TO_CAMP,h.state());
            else {
                assertEquals(MOVING,h.state());
                assertEquals(goal,h.goal);
                through(demo,82);
                if (budget==62) assertEquals(TO_CAMP,h.state());
                else {
                    assertEquals(SEEKING,h.state());
                    assertEquals(goal.point(),h.feet);
                    assertEquals(132,h.attempt.due());
                }
            }
        }
    }

    @Test void lethalTieAndDefeat() {
        var demo = scenario("FIGHTER","HUNT_MONSTER",200,combat(1,999,10,15),500,0);
        through(demo,81);
        assertEquals(1,demo.frame().combat().hits().size());
        assertEquals(1,demo.frame().corpses().size());
        var loss = scenario("FIGHTER","HUNT_MONSTER",200,combat(9999,999,1,15),500,0);
        var hero = loss.heroes.getFirst();
        through(loss,80);
        assertTrue(loss.heroes.isEmpty());
        assertTrue(loss.owners.isEmpty());
        assertTrue(loss.frame().combat().enemies().isEmpty());
        assertEquals(0,hero.character.xp());
        assertEquals(2,loss.frame().messages().size());
    }

    @Test void replay() {
        var a = new Demo(ROOT,new String[]{"--hunt"});
        var b = new Demo(ROOT,new String[]{"--hunt"});
        for (int tick=1;tick<=2600;tick++) {
            a.tick(tick);
            b.tick(tick);
            assertEquals(a.owners,b.owners);
            assertEquals(a.frame().actors(),b.frame().actors());
            assertEquals(a.frame().labels(),b.frame().labels());
            assertEquals(a.frame().messages(),b.frame().messages());
            assertEquals(a.frame().combat(),b.frame().combat());
            assertEquals(a.frame().corpses(),b.frame().corpses());
        }
    }
}
