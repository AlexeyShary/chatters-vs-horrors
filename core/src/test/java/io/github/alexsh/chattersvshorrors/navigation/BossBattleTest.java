package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.events.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static io.github.alexsh.chattersvshorrors.events.BossData.*;
import static io.github.alexsh.chattersvshorrors.navigation.HorrorCycle.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

class BossBattleTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    private static final Catalog HEROES = Catalog.load(ROOT,false);
    private static final Combat COMBAT = Combat.load(ROOT,false);
    private static final EventData EVENTS = EventData.load(ROOT,false);
    private static final Boss ORIGINAL = BossData.load(ROOT,EVENTS,false).pick(0);

    static BossData fixture(int index,double radius,int warning,long damage,long hp,double reaction) {
        var a = ORIGINAL.attacks().get(index);
        var attack = new Attack(a.id(),a.target(),a.count(),radius,warning,damage,10,a.weight(),a.effect());
        var boss = new Boss(ORIGINAL.id(),ORIGINAL.name(),ORIGINAL.english(),hp,0,0,0,ORIGINAL.weight(),
            ORIGINAL.xp(),ORIGINAL.sprites(),List.of(attack));
        return new BossData(List.of(boss),reaction);
    }

    private static Demo group(int count,BossData data) {
        var demo = new Demo(ROOT,new String[]{"--demo",""+count,"42","--timer","16"},HEROES,EVENTS,COMBAT,data);
        for (var h : demo.heroes) h.feet = demo.nav.boss;
        demo.tick(10);
        return demo;
    }

    private static void ticks(Demo demo,int first,int last) {
        for (int tick=first;tick<=last;tick++) demo.tick(tick);
    }

    @Test void csvRewardAndEarlyAlarmAfterVictory(@TempDir Path temp) throws Exception {
        var dir = Files.createDirectory(temp.resolve("data"));
        for (String file : List.of("boss_attacks.csv","simulation.csv"))
            Files.copy(ROOT.resolve("data/"+file),dir.resolve(file));
        Files.writeString(dir.resolve("bosses.csv"),Files.readString(ROOT.resolve("data/bosses.csv"))
            .replace(",100,50,",",1,0,").replace(",75,",",93,"));
        var data = BossData.load(temp,EVENTS,false);
        var demo = group(4,new BossData(data.bosses(),0));
        ticks(demo,160,169);
        assertTrue(demo.frame().combat().hits().isEmpty());
        assertNotNull(demo.frame().cycle().boss().warning());
        demo.tick(170);
        assertEquals(PEACE,demo.frame().cycle().phase());
        assertEquals(160,demo.frame().cycle().remainingTicks());
        assertNull(demo.frame().cycle().boss());
        assertEquals(1,demo.frame().combat().hits().size());
        assertTrue(demo.heroes.stream().allMatch(h -> h.character.xp()==93 && h.state()==Attempt.State.CELEBRATING));
        ticks(demo,171,179);
        assertTrue(demo.frame().flashes().isEmpty());
        assertTrue(demo.frame().messages().stream().anyMatch(line -> line.contains("93")));
        demo.tick(180);
        assertEquals(ALERT,demo.frame().cycle().phase());
        assertTrue(demo.heroes.stream().allMatch(h -> h.celebrateUntil==0 && h.character.xp()==93));
    }

    @Test void simultaneousStrikesFromFourClasses() {
        var demo = group(30,fixture(0,20,30,1,10000,0));
        ticks(demo,160,169);
        assertTrue(demo.frame().combat().hits().isEmpty());
        demo.tick(170);
        assertEquals(4,demo.heroes.stream().map(h -> h.character.snapshot().job().id()).distinct().count());
        assertEquals(30,demo.frame().combat().hits().size());
        assertEquals(30,demo.frame().combat().hits().stream().map(Demo.Hit::attacker).distinct().count());
    }

    @Test void rainCapsTargetsAndHitsOverlappingCirclesOnlyOnce() {
        var demo = group(2,fixture(2,20,15,40,500,0));
        demo.tick(160);
        var warning = demo.frame().cycle().boss().warning();
        assertEquals(List.of(demo.nav.boss,demo.nav.boss),warning.centers());
        assertTrue(warning.contains(new Point(demo.nav.boss.x()+20,demo.nav.boss.y())));
        ticks(demo,161,174);
        assertTrue(demo.frame().flashes().isEmpty());
        demo.tick(175);
        assertNull(demo.frame().cycle().boss().warning());
        assertEquals(2,demo.frame().flashes().size());
        assertEquals(2,demo.frame().combat().hits().stream().filter(h -> h.attacker()==BossBattle.ID).count());
        ticks(demo,176,184);
        assertNull(demo.frame().cycle().boss().warning());
        demo.tick(185);
        assertEquals(185,demo.frame().cycle().boss().warning().start());
    }

    @Test void fixedCenterAndPhysicalEscape() {
        var demo = group(1,fixture(1,20,12,1000,500,1));
        demo.tick(160);
        var center = demo.nav.boss;
        var hero = demo.heroes.getFirst();
        assertFalse(hero.path.isEmpty());
        for (int t=161;t<172;t++) {
            var previous = hero.feet;
            demo.tick(t);
            assertTrue(demo.nav.arena.covers(previous,hero.feet));
            assertTrue(previous.distance(hero.feet)<=6.00001);
            assertEquals(List.of(center),demo.frame().cycle().boss().warning().centers());
        }
        assertTrue(center.distance(hero.feet)>20);
        demo.tick(172);
        assertEquals(hero.character.stats().maxHp(),hero.character.hp());
        assertTrue(demo.frame().combat().hits().stream().noneMatch(hit -> hit.attacker()==BossBattle.ID));
        assertTrue(demo.frame().combat().hits().stream().anyMatch(hit -> hit.attacker()==hero.id));
    }

    @Test void noSafeCellStillAllowsAttacking() {
        var demo = group(1,fixture(0,500,15,1,500,1));
        ticks(demo,160,170);
        assertTrue(demo.frame().cycle().boss().hp()<500);
        assertEquals(demo.nav.boss,demo.heroes.getFirst().feet);
    }

    @Test void tooLateToEscapeAndNoRewardsOnDefeat() {
        var demo = group(1,fixture(0,35,1,5000,10000,1));
        ticks(demo,160,161);
        assertEquals(160,demo.frame().cycle().remainingTicks());
        assertTrue(demo.heroes.isEmpty());
        assertEquals(PEACE,demo.frame().cycle().phase());
        assertNull(demo.frame().cycle().boss());
        assertTrue(demo.frame().messages().getLast().contains("Выживших нет"));
        assertTrue(demo.frame().messages().stream().noneMatch(s -> s.contains("XP")));
    }

    @Test void loneRunnerPreventsDefeatAndReceivesNoRoadDamage() {
        var demo = group(2,fixture(0,1000,1,5000,10000,0));
        var runner = demo.heroes.getLast();
        runner.feet = demo.nav.spawns.getFirst();
        runner.path.addAll(demo.nav.entrance(runner.feet));
        ticks(demo,160,180);
        assertEquals(List.of(runner),demo.heroes);
        assertEquals(BATTLE,demo.frame().cycle().phase());
        assertEquals(2,demo.frame().cycle().participants().size());
        assertFalse(demo.join("Hero1"));
        assertEquals(runner.character.stats().maxHp(),runner.character.hp());
        assertNull(demo.frame().cycle().boss().warning());
        assertTrue(demo.frame().cycle().arrived().isEmpty());
    }

    @Test void runnerEarnsFullRewardAndGoesToRest() {
        var demo = new Demo(ROOT,new String[]{"--demo","2","--timer","120"},HEROES,EVENTS,COMBAT,
            fixture(0,35,15,5,1,0));
        demo.tick(1050);
        var fighter = demo.heroes.getFirst();
        fighter.feet = demo.nav.boss;
        fighter.path.clear();
        var runner = demo.heroes.getLast();
        ticks(demo,1200,1210);
        assertFalse(demo.nav.arena.contains(runner.feet));
        assertEquals(75,runner.character.xp());
        assertEquals(1,runner.character.snapshot().effects().size());
        assertEquals(1200,demo.frame().cycle().remainingTicks());
        ticks(demo,1211,1249);
        assertEquals(Attempt.State.CELEBRATING,runner.state());
        demo.tick(1250);
        assertTrue(runner.returning);
        assertEquals(Navigation.Activity.REST,runner.goal.activity());
        ticks(demo,1251,1500);
        assertEquals(runner.character.stats().maxHp(),runner.character.hp());
        assertEquals(0,runner.celebrateUntil);
    }

    @Test void noTimeoutAndNoTargetsMeansNoWarnings() {
        var demo = group(1,fixture(0,1,10,1,10000000,0));
        var hero = demo.heroes.getFirst();
        hero.feet = demo.nav.spawns.getFirst();
        ticks(demo,160,6159);
        assertEquals(BATTLE,demo.frame().cycle().phase());
        assertNull(demo.frame().cycle().boss().warning());
        assertTrue(demo.frame().combat().hits().isEmpty());
        hero.path.addAll(demo.nav.entrance(hero.feet));
        ticks(demo,6160,6400);
        assertTrue(hero.fightingBoss);
        assertTrue(demo.frame().cycle().boss().hp()<10000000);
    }

    @Test void arrivalAfterWarningIsHitAtActualPosition() {
        var demo = group(2,fixture(0,20,5,10,2000,0));
        var entering = demo.heroes.getLast();
        var exiting = demo.heroes.getFirst();
        entering.feet = new Point(demo.nav.boss.x(),demo.nav.boss.y()-42);
        demo.tick(160);
        assertTrue(demo.nav.arena.contains(entering.feet));
        var warning = demo.frame().cycle().boss().warning();
        assertFalse(warning.contains(entering.feet));
        assertTrue(warning.contains(exiting.feet));
        exiting.feet = entering.feet;
        entering.feet = demo.nav.boss;
        entering.path.clear();
        ticks(demo,161,165);
        var hits = demo.frame().combat().hits();
        assertEquals(1,hits.size());
        assertEquals(entering.feet,hits.getFirst().feet());
    }

    @Test void repeatableBossModeAndLocalizedRewards() {
        var ru = new Demo(ROOT,new String[]{"--boss","RU"});
        var en = new Demo(ROOT,new String[]{"--boss","EN"});
        assertEquals(1600,ru.frame().cycle().boss().maxHp());
        assertEquals("The Hollow One",en.frame().cycle().boss().name());
        var attacks = new HashSet<String>();
        for (int tick=1;tick<=1000 && ru.frame().cycle().phase()==BATTLE;tick++) {
            var boss = ru.frame().cycle().boss();
            if (boss.warning()!=null) attacks.add(boss.warning().attack().id());
            assertEquals(1600,boss.maxHp());
            ru.tick(tick);
            en.tick(tick);
            assertEquals(ru.frame().combat(),en.frame().combat());
            assertEquals(ru.frame().actors(),en.frame().actors());
            assertEquals(ru.frame().cycle().phase(),en.frame().cycle().phase());
        }
        assertEquals(Set.of("ABYSS_PULSE","DARK_STRIKE","TENTACLE_RAIN"),attacks);
        assertEquals(PEACE,ru.frame().cycle().phase());
        assertFalse(ru.heroes.isEmpty());
        assertTrue(ru.heroes.stream().allMatch(h -> h.character.xp()==75));
        assertTrue(ru.frame().messages().stream().anyMatch(line -> line.contains("повержен")));
        assertTrue(en.frame().messages().stream().anyMatch(line -> line.contains("defeated")));
        assertEquals(ru.frame().attributes(),en.frame().attributes());
        assertEquals(ru.heroes.size(),ru.frame().messages().stream().filter(s -> s.contains("получает порчу")).count());
        assertEquals(en.heroes.size(),en.frame().messages().stream().filter(s -> s.contains("gains corruption")).count());
        assertTrue(ru.frame().messages().stream().noneMatch(s -> s.contains("Победитель")));
        assertEquals(30-ru.heroes.size(),ru.frame().messages().stream().filter(s -> s.contains("убивает")).count());
    }

    @Test void entryWithCellCenterOutside() {
        var nav = Navigation.load(ROOT);
        var feet = new Point(515,319);
        assertTrue(nav.arena.contains(feet));
        assertFalse(nav.arena.contains(Point.center(feet.cell())));
        var path = BossBattle.route(nav,feet,c -> Point.center(c).distance(nav.boss)<=10);
        assertFalse(path.isEmpty());
        for (var p : path) {
            assertTrue(nav.arena.covers(feet,p));
            assertFalse(nav.grid.blocked.get(p.cell()));
            feet = p;
        }
    }
}
