package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.*;
import io.github.alexsh.chattersvshorrors.events.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SaveTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    private static final Catalog DATA = Catalog.load(ROOT,false);
    private static final EventData EVENTS = EventData.load(ROOT,false);
    private static final Combat COMBAT = Combat.load(ROOT,false);
    private static final BossData BOSSES = BossData.load(ROOT,EVENTS,false);
    @TempDir Path temp;

    private Demo open(CharacterSave save,String... args) {
        return new Demo(ROOT,args,DATA,EVENTS,COMBAT,BOSSES,save);
    }

    @Test void emptyIsDifferentFromMissingAndFlagsAreExclusive() throws Exception {
        var save = new CharacterSave(temp.resolve("save/characters.json"));
        assertTrue(open(save).heroes.isEmpty());
        assertFalse(Files.exists(save.file()));
        assertEquals(15,open(save,"--demo","15","--save").heroes.size());
        for (String[] args : List.of(new String[]{"--demo","--save","--refill"},
                new String[]{"--demo","--save","--save"},new String[]{"--boss","--save"}))
            assertThrows(IllegalArgumentException.class,() -> open(save,args));
        save.write(List.of());
        assertTrue(open(save,"--demo","15","--save").heroes.isEmpty());
    }

    @Test void repeatedLaunchesRestoreOnlyLivingAtDistinctCampPoints() throws Exception {
        for (int count : List.of(0,1,23,30)) {
            var save = new CharacterSave(temp.resolve(count+"/characters.json"));
            var world = open(save,"--demo","30","--save");
            for (int i=0;i<30;i++) {
                var h = world.heroes.get(i);
                h.character.grantXp(250+i);
                world.corruption.grant(h.character,new SplittableRandom(i));
                h.character.setHp(i<count ? 1 : 0);
            }
            var expected = world.living();
            assertEquals(count,expected.size());
            for (int n=0;n<2;n++) {
                save.write(world.living());
                world = open(save,"--demo","15","--timer","120","--save");
                assertEquals(expected,world.living());
                assertEquals(count,world.heroes.stream().map(h -> h.feet).distinct().count());
                var camp = world.nav.targets.stream().filter(t -> t.activity()==Navigation.Activity.REST)
                    .map(Navigation.Target::point).toList();
                for (var h : world.heroes) {
                    assertTrue(camp.contains(h.feet));
                    assertEquals(Attempt.State.IDLE,h.state());
                    assertEquals(h.character.stats().maxHp(),h.character.hp());
                }
                assertTrue(world.owners.isEmpty());
                assertEquals(120,world.frame().cycle().seconds());
                assertTrue(world.frame().messages().isEmpty());
            }
        }
    }

    @Test void closeDuringAlarmAndBattle() throws Exception {
        var save = new CharacterSave(temp.resolve("characters.json"));
        var world = open(save,"--demo","15","--timer","16","--save");
        for (int tick=1;tick<=160;tick++) {
            world.tick(tick);
            if (tick!=1 && tick!=10 && tick!=160) continue;
            save.write(world.living());
            var reload = open(save);
            assertEquals(world.living(),reload.living());
            assertEquals(HorrorCycle.Phase.PEACE,reload.frame().cycle().phase());
            assertTrue(reload.frame().combat().enemies().isEmpty());
            assertTrue(reload.frame().corpses().isEmpty());
            assertTrue(reload.owners.isEmpty());
        }
    }
}
