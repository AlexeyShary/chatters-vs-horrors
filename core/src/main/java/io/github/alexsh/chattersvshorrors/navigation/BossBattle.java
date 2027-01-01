package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.events.BossData;
import io.github.alexsh.chattersvshorrors.events.Combat;
import java.util.*;
import java.util.function.IntPredicate;
import static io.github.alexsh.chattersvshorrors.navigation.Demo.*;

public final class BossBattle {
    public static final int ID = Integer.MIN_VALUE;
    public record Warning(BossData.Attack attack,List<Point> centers,long start,long impact) {
        public boolean contains(Point feet) {
            for (var center : centers) if (feet.distance(center)<=attack.radius()) return true;
            return false;
        }
    }
    public record View(String name,String sprites,Point feet,long hp,long maxHp,long since,Warning warning) {}

    private static final class Fighter {
        long due;
        boolean reacted,escaping,holding;
    }

    private final Map<Integer,Fighter> fighters = new LinkedHashMap<>();
    private final Demo demo;
    private final EventRun events;
    private final BossData.Boss boss;
    private final double reaction;
    private final long maximum, damageMultiplier;
    private final SplittableRandom rng;
    private long hp,since,next;
    private Warning warning;

    BossBattle(Demo demo,EventRun events,BossData data,long tick) {
        this.demo = demo;
        this.events = events;
        rng = events.bossRandom;
        boss = data.pick(rng.nextDouble());
        reaction = data.reaction();
        damageMultiplier = data.damageMultiplier(demo.heroes.size());
        maximum = hp = data.rollHealth(boss,demo.heroes.size(),events.healthRandom);
        since = next = tick;
        events.journal.bossStart(boss.title(events.english),hp);
        for (var h : demo.heroes) enter(h,tick);
    }

    View view() {
        return new View(boss.title(events.english),boss.sprites(),demo.nav.boss,hp,maximum,since,warning);
    }

    private boolean inRange(Hero h) {
        return h.feet.distance(demo.nav.boss)<=h.character.stats().rangePixels().doubleValue()+1e-8;
    }

    private void enter(Hero h,long tick) {
        if (h.fightingBoss || !demo.nav.arena.contains(h.feet)) return;
        h.fightingBoss = true;
        h.path.clear();
        h.walking = false;
        h.facing = Hunt.direction(h.feet,demo.nav.boss);
        var fighter = new Fighter();
        if (inRange(h)) fighter.due = tick+events.combat.playerInterval();
        fighters.put(h.id,fighter);
    }

    // Feet may lie between two grid centres. Compare paths including the first partial step.
    static List<Point> route(Navigation nav,Point feet,IntPredicate goal) {
        List<Point> best = List.of();
        double distance = Double.POSITIVE_INFINITY;
        int cell = feet.cell();
        for (int start : new int[]{cell,cell-80,cell-1,cell+1,cell+80}) {
            if (start<0 || !nav.arenaCells.get(start)) continue;
            Point center = Point.center(start);
            double initial = center.distance(feet);
            if (initial>10.000001 || !nav.arena.covers(feet,center)) continue;
            var path = nav.grid.search(start,-1,goal,nav.arena);
            if (path.isEmpty()) continue;
            double length = initial+10*(path.size()-1);
            if (length<distance) {
                best = path;
                distance = length;
            }
            if (initial==0) break;
        }
        return best;
    }

    List<Point> move(Hero h,long tick,double step) {
        var f = fighters.get(h.id);
        if (f==null) {
            var trace = h.move(step);
            h.walking = !h.path.isEmpty();
            enter(h,tick);
            return trace;
        }
        if (!f.escaping && !f.holding && !inRange(h) && h.path.isEmpty()) {
            double range = h.character.stats().rangePixels().doubleValue();
            h.path.addAll(route(demo.nav,h.feet,c -> Point.center(c).distance(demo.nav.boss)<=range));
        }
        var trace = h.move(step);
        if (f.escaping && !warning.contains(h.feet)) {
            f.escaping = false;
            f.holding = true;
            h.path.clear();
        }
        if (inRange(h)) {
            if (!f.escaping) h.path.clear();
            if (f.due==0) f.due = tick+events.combat.playerInterval();
        } else f.due = 0;
        boolean walking = !h.path.isEmpty();
        if (walking!=h.walking) h.since = tick;
        h.walking = walking;
        if (!walking) h.facing = Hunt.direction(h.feet,demo.nav.boss);
        return trace;
    }

