package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.events.Combat;
import io.github.alexsh.chattersvshorrors.events.EventData.Event;
import java.util.*;

import static io.github.alexsh.chattersvshorrors.navigation.Demo.*;
import static io.github.alexsh.chattersvshorrors.navigation.Navigation.*;

final class Duel {
    record Entry(Hero rival,Arena arena,List<Point> first,List<Point> second) {}

    static final class Fighter {
        final Hero hero;
        final Target seat;
        long initialHp, maximum, lost, due;

        Fighter(Hero hero) {
            this.hero = hero;
            seat = hero.goal;
        }

        void start() {
            initialHp = hero.character.hp();
            maximum = hero.character.stats().maxHp();
        }

        boolean defeated() {
            return hero.character.hp()==0 || lost>=maximum-maximum/2;
        }

        void damage(long amount) {
            long actual = Math.min(amount,hero.character.hp());
            hero.character.setHp(hero.character.hp()-actual);
            lost += actual;
        }

        double range() { return hero.character.stats().rangePixels().doubleValue(); }
    }

    final Arena arena;
    final Event event;
    final Fighter a,b;
    private final int interval;
    boolean closed;

    Duel(Demo demo,Hero hero,Entry entry,Event event,int interval) {
        this.event = event;
        this.interval = interval;
        arena = entry.arena();
        a = new Fighter(hero);
        b = new Fighter(entry.rival());
        b.hero.attempt.joinDuel();
        send(demo,a.hero,entry.first());
        send(demo,b.hero,entry.second());
    }

    private void send(Demo demo,Hero h,List<Point> path) {
        demo.cancel(h);
        h.duel = this;
        h.path.addAll(path);
    }

    boolean started() { return a.maximum>0; }

    List<Point> move(Hero h,long tick,double speed) {
        List<Point> trace;
        boolean walking;
        if (!started()) {
            trace = h.move(speed);
            walking = !h.path.isEmpty();
        } else {
            var self = h==a.hero ? a : b;
            var target = h==a.hero ? b.hero : a.hero;
            Point from = h.feet;
            double remaining = from.distance(target.feet)-self.range();
            if (remaining>1e-8) h.feet = from.towards(target.feet,Math.min(speed,remaining));
            trace = List.of(from,h.feet);
            walking = !from.equals(h.feet);
        }
        if (walking!=h.walking) h.since = tick;
        h.walking = walking;
        return trace;
    }

    boolean ready(long tick) {
        if (!a.hero.path.isEmpty() || !b.hero.path.isEmpty()) return false;
        if (!started()) {
            a.start();
            b.start();
            a.hero.facing = Hunt.direction(a.hero.feet,b.hero.feet);
            b.hero.facing = Hunt.direction(b.hero.feet,a.hero.feet);
        }
        double gap = a.hero.feet.distance(b.hero.feet);
        if (a.due==0 && gap<=a.range()+1e-8) a.due = tick+interval;
        if (b.due==0 && gap<=b.range()+1e-8) b.due = tick+interval;
        return true;
    }

    Hit strike(Fighter from,Fighter to,long tick,SplittableRandom rng) {
        var attack = from.hero.character.stats();
        var defense = to.hero.character.stats();
        long damage = Combat.hit(rng,attack.minAttack(),attack.maxAttack(),defense.defense(),defense.dodge());
        to.damage(damage);
        from.hero.since = tick;
        from.due = tick+interval;
        return new Hit(to.hero.feet,damage,tick,from.hero.id);
    }

    void release() {
        closed = true;
        a.hero.duel = b.hero.duel = null;
    }
}
