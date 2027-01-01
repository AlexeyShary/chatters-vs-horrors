package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.*;
import io.github.alexsh.chattersvshorrors.events.*;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BalanceTest {
    private static final Path ROOT = Path.of(System.getProperty("liveAssetsDir"));

    @Test void liveContentAndEveryAttackAreReachable() {
        var data = EventData.load(ROOT,true);
        var heroes = Catalog.load(ROOT,true);
        var combat = Combat.load(ROOT,true);
        var bosses = BossData.load(ROOT,data,true);
        assertTrue(heroes.jobs().size()>=6);
        assertTrue(combat.monsters().size()>=12);
        assertTrue(bosses.bosses().size()>=5);
        var rng = new SplittableRandom(42);
        var attacks = new HashSet<String>();
        for (int i=0;i<10000;i++)
            attacks.add(bosses.pick(rng.nextDouble()).pick(rng.nextDouble()).id());
        for (var boss : bosses.bosses()) for (var attack : boss.attacks())
            assertTrue(attacks.contains(attack.id()),attack.id());
    }

    @Test void bossHealthHasFiveHeroFloorAndInterpolates() {
        var bosses = BossData.load(ROOT,EventData.load(ROOT,false),false);
        assertEquals(3,bosses.damageMultiplier(1));
        assertEquals(3,bosses.damageMultiplier(4));
        assertEquals(1,bosses.damageMultiplier(5));
        assertEquals(1,bosses.damageMultiplier(30));
        for (var boss : bosses.bosses()) {
            assertEquals(6,boss.hpPercent().size());
            for (int n=1;n<5;n++) assertEquals(boss.health(5),boss.health(n));
            for (int n=6;n<=30;n++) assertTrue(boss.health(n)>boss.health(n-1));
            assertEquals(boss.base()+30*boss.perPlayer(),boss.health(30));
            double percent = (3*boss.hpPercent().get(0)+2*boss.hpPercent().get(1))/5d;
            assertEquals(Math.round((boss.base()+7*boss.perPlayer())*percent/100),boss.health(7));
        }
    }

    @Test void healthRollIncludesBothLimitsAndReplaysFromSeed() {
        var data = BossData.load(ROOT,EventData.load(ROOT,false),false);
        assertEquals(25,data.hpSpread());
        var first = new SplittableRandom(42);
        var replay = new SplittableRandom(42);
        for (var boss : data.bosses()) for (int count : List.of(1,5,15,30)) {
            long base = boss.health(count);
            var results = new HashSet<Long>();
            for (int i=0;i<1000;i++) {
                long roll = data.rollHealth(boss,count,first);
                assertEquals(roll,data.rollHealth(boss,count,replay));
                results.add(roll);
            }
            var expected = new HashSet<Long>();
            for (int percent=75;percent<=125;percent++) expected.add((base*percent+50)/100);
            assertEquals(expected,results);
        }
    }

    @Test void samplingDoesNotChangeTheGame() {
        String[] args = {"--demo","30","42","--timer","420"};
        var regular = new Demo(ROOT,args);
        var measured = new Demo(ROOT,args);
        measured.sample = new Balance.Sample();
        long maxHp = 0;
        for (int tick=1;tick<=16200;tick++) {
            regular.tick(tick);
            measured.tick(tick);
            if (tick==4049) assertEquals(HorrorCycle.Phase.PEACE,regular.frame().cycle().phase());
            if (tick==4050) assertEquals(HorrorCycle.Phase.ALERT,regular.frame().cycle().phase());
            if (tick==4200) assertEquals(HorrorCycle.Phase.BATTLE,regular.frame().cycle().phase());
            var boss = regular.frame().cycle().boss();
            if (tick==4200) maxHp = boss.maxHp();
            if (boss!=null) assertEquals(maxHp,boss.maxHp());
            if (tick%100==0) assertEquals(regular.living(),measured.living());
            if (tick>4200 && regular.cycle.peaceful()) {
                assertTrue(measured.cycle.peaceful());
                assertEquals(regular.living(),measured.living());
                assertEquals(30-regular.heroes.size(),measured.sample.ended);
                assertTrue(measured.cycle.snapshot(measured,tick).participants().isEmpty());
                return;
            }
        }
        fail("Seed 42 did not complete");
    }
}
