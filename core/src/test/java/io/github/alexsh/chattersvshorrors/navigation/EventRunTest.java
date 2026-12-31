package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.events.*;
import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class EventRunTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    private static final EventData DATA = EventData.load(ROOT,false);
    private static final Catalog CATALOG = Catalog.load(ROOT,false);

    private Demo run(EventData data,String... args) {
        return new Demo(ROOT,args,CATALOG,data);
    }

    @Test void repeatWithAndWithoutEffects() {
        var stripped = new HashMap<String,EventData.Activity>();
        DATA.activities().forEach((id,a) -> stripped.put(id,new EventData.Activity(id,a.duration(),a.min(),a.max(),
            a.events().stream().map(e -> new EventData.Event(e.id(),e.type(),e.weight(),e.xp(),null,e.ru(),e.en())).toList())));
        var a = run(DATA,"--events");
        var b = run(DATA,"--events");
        var c = run(new EventData(stripped,Map.of(),DATA.timing()),"--events");
        Set<String> seen = new HashSet<>();
        for (int tick=1;tick<=2100;tick++) {
            a.tick(tick);
            b.tick(tick);
            c.tick(tick);
            for (var other : List.of(b,c)) {
                assertEquals(a.frame().actors(),other.frame().actors());
                assertEquals(a.frame().labels(),other.frame().labels());
                assertEquals(a.frame().messages(),other.frame().messages());
            }
            assertTrue(c.frame().flashes().isEmpty());
            a.frame().flashes().forEach(f -> seen.add(f.effect().id()));
        }
        assertEquals(DATA.effects().keySet(),seen);
        assertFalse(a.frame().messages().isEmpty());
        assertTrue(a.owners.isEmpty());
        assertTrue(a.heroes.stream().allMatch(h -> h.finished));
    }

    @Test void alarmReleasesAllAndFreezesAwards() {
        var a = run(DATA,"--events","EN","300");
        for (int i=1;i<300;i++) a.tick(i);
        var before = a.frame();
        assertFalse(a.owners.isEmpty());
        for (int i=300;i<700;i++) a.tick(i);
        assertTrue(a.owners.isEmpty());
        assertEquals(before.messages(),a.frame().messages());
        before.labels().forEach((id,label) -> assertEquals(label.xp(),a.frame().labels().get(id).xp()));
    }

    @Test void overlappingEffectsRetainResultPositionAfterDeath() {
        var effect = new EventData.Effect("TEST",ROOT,4,6,3,-7);
        var death = new EventData.Event("DEATH",EventData.Type.INSTANT_DEATH,java.math.BigDecimal.ONE,0,
            effect,"{hero} погиб","{hero} died");
        var data = new EventData(Map.of("FISH",new EventData.Activity("FISH",1,1,1,List.of(death))),Map.of(),DATA.timing());
        var demo = run(data,"--events");
        demo.heroes.subList(2,30).clear();
        var point = demo.nav.targets.stream().filter(t -> t.activity()==Navigation.Activity.FISH).findFirst().orElseThrow();
        for (var h : demo.heroes) {
            h.feet = point.point();
            h.goal = point;
        }
        demo.tick(1);
        demo.tick(2);
        assertTrue(demo.frame().actors().isEmpty());
        assertEquals(2,demo.frame().flashes().size());
        var flash = demo.frame().flashes().getFirst();
        assertEquals(point.point().x()+3-12,flash.left(24));
        assertEquals(point.point().y()-7,flash.bottom());
        demo.tick(3);
        assertEquals(point.point(),flash.anchor());
    }

    @Test void alarmOnExactResultTick() {
        var reward = DATA.activities().get("FISH").events().getFirst();
        var data = new EventData(Map.of("FISH",new EventData.Activity("FISH",5,7,7,List.of(reward))),Map.of(),DATA.timing());
        for (int alarm : List.of(27,28)) {
            var demo = run(data,"--events","RU",Integer.toString(alarm));
            demo.heroes.subList(1,30).clear();
            var h = demo.heroes.getFirst();
            h.goal = demo.nav.targets.stream().filter(t -> t.activity()==Navigation.Activity.FISH).findFirst().orElseThrow();
            h.feet = h.goal.point();
            demo.owners.put(h.goal.id(),h.id);
            for (int i=20;i<=68;i++) demo.tick(i);
            assertEquals(alarm==27 ? 0 : reward.xp(),h.character.xp());
            assertEquals(alarm==27 ? 0 : 1,demo.frame().messages().size());
            assertTrue(demo.owners.isEmpty());
        }
    }

    @Test void oneRemainingPair() {
        var drink = DATA.activities().get("DRINK");
        var duel = drink.events().stream().filter(e -> e.type()==EventData.Type.PVP).findFirst().orElseThrow();
        var data = new EventData(Map.of("DRINK",new EventData.Activity("DRINK",10,1,1,List.of(duel))),Map.of(),DATA.timing());
        var demo = run(data,"--events");
        demo.nav.arenas.removeLast();
        demo.heroes.subList(4,30).clear();
        var points = demo.nav.targets.stream().filter(t -> t.activity()==Navigation.Activity.DRINK).toList();
        for (var h : demo.heroes) {
            var point = points.get(h.id-1);
            h.feet = point.point();
            h.goal = point;
        }
        demo.tick(1);
        demo.tick(2);
        assertEquals(2,demo.heroes.stream().filter(h -> h.attempt.state()==Attempt.State.PVP_COMBAT).count());
        assertTrue(demo.frame().messages().isEmpty());
        for (int i=3;i<=1000 && demo.frame().messages().size()<3;i++) demo.tick(i);
        assertEquals(3,demo.frame().messages().size());
        assertEquals(2,demo.heroes.stream().filter(h -> h.character.xp()==duel.xp()).count());
    }
}
