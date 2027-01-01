package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.twitch.Irc;
import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.characters.CharacterSave;
import io.github.alexsh.chattersvshorrors.events.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static io.github.alexsh.chattersvshorrors.twitch.Irc.Action.*;
import static org.junit.jupiter.api.Assertions.*;

class ChatTest {
    @Test void regularSessionsUseFreshSeedsAndCanBeReplayed(@TempDir Path temp) {
        var root = Path.of(System.getProperty("assetsDir"));
        var catalog = Catalog.load(root,false);
        var events = EventData.load(root,false);
        var combat = Combat.load(root,false);
        var bosses = BossData.load(root,events,false);
        var save = new CharacterSave(temp.resolve("characters.json"));
        var seeds = new java.util.concurrent.atomic.AtomicLong(100);
        java.util.function.Supplier<Demo> launch = () -> new Demo(root,new String[0],catalog,
            events,combat,bosses,save,seeds::getAndIncrement);
        var first = launch.get();
        var second = launch.get();
        assertEquals(100,first.seed());
        assertEquals(101,second.seed());
        seeds.set(first.seed());
        var replay = launch.get();
        for (var game : java.util.List.of(first,second,replay)) {
            assertTrue(game.living().isEmpty());
            for (int i=0;i<10;i++) game.receive(new Irc.Input("guest"+i,CHAT));
            game.tick(1);
        }
        assertNotEquals(first.living(),second.living());
        assertEquals(first.living(),replay.living());
        assertEquals(42,Demo.Options.parse(new String[]{"--demo","15"}).seed());
        assertEquals(123,Demo.Options.parse(new String[]{"--demo","15","123"}).seed());
    }

    private static Demo world() {
        var demo = new Demo(Path.of(System.getProperty("assetsDir")),new String[]{"--demo","1","--timer","16"});
        demo.remove(demo.heroes.getFirst());
        return demo;
    }

    @Test void autoJoinLimitCanFillEverySlotOrRequireJoin() {
        var d = world();
        d.autoJoinLimit(30);
        for (int i=0;i<31;i++) d.receive(new Irc.Input("user"+i,CHAT));
        d.tick(1);
        assertEquals(30,d.heroes.size());
        d.remove(d.heroes.getFirst());
        d.receive(new Irc.Input("next",CHAT));
        d.tick(2);
        assertEquals("next",d.heroes.getLast().nick());
        d.autoJoinLimit(0);
        d.remove(d.heroes.getFirst());
        d.receive(new Irc.Input("last",CHAT));
        d.tick(3);
        assertEquals(29,d.heroes.size());
        d.receive(new Irc.Input("last",JOIN));
        d.tick(4);
        assertEquals("last",d.heroes.getLast().nick());
    }

    @Test void automaticEntryStopsAtTenAndManualAtThirty() {
        var d = world();
        d.receive(new Irc.Input("Alice",FISH));
        d.receive(new Irc.Input("alice",CHAT));
        for (int i=0;i<10;i++) d.receive(new Irc.Input("user"+i,CHAT));
        d.tick(1);
        assertEquals(10,d.heroes.size());
        assertNull(d.heroes.getFirst().priority);
        assertEquals("Alice",d.heroes.getFirst().nick());
        assertEquals("alice",d.heroes.get(1).nick());
        d.receive(new Irc.Input("Alice",JOIN));
        d.receive(new Irc.Input("stranger",HUNT));
        for (int i=0;i<21;i++) d.receive(new Irc.Input("join"+i,JOIN));
        d.tick(2);
        assertEquals(30,d.heroes.size());
        assertEquals("join19",d.heroes.getLast().nick());
        d.remove(d.heroes.getFirst());
        d.tick(3);
        assertEquals(29,d.heroes.size());
        d.receive(new Irc.Input("Alice",JOIN));
        d.tick(4);
        assertEquals(30,d.heroes.size());
        assertNull(d.heroes.getLast().priority);
    }

    @Test void waitsForSeatAndConsumesOnlyAtStart() {
        var d = world();
        d.join("a");
        var h = d.heroes.getFirst();
        d.nav.targets.forEach(t -> d.owners.put(t.id(),999));
        d.receive(new Irc.Input("a",DRINK));
        d.receive(new Irc.Input("a",FISH));
        d.tick(1);
        assertEquals(Navigation.Activity.FISH,h.priority);
        d.owners.clear();
        d.tick(2);
        assertEquals(Navigation.Activity.FISH,h.goal.activity());
        assertEquals(Navigation.Activity.FISH,h.priority);
        h.feet = h.goal.point();
        h.path.clear();
        d.tick(3);
        assertNull(h.priority);
        var attempt = h.attempt;
        d.receive(new Irc.Input("a",HUNT));
        d.tick(4);
        assertSame(attempt,h.attempt);
        assertEquals(Navigation.Activity.HUNT,h.priority);
    }

    @Test void resetRemovesHeroesAndQueuedChatInAnyPhase() {
        for (int tick : new int[]{2,10,160}) {
            var d = world();
            d.join("a");
            d.join("b");
            d.tick(1);
            if (tick>=10) d.tick(10);
            if (tick>=160) d.tick(160);
            d.receive(new Irc.Input("old",JOIN));
            d.resetHeroes();
            assertTrue(d.living().isEmpty());
            d.tick(tick+1);
            assertTrue(d.heroes.isEmpty());
            assertTrue(d.owners.isEmpty());
            assertTrue(d.frame().actors().isEmpty());
            assertTrue(d.frame().combat().enemies().isEmpty());
            assertEquals(2,d.frame().corpses().stream().filter(c -> c.id()>0).count());
            assertNull(d.frame().cycle().boss());
            if (tick==10) d.tick(160);
            assertTrue(d.join("a"));
            assertEquals(0,d.heroes.getFirst().character.xp());
        }
    }

    @Test void timerUpdatesOnlyInPeace() {
        var d = world();
        assertThrows(IllegalArgumentException.class,() -> d.timer(15));
        d.tick(10);
        d.timer(120);
        d.tick(11);
        assertEquals(HorrorCycle.Phase.ALERT,d.frame().cycle().phase());
        d.tick(160);
        d.tick(161);
        assertEquals(120,d.frame().cycle().seconds());
        d.timer(120);
        d.tick(201);
        assertEquals(116,d.frame().cycle().seconds());
    }

    @Test void noReplayAfterChannelChangeAlarmOrBattle() {
        var d = world();
        d.receive(new Irc.Input("old",JOIN));
        d.clearChat();
        d.tick(1);
        assertTrue(d.heroes.isEmpty());
        d.join("a");
        d.receive(new Irc.Input("alarm",JOIN));
        d.tick(10);
        d.receive(new Irc.Input("later",JOIN));
        d.tick(160);
        d.receive(new Irc.Input("battle",JOIN));
        d.receive(new Irc.Input("a",DRINK));
        for (int i=161;i<=3000 && !d.cycle.peaceful();i++) d.tick(i);
        assertTrue(d.cycle.peaceful());
        assertTrue(d.heroes.stream().allMatch(h -> h.nick().equals("a") && h.priority==null));
    }
}