    private void warn(long tick) {
        var targets = new ArrayList<Point>();
        for (var h : demo.heroes) if (h.fightingBoss) targets.add(h.feet);
        if (targets.isEmpty()) return;
        var attack = boss.pick(rng.nextDouble());
        List<Point> centers;
        if (attack.target()==BossData.Target.BOSS_CENTER) centers = List.of(demo.nav.boss);
        else {
            Collections.shuffle(targets,rng);
            centers = List.copyOf(targets.subList(0,Math.min(attack.count(),targets.size())));
        }
        since = tick;
        warning = new Warning(attack,centers,tick,tick+attack.warning());
    }

    private void react(Hero h,Fighter f) {
        if (f.reacted || !warning.contains(h.feet)) return;
        f.reacted = true;
        if (rng.nextDouble()>=reaction) return;
        var path = route(demo.nav,h.feet,c -> !warning.contains(Point.center(c)));
        if (path.isEmpty()) return;
        f.escaping = true;
        h.path.clear();
        h.path.addAll(path);
    }

    private void strike(Hero h,Fighter f,long tick) {
        if (h.character.hp()==0 || hp==0) return;
        var stats = h.character.stats();
        long damage = Combat.hit(events.strikes,stats.minAttack(),stats.maxAttack(),boss.defense(),boss.dodge());
        hp = Math.max(0,hp-damage);
        h.since = tick;
        f.due = tick+events.combat.playerInterval();
        events.hits.add(new Hit(demo.nav.boss,damage,tick,h.id));
    }

    private void impact(long tick) {
        if (hp==0) return;
        var attack = warning.attack();
        if (attack.effect()!=null) for (var point : warning.centers())
            events.flashes.add(new Flash(attack.effect(),point,tick));
        for (var h : demo.heroes) {
            var f = fighters.get(h.id);
            if (f==null) continue;
            if (f.escaping) h.path.clear();
            f.reacted = f.escaping = f.holding = false;
            if (!warning.contains(h.feet)) continue;
            var stats = h.character.stats();
            long power = attack.damage()*damageMultiplier;
            long damage = Combat.hit(events.strikes,power,power,stats.defense(),stats.dodge());
            h.character.setHp(Math.max(0,h.character.hp()-damage));
            events.hits.add(new Hit(h.feet,damage,tick,ID));
            if (h.character.hp()==0) {
                events.corpses.add(new Corpse(h.id,h.feet,h.character.snapshot().job().spriteSet(),tick));
                events.journal.bossKill(boss.title(events.english),h.nick());
                if (demo.sample!=null) demo.sample.death(h,tick);
                fighters.remove(h.id);
            }
        }
        since = tick;
        next = tick+attack.pause();
        warning = null;
    }

    boolean advance(long tick) {
        if (warning==null && tick>=next) warn(tick);
        var due = new ArrayList<Runnable>();
        if (warning!=null && tick==warning.impact()) due.add(() -> impact(tick));
        for (var h : demo.heroes) {
            var f = fighters.get(h.id);
            if (f==null) continue;
            if (warning!=null && tick<warning.impact()) react(h,f);
            if (!f.escaping && f.due>0 && tick>=f.due) due.add(() -> strike(h,f,tick));
        }
        Collections.shuffle(due,events.ties);
        due.forEach(Runnable::run);
        demo.heroes.removeIf(h -> h.character.hp()==0);
        if (hp>0 && !demo.heroes.isEmpty()) return false;
        events.journal.bossEnd(boss.title(events.english),hp==0,boss.xp());
        if (hp==0) {
            events.corpses.add(new Corpse(ID,demo.nav.boss,boss.sprites(),tick));
            for (var h : demo.heroes) {
                h.character.grantXp(boss.xp());
                demo.corruption.grant(h.character,events.corruptionRandom)
                    .ifPresent(entry -> events.journal.corruption(h.nick(),entry.title(events.english)));
                h.fightingBoss = h.walking = false;
                h.path.clear();
                h.celebrateUntil = tick+events.data.timing().celebration();
            }
        }
        return true;
    }
}
