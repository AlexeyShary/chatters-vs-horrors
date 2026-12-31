package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.events.*;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;

import static io.github.alexsh.chattersvshorrors.events.Attempt.State.*;
import static io.github.alexsh.chattersvshorrors.events.EventData.Type.*;
import static io.github.alexsh.chattersvshorrors.navigation.Navigation.Activity.DRINK;
import static org.junit.jupiter.api.Assertions.*;

class TavernTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    private static final EventData DATA = EventData.load(ROOT,false);

    private Demo seated(int count,int duration,int alarm,EventData.Type... types) {
        var pool = new HashMap<>(DATA.activities());
        var events = pool.get("DRINK").events().stream().filter(e -> List.of(types).contains(e.type())).toList();
        pool.put("DRINK",new EventData.Activity("DRINK",duration,1,1,events));
        var demo = new Demo(ROOT,new String[]{"--tavern","EN",String.valueOf(alarm)},
            io.github.alexsh.chattersvshorrors.characters.Catalog.load(ROOT,false),
            new EventData(pool,DATA.effects(),DATA.timing()));
        demo.heroes.subList(count,demo.heroes.size()).clear();
        var seats = demo.nav.targets.stream().filter(t -> t.activity()==DRINK).toList();
        for (var h : demo.heroes) {
            var seat = seats.get(h.id-1);
            h.feet = seat.point();
            assertTrue(demo.reserve(h,seat));
        }
        demo.tick(1);
        return demo;
    }

    @Test void solitaryVisitorCompletesTwoCycles() {
        var demo = seated(1,1,5000,XP,SOCIAL_XP,PVP);
        var h = demo.heroes.getFirst();
        assertEquals(0,h.character.xp());
        for (int t=2;t<2000 && h.character.xp()<2;t++) demo.tick(t);
        assertEquals(2,h.character.xp());
        assertEquals(3,h.visits);
        assertTrue(h.returning);
    }

    @Test void socialUsesPositionNotOccupation() {
        for (boolean inside : List.of(false,true)) {
            var demo = seated(2,100,500,SOCIAL_XP);
            var passer = demo.heroes.getLast();
            demo.cancel(passer);
            passer.attempt = null;
            passer.returning = true;
            if (!inside) passer.feet = demo.nav.spawns.getFirst();
            demo.tick(2);
            assertEquals(inside,demo.nav.tavern.contains(passer.feet));
            assertTrue(passer.walking);
            for (var h : demo.heroes) assertEquals(inside ? 3 : 0,h.character.xp());
            assertEquals(inside ? 1 : 0,demo.frame().messages().size());
        }
    }

    @Test void twoPairsAndAlarmDuringApproach() {
        var demo = seated(6,1000,3,PVP);
        demo.tick(2);
        var duels = demo.heroes.stream().map(h -> h.duel).filter(Objects::nonNull).distinct().toList();
        assertEquals(2,duels.size());
        assertNotEquals(duels.getFirst().arena,duels.getLast().arena);
        assertEquals(2,demo.owners.size());
        assertEquals(2,demo.heroes.stream().filter(h -> h.state()==DRINKING).count());
        assertTrue(demo.frame().messages().isEmpty());
        demo.tick(3);
        assertTrue(demo.owners.isEmpty());
        assertTrue(demo.heroes.stream().allMatch(h -> h.duel==null && h.path.isEmpty() && h.character.xp()==0));
    }

    @Test void thresholdUsesActualLossAndInitialMaximum() {
        var demo = seated(2,1000,500,PVP);
        demo.tick(2);
        var duel = demo.heroes.getFirst().duel;
        for (int t=3;t<300 && !duel.started();t++) demo.tick(t);
        var fighter = duel.a;
        assertEquals(fighter.initialHp,fighter.hero.character.hp());
        long limit = (fighter.maximum+1)/2;
        long before = fighter.maximum;
        fighter.damage(limit-1);
        assertFalse(fighter.defeated());
        fighter.hero.character.grantXp(50);
        assertTrue(fighter.hero.character.stats().maxHp()>before);
        fighter.damage(1);
        assertTrue(fighter.defeated());
        assertEquals(before,fighter.maximum);
        assertEquals(limit,fighter.lost);
        assertEquals(fighter.hero.character.stats().maxHp()-limit,fighter.hero.character.hp());
        fighter.maximum = 21;
        fighter.lost = 10;
        assertFalse(fighter.defeated());
        fighter.damage(1);
        assertTrue(fighter.defeated());
    }

    @Test void fatalStrikeNoCounterAndAlarmHasPriority() {
        var demo = seated(2,1,1000,PVP);
        for (var h : demo.heroes) h.character.setHp(1);
        int start = 0,firstHit = 0,tick = 1;
        while (demo.heroes.size()==2 && tick<500) {
            demo.tick(++tick);
            if (start==0 && !demo.frame().messages().isEmpty()) start = tick;
            if (firstHit==0 && !demo.frame().combat().hits().isEmpty()) firstHit = tick;
        }
        assertTrue(start>2 && firstHit>=start+10);
        assertEquals(1,demo.heroes.size());
        assertEquals(1,demo.frame().corpses().size());
        assertFalse(demo.owners.containsValue(demo.frame().corpses().getFirst().id()));
        assertEquals(5,demo.heroes.getFirst().character.xp());
        assertTrue(demo.heroes.getFirst().returning);
        assertEquals(2,demo.frame().messages().size());
        assertTrue(demo.frame().messages().getLast().contains("defeats"));
        assertEquals(1,demo.frame().combat().hits().stream().filter(hit -> hit.damage()>0).count());
        var interrupted = seated(2,1,tick,PVP);
        for (var h : interrupted.heroes) h.character.setHp(1);
        for (int t=2;t<=tick;t++) interrupted.tick(t);
        assertTrue(interrupted.heroes.stream().allMatch(h -> h.character.hp()==1 && h.character.xp()==0 && h.duel==null));
        assertEquals(1,interrupted.frame().messages().size());
        assertTrue(interrupted.owners.isEmpty());
    }

    @Test void survivorsKeepBudgetOrLeaveWhenSeatsTaken() {
        for (boolean full : List.of(false,true)) {
            var demo = seated(2,1000,2000,PVP);
            var initial = demo.heroes.getFirst().attempt;
            demo.tick(2);
            if (full) demo.nav.targets.stream().filter(t -> t.activity()==DRINK).forEach(t -> demo.owners.put(t.id(),99));
            int t = 2;
            while (demo.heroes.getFirst().duel!=null && t<500) demo.tick(++t);
            assertEquals(3,demo.frame().messages().size());
            for (var h : demo.heroes) {
                assertEquals(5,h.character.xp());
                assertEquals(full,h.returning);
                assertEquals(full,h.goal==null);
            }
            if (!full) {
                assertSame(initial,demo.heroes.getFirst().attempt);
                assertFalse(initial.expired(1000));
                assertTrue(initial.expired(1001));
                while (demo.heroes.stream().noneMatch(h -> h.state()==DRINKING) && t<600) demo.tick(++t);
                assertTrue(t<600);
            }
        }
    }

    @Test void budgetExpiresOnReturnJourney() {
        var baseline = seated(2,1000,2000,PVP);
        int end = 2;
        baseline.tick(end);
        while (baseline.heroes.getFirst().duel!=null && end<500) baseline.tick(++end);
        assertTrue(end<500);
        var demo = seated(2,end,2000,PVP);
        for (int tick=2;tick<=end;tick++) demo.tick(tick);
        assertEquals(2,demo.owners.size());
        assertTrue(demo.heroes.stream().allMatch(h -> h.state()==MOVING));
        demo.tick(end+1);
        assertTrue(demo.owners.isEmpty());
        assertTrue(demo.heroes.stream().allMatch(h -> h.returning && h.attempt==null && h.path.isEmpty()));
    }

    @Test void quarrelCanLevelUpFighterWithoutInterruptingDuel() {
        var demo = seated(3,1000,2000,PVP);
        demo.tick(2);
        var duel = demo.heroes.getFirst().duel;
        int tick = 2;
        while (!duel.started() && tick<300) demo.tick(++tick);
        assertTrue(duel.started());
        var visitor = demo.heroes.stream().filter(h -> h.duel==null).findFirst().orElseThrow();
        var quarrel = DATA.activities().get("DRINK").events().stream().filter(e -> e.type()==SOCIAL_XP).toList();
        visitor.attempt = new Attempt(new EventData.Activity("DRINK",200,1,1,quarrel),tick,
            new SplittableRandom(11),DATA.timing());
        for (var fighter : List.of(duel.a,duel.b)) fighter.hero.character.grantXp(47);
        demo.tick(tick+1);
        assertEquals(3,visitor.character.xp());
        assertEquals(97,duel.a.hero.character.xp()+duel.b.hero.character.xp());
        assertSame(duel,duel.a.hero.duel);
        assertSame(duel,duel.b.hero.duel);
        assertEquals(0,duel.a.lost+duel.b.lost);
        assertTrue(demo.frame().messages().getLast().contains("swore"));
    }

    @Test void lostOpponentReleasesPairAndRetries() {
        var demo = seated(3,1000,2000,PVP);
        demo.tick(2);
        var first = demo.heroes.getFirst();
        var old = first.duel;
        demo.remove(old.b.hero);
        demo.tick(3);
        assertTrue(old.closed);
        assertNotNull(first.duel);
        assertNotSame(old,first.duel);
        assertTrue(demo.frame().messages().isEmpty());
        assertTrue(demo.owners.isEmpty());
    }
}
