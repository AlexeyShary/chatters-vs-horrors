package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.events.*;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.alexsh.chattersvshorrors.navigation.HorrorCycle.Phase.*;

class PermadeathTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));

    private Demo scenario(boolean refill,boolean lethal) {
        String[] args = refill ? new String[]{"--demo","1","--timer","16","--refill"}
            : new String[]{"--demo","1","--timer","16"};
        var boss = lethal ? BossBattleTest.fixture(0,1000,1,5000,10000,0)
            : BossBattleTest.fixture(0,20,30,1,1,0);
        return new Demo(ROOT,args,Catalog.load(ROOT,false),EventData.load(ROOT,false),Combat.load(ROOT,false),boss);
    }

    @Test void fiveWinsOnlyFourEffects() {
        var demo = scenario(false,false);
        var h = demo.heroes.getFirst();
        for (int i=0;i<5;i++) {
            h.feet = demo.nav.boss;
            demo.tick(i*170+10);
            for (int t=160;t<=170;t++) demo.tick(i*170+t);
            assertEquals(PEACE,demo.frame().cycle().phase());
            assertEquals(75L*(i+1),h.character.xp());
            assertTrue(demo.frame().labels().get(h.id).corrupted());
        }
        var effects = h.character.snapshot().effects();
        assertEquals(4,effects.size());
        assertEquals(4,effects.stream().map(e -> e.id()).distinct().count());
        assertEquals(4,demo.frame().messages().stream().filter(s -> s.contains("получает порчу")).count());
    }

    @Test void wipeAndNewLifeBeforeCorpseExpires() {
        for (boolean refill : List.of(false,true)) {
            var demo = scenario(refill,true);
            var old = demo.heroes.getFirst();
            old.feet = demo.nav.boss;
            old.character.grantXp(500);
            demo.corruption.grant(old.character,new SplittableRandom(1));
            old.character.setHp(1);
            demo.tick(10);
            assertFalse(demo.join("Another"));
            demo.tick(160);
            assertFalse(demo.join("Another"));
            demo.tick(161);
            assertTrue(demo.heroes.isEmpty());
            assertTrue(demo.owners.isEmpty());
            assertEquals(500,old.character.xp());
            assertEquals(1,old.character.snapshot().effects().size());
            demo.tick(162);
            assertEquals(refill ? 1 : 0,demo.heroes.size());
            if (!refill) assertTrue(demo.join(old.nick()));
            assertFalse(demo.join(old.nick()));
            var fresh = demo.heroes.getFirst();
            assertNotEquals(old.id,fresh.id);
            assertEquals(old.nick(),fresh.nick());
            assertEquals(0,fresh.character.xp());
            assertEquals(1,fresh.character.level());
            assertEquals(fresh.character.stats().maxHp(),fresh.character.hp());
            assertTrue(fresh.character.snapshot().effects().isEmpty());
            demo.tick(460);
            assertEquals(old.id,demo.frame().corpses().getFirst().id());
            demo.tick(461);
            assertTrue(demo.frame().corpses().isEmpty());
        }
    }

    @Test void capacityAndFlags() {
        var demo = scenario(false,false);
        assertFalse(demo.join(" "));
        assertTrue(demo.join("hero1"));
        for (int i=2;i<30;i++) assertTrue(demo.join("Hero"+i));
        assertFalse(demo.join("Full"));
        assertThrows(IllegalArgumentException.class,() -> new Demo(ROOT,new String[]{"--hunt","--refill"}));
        assertThrows(IllegalArgumentException.class,() -> new Demo(ROOT,new String[]{"--boss","--refill","--refill"}));
    }

    @Test void localizedCyclesHaveSameLivesAndEffects() {
        var ru = new Demo(ROOT,new String[]{"--cycle","RU","--refill"});
        var en = new Demo(ROOT,new String[]{"--cycle","--refill","EN"});
        int battles = 0;
        for (int tick=1;tick<=1200;tick++) {
            var phase = ru.frame().cycle().phase();
            ru.tick(tick);
            en.tick(tick);
            assertEquals(ru.frame().attributes(),en.frame().attributes());
            assertEquals(ru.frame().actors(),en.frame().actors());
            assertEquals(ru.frame().corpses(),en.frame().corpses());
            if (phase==BATTLE && ru.frame().cycle().phase()==PEACE) battles++;
            if (phase==PEACE && ru.frame().cycle().phase()==PEACE)
                assertEquals(30,ru.heroes.size()+ru.frame().corpses().stream()
                    .filter(body -> body.id()>0 && body.since()==ru.frame().tick()).count());
        }
        assertTrue(battles>=2);
        assertTrue(ru.heroes.stream().anyMatch(h -> h.id>30));
    }
}
