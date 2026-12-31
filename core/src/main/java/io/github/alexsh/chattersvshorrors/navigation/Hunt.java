package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.events.Combat;
import io.github.alexsh.chattersvshorrors.events.EventData.Event;
import java.util.*;

import static io.github.alexsh.chattersvshorrors.navigation.Navigation.*;

/** A single encounter. The retained route is consumed from opposite ends. */
final class Hunt {
    record Spawn(Point feet,List<Point> route) {}
    record Strike(Hunt hunt,boolean player) {}

    static Spawn spawn(Grid grid,Target target,double offset) {
        var p = target.point();
        var q = switch (target.direction()) {
            case DOWN -> new Point(p.x(),p.y()-offset);
            case TOP -> new Point(p.x(),p.y()+offset);
            case LEFT -> new Point(p.x()-offset,p.y());
            case RIGHT -> new Point(p.x()+offset,p.y());
        };
        if (q.x()<0 || q.x()>=800 || q.y()<=0 || q.y()>450 || grid.blocked.get(q.cell())) return null;
        if (grid.clear(p,q)) return new Spawn(q,List.of());
        var path = grid.route(p,q);
        return path.isEmpty() ? null : new Spawn(q,List.copyOf(path));
    }

    final Demo.Hero hero;
    final Combat.Monster monster;
    final Event event;
    final int id;
    private final Deque<Point> path;
    private final double range;
    private final int interval;
    private long heroDue, monsterDue;
    private Direction facing;
    private boolean walking;
    private long since;
    Point feet;
    long hp;
    boolean closed;

    Hunt(int id,Demo.Hero hero,Spawn spawn,Combat.Monster monster,Event event,long tick,int interval) {
        this.id = id;
        this.hero = hero;
        this.monster = monster;
        this.event = event;
        this.interval = interval;
        feet = spawn.feet();
        hp = monster.hp();
        since = tick;
        path = new ArrayDeque<>(spawn.route());
        range = hero.character.stats().rangePixels().doubleValue();
        face();
        schedule(tick);
    }

    private static Direction direction(Point a,Point b) {
        double dx = b.x()-a.x(), dy = b.y()-a.y();
        if (Math.abs(dx)>Math.abs(dy)) return dx>0 ? Direction.RIGHT : Direction.LEFT;
        return dy>0 ? Direction.TOP : Direction.DOWN;
    }

    private void face() {
        hero.facing = direction(hero.feet,feet);
        facing = direction(feet,hero.feet);
    }

    private void schedule(long tick) {
        double gap = hero.feet.distance(feet);
        if (gap>range+1e-8) heroDue = 0;
        else if (heroDue==0) heroDue = tick+interval;
        if (gap>monster.range()+1e-8) monsterDue = 0;
        else if (monsterDue==0) monsterDue = tick+monster.interval();
    }

    private Point approach(Point from,Point to,double reach,double step,boolean player) {
        while (!path.isEmpty() && from.distance(player ? path.getFirst() : path.getLast())<1e-8) {
            if (player) path.removeFirst();
            else path.removeLast();
        }
        double remaining = from.distance(to)-reach;
        if (remaining<=1e-8) return from;
        Point goal = path.isEmpty() ? to : player ? path.getFirst() : path.getLast();
        return from.towards(goal,Math.min(step,remaining));
    }

    void move(long tick,double step) {
        Point oldHero = hero.feet, oldMonster = feet;
        hero.feet = approach(hero.feet,feet,range,step,true);
        feet = approach(feet,hero.feet,monster.range(),step,false);
        face();
        boolean moved = !oldHero.equals(hero.feet);
        if (moved) hero.facing = direction(oldHero,hero.feet);
        if (hero.walking!=moved) hero.since = tick;
        hero.walking = moved;
        moved = !oldMonster.equals(feet);
        if (moved) facing = direction(oldMonster,feet);
        if (walking!=moved) since = tick;
        walking = moved;
        schedule(tick);
    }

    void ready(long tick,List<Strike> attacks) {
        if (tick==heroDue) attacks.add(new Strike(this,true));
        if (tick==monsterDue) attacks.add(new Strike(this,false));
    }

    Demo.Hit strike(boolean player,long tick,SplittableRandom rng) {
        var stats = hero.character.stats();
        long damage;
        if (player) {
            heroDue = tick+interval;
            hero.since = tick;
            damage = Combat.hit(rng,stats.minAttack(),stats.maxAttack(),monster.defense(),monster.dodge());
            hp = Math.max(0,hp-damage);
        } else {
            monsterDue = tick+monster.interval();
            since = tick;
            damage = Combat.hit(rng,monster.min(),monster.max(),stats.defense(),stats.dodge());
            hero.character.setHp(Math.max(0,hero.character.hp()-damage));
        }
        return new Demo.Hit(player ? feet : hero.feet,damage,tick,player ? hero.id : id);
    }

    Demo.Enemy snapshot() {
        return new Demo.Enemy(id,feet,facing.ordinal(),walking,since,monster.sprites(),hp);
    }
}
