package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.events.Attempt.State;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class NavigationTest {
    static final Path ROOT = Path.of(System.getProperty("assetsDir"));

    @Test void audit() {
        var nav = Navigation.load(ROOT);
        System.out.println("Blocked="+nav.grid.blocked.cardinality()+" reachable="+nav.reachable.cardinality()
            +" arena="+nav.arenaCells.cardinality()+" targets="+nav.targets.size());
        assertEquals(2275, nav.grid.blocked.cardinality());
        assertEquals(1260, nav.reachable.cardinality());
        assertEquals(77, nav.targets.size());
        assertEquals(2, nav.spawns.size());
        assertEquals(144, nav.arenaCells.cardinality());
        assertEquals(148, java.util.stream.IntStream.range(0, Grid.SIZE)
            .filter(i -> nav.arena.contains(Point.center(i))).count());
        for (var spawn : nav.spawns) {
            var entry = nav.entrance(spawn).getLast();
            var path = nav.inside(entry.cell(), nav.boss.cell());
            assertFalse(path.isEmpty());
            for (int i=1;i<path.size();i++) assertTrue(nav.arena.covers(path.get(i-1),path.get(i)));
        }
    }

    @Test void geometryAndShortestPath() {
        var g = new Grid();
        g.block(Region.rectangle(10,440,10,10));
        g.block(Region.rectangle(12,442,1,1));
        assertEquals(1,g.blocked.cardinality());
        assertEquals(5,g.route(Point.center(0),Point.center(2)).size());
        g.block(Region.rectangle(-30,445,31,20));
        assertEquals(2,g.blocked.cardinality());
        assertTrue(g.route(Point.center(0),Point.center(2)).isEmpty());
        var notch = new Region(List.of(new Point(0,0),new Point(30,0),new Point(30,30),
            new Point(20,30),new Point(20,10),new Point(10,10),new Point(10,30),new Point(0,30)));
        assertFalse(notch.blocks(new Point(15,15)));
        assertFalse(notch.covers(new Point(5,15),new Point(25,15)));
        assertTrue(notch.covers(new Point(5,10),new Point(25,10)));
        assertThrows(IllegalArgumentException.class, () -> new Region(List.of(new Point(0,0),
            new Point(10,10),new Point(10,0),new Point(0,10))));
    }

    @Test void ellipsesUseTrueContour() {
        var oval = Region.ellipse(0,0,100,60);
        assertFalse(oval.blocks(new Point(5,5)));
        assertTrue(oval.blocks(new Point(45,5)));
        assertFalse(oval.blocks(new Point(45,-5)));
        assertFalse(Region.rectangle(0,0,10,10).overlaps(oval));
        assertTrue(Region.rectangle(40,0,10,10).overlaps(oval));
    }

    @Test void optionsAndMovement() {
        assertEquals(10, Demo.Options.parse(new String[]{"--demo"}).count());
        for (String invalid : List.of("0","31"))
            assertThrows(IllegalArgumentException.class, () -> Demo.Options.parse(new String[]{"--demo",invalid}));
        var h = new Demo.Hero(1,new Point(0,0),Catalog.load(ROOT,false).generate(new SplittableRandom(42)));
        h.path.addAll(List.of(new Point(10,0),new Point(10,50)));
        for (int i=0;i<10;i++) h.move(6);
        assertEquals(new Point(10,50),h.feet);
        h.path.add(new Point(23,50));
        h.move(6);
        h.move(6);
        assertEquals(22,h.feet.x());
        h.move(6);
        assertEquals(23,h.feet.x());
    }

    @Test void mixedDemoRepeatsAfterRestWithoutTavern() {
        var demo = new Demo(ROOT,new String[]{"--demo","30","0"});
        assertEquals(30,demo.heroes.size());
        var rested = new HashSet<Integer>();
        var states = EnumSet.noneOf(State.class);
        boolean repeated = false;
        for (int tick=1;tick<=2600;tick++) {
            demo.tick(tick);
            for (var h : demo.heroes) {
                if (h.goal!=null) assertNotEquals(Navigation.Activity.DRINK,h.goal.activity());
                states.add(h.state());
                if (h.rest!=null) rested.add(h.id);
                if (rested.contains(h.id) && h.attempt!=null) repeated = true;
            }
        }
        assertTrue(repeated);
        assertTrue(states.contains(State.FISHING));
        assertTrue(states.contains(State.PVE_COMBAT));
        assertFalse(demo.frame().messages().isEmpty());
    }

    @Test void reservationsAndReplay() {
        var args = new String[]{"--navigation","30","42"};
        var a = new Demo(ROOT,args);
        var b = new Demo(ROOT,args);
        assertEquals(2,a.heroes.stream().map(h -> h.feet).distinct().count());
        var first = a.heroes.getFirst();
        var second = a.heroes.get(1);
        var target = a.nav.targets.getFirst();
        assertTrue(a.reserve(first,target));
        assertFalse(a.reserve(second,target));
        a.cancel(first);
        assertTrue(a.reserve(second,target));
        a.cancel(first);
        assertEquals(second.id,a.owners.get(target.id()));
        a.cancel(second);
        for (int tick=1;tick<=600;tick++) {
            a.tick(tick);
            b.tick(tick);
            assertEquals(a.frame().actors(),b.frame().actors());
            assertEquals(30,a.owners.size());
            for (var h : a.heroes) {
                assertFalse(a.nav.grid.blocked.get(h.feet.cell()));
                assertEquals(h.id,a.owners.get(h.goal.id()));
            }
        }
        assertTrue(a.heroes.stream().allMatch(h -> h.visits>=2));
        a.remove(second);
        assertEquals(29,a.owners.size());
    }

    private static Path copyData(Path root) throws Exception {
        Files.createDirectories(root.resolve("maps"));
        Files.createDirectories(root.resolve("data"));
        for (String file : List.of("classes.csv","simulation.csv","base_stats.csv","personalities.csv","experience.csv"))
            Files.copy(ROOT.resolve("data/"+file),root.resolve("data/"+file));
        return root.resolve("maps/world.tmx");
    }

    @Test void editedMap(@TempDir Path root) throws Exception {
        Path file = copyData(root);
        String original = Files.readString(ROOT.resolve("maps/world.tmx"));
        String one = original.replace("x=\"784.667\" y=\"417\"", "x=\"1\" y=\"1\"");
        Files.writeString(file,one);
        assertEquals(1,Navigation.load(root).spawns.size());
        Files.writeString(file,one.replace("x=\"24\" y=\"418\"","x=\"2\" y=\"2\""));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Navigation.load(root))
            .getMessage().contains("SpawnPoints"));
        Files.writeString(file,original.replace("x=\"142\" y=\"323.5\"","x=\"1\" y=\"1\""));
        assertEquals(76,Navigation.load(root).targets.size());
        Files.writeString(file,original.replace("x=\"428.909\" y=\"238\"","x=\"1\" y=\"1\""));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Navigation.load(root))
            .getMessage().contains("REST"));
        Files.writeString(file,original.replaceFirst("(?s)<object id=\"491\".*?</object>",""));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Navigation.load(root))
            .getMessage().contains("PvpPoints"));
        Files.writeString(file,original.replaceFirst("<ellipse/>","<polyline points=\"0,0 1,1\"/>"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Navigation.load(root))
            .getMessage().contains("Collisions #361"));
        Files.writeString(file,original.replace("x=\"451\" y=\"69.6667\"","x=\"1\" y=\"1\""));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Navigation.load(root))
            .getMessage().contains("BossArena"));
        Files.writeString(file,original.replaceFirst("(?s)<object id=\"495\".*?</object>",
            "<object id=\"495\" x=\"430\" y=\"60\" width=\"50\" height=\"40\">"
            +"<properties><property name=\"id\" value=\"BOSS_ARENA\"/></properties></object>"));
        assertEquals(20,Navigation.load(root).arenaCells.cardinality());
        String reduced = original;
        for (var t : Navigation.load(ROOT).targets.stream().filter(t -> t.activity()!=Navigation.Activity.REST)
            .limit(17).toList()) {
            reduced = reduced.replaceFirst("(?s)<object [^>]*name=\""+t.id()+"\"[^>]*>.*?</object>","");
        }
        Files.writeString(file,reduced);
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Navigation.load(root))
            .getMessage().contains("more than 30"));
    }

    @Test void singleHeroRetriesAndVisitsCamp() {
        var demo = new Demo(ROOT,new String[]{"--navigation","1","42"});
        var h = demo.heroes.getFirst();
        demo.nav.targets.forEach(t -> demo.owners.put(t.id(),99));
        demo.tick(1);
        assertNull(h.goal);
        demo.owners.clear();
        demo.tick(2);
        assertNotNull(h.goal);
        for (int tick=3;tick<=600;tick++) demo.tick(tick);
        assertTrue(h.visits>=3);
        assertEquals(1,demo.owners.size());
    }
}
