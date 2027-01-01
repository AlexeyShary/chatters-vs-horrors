package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.events.*;
import java.util.*;
import static io.github.alexsh.chattersvshorrors.events.Attempt.State.*;
import static io.github.alexsh.chattersvshorrors.events.EventData.*;
import static io.github.alexsh.chattersvshorrors.navigation.Demo.*;

final class EventRun {
    final EventData data;
    private final SplittableRandom rng;
    private final List<Duel> duels = new ArrayList<>();
    final Combat combat;
    final SplittableRandom strikes, ties, bossRandom, corruptionRandom, healthRandom;
    private final SplittableRandom spawns;
    private final Map<Integer,Hunt> hunts = new LinkedHashMap<>();
    final List<Hit> hits = new ArrayList<>();
    private int nextEnemy = -1;
    final boolean hunting;
    final boolean mixed;
    final boolean cycling;
    final boolean immediate;
    final boolean tavern;
    boolean english;
    final boolean camp;
    final boolean fishing;
    final List<Corpse> corpses = new ArrayList<>();
    final long alarm;
    final Journal journal;
    final List<Flash> flashes = new ArrayList<>();
    private final Set<Integer> dead = new HashSet<>();

    EventRun(String[] args,EventData data,Combat combat,long seed) {
        this.data = data;
        this.combat = combat;
        hunting = args[0].equals("--hunt");
        tavern = args[0].equals("--tavern");
        cycling = args[0].equals("--cycle");
        immediate = args[0].equals("--boss");
        if ((cycling || immediate) && args.length>2)
            throw new IllegalArgumentException("Usage: "+args[0]+" [RU|EN]");
        mixed = args[0].equals("--demo");
        camp = args[0].equals("--camp");
        fishing = args[0].equals("--fishing");
        var root = new SplittableRandom(seed);
        rng = root.split();
        spawns = root.split();
        strikes = root.split();
        ties = root.split();
        bossRandom = root.split();
        corruptionRandom = root.split();
        healthRandom = root.split();
        english = !mixed && args.length>1 && args[1].equalsIgnoreCase("EN");
        alarm = !mixed && args.length>2 ? Long.parseLong(args[2]) : Long.MAX_VALUE;
        if (!mixed && (alarm<=0 || args.length>3 || (args.length>1 && !english && !args[1].equalsIgnoreCase("RU"))))
            throw new IllegalArgumentException("Usage: "+args[0]+" [RU|EN [alarmTick]]");
        journal = new Journal(english);
    }

    CombatFrame combatFrame() {
        return new CombatFrame(hunts.values().stream().map(Hunt::snapshot).toList(),List.copyOf(hits));
    }

    void moveHunter(Hero h,long tick,double speed) {
        hunts.get(h.id).move(tick,speed);
    }

    void arrive(Hero h,long tick) {
        var activity = data.activities().get(h.goal.activity().name());
        if (h.goal.activity()==Navigation.Activity.REST) {
            h.rest = new Rest(tick,activity.duration(),h.character.hp(),h.character.stats().maxHp());
        } else {
            h.attempt = new Attempt(activity,tick,rng,data.timing());
            if (h.priority==h.goal.activity()) h.priority = null;
        }
    }

    void cancelAll(Demo demo) {
        duels.forEach(Duel::release);
        duels.clear();
        hunts.clear();
        for (Hero h : demo.heroes) {
            if (h.attempt!=null) h.attempt.cancel();
            h.celebrateUntil = 0;
            h.finished = true;
            h.walking = false;
            demo.cancel(h);
        }
    }

    private void flash(Event e,Hero h,long tick) {
        if (e.effect()!=null) flashes.add(new Flash(e.effect(),h.feet,tick));
    }

    private boolean reserveSeat(Demo demo,Duel.Fighter fighter) {
        Hero h = fighter.hero;
        if (demo.reserve(h,fighter.seat)) return true;
        var free = new ArrayList<>(demo.nav.targets.stream()
            .filter(t -> t.activity()==Navigation.Activity.DRINK && !demo.owners.containsKey(t.id())).toList());
        Collections.shuffle(free,rng);
        for (var seat : free) if (demo.reserve(h,seat)) return true;
        return false;
    }

    private void returnToSeat(Demo demo,Duel.Fighter fighter,long tick) {
        Hero h = fighter.hero;
        h.walking = false;
        h.path.clear();
        if (h.character.hp()==0) h.attempt.killed();
        else h.attempt.leaveDuel(!h.attempt.expired(tick) && reserveSeat(demo,fighter));
        finish(demo,h,tick);
    }

    private void duelStrike(Demo demo,Duel duel,Duel.Fighter from,Duel.Fighter to,long tick) {
        if (duel.closed) return;
        hits.add(duel.strike(from,to,tick,strikes));
        if (!to.defeated()) return;
        duel.release();
        duels.remove(duel);
        boolean alive = to.hero.character.hp()>0;
        if (!alive && demo.sample!=null) demo.sample.events.merge("DUEL_DEATH",1,Integer::sum);
        long xp = duel.event.xp();
        from.hero.character.grantXp(xp);
        if (alive) to.hero.character.grantXp(xp);
        journal.victory(true,from.hero.nick(),to.hero.nick(),xp,alive);
        flash(duel.event,duel.a.hero,tick);
        returnToSeat(demo,duel.a,tick);
        returnToSeat(demo,duel.b,tick);
    }

    private static boolean valid(Demo demo,Hero hero,Point goal) {
        return demo.heroes.contains(hero) && hero.character.hp()>0 &&
            (hero.path.isEmpty() ? hero.feet.equals(goal) : hero.path.getLast().equals(goal))
            && !demo.nav.grid.blocked.get(goal.cell());
    }

    private void checkArrivals(Demo demo,long tick) {
        var retries = new ArrayList<Duel.Fighter>();
        for (var it = duels.iterator(); it.hasNext();) {
            var duel = it.next();
            if (duel.started()) {
                duel.ready(tick);
                continue;
            }
            var hero = duel.a.hero;
            var other = duel.b.hero;
            boolean first = valid(demo,hero,duel.arena.a());
            if (first && valid(demo,other,duel.arena.b())) {
                if (duel.ready(tick)) journal.event(duel.event,hero.nick(),other.nick());
                continue;
            }
            it.remove();
            duel.release();
            if (demo.heroes.contains(other)) returnToSeat(demo,duel.b,tick);
            if (first && demo.nav.tavern.contains(hero.feet)) {
                hero.path.clear();
                hero.walking = false;
                retries.add(duel.a);
            } else if (demo.heroes.contains(hero)) returnToSeat(demo,duel.a,tick);
        }
        // Finish releasing all cancelled pairs before choosing a replacement.
        for (var fighter : retries) {
            var h = fighter.hero;
            if (!reserveSeat(demo,fighter)) {
                h.attempt.leaveDuel(false);
            } else {
                h.attempt.retryDrink(tick);
                play(demo,h,tick);
                if (h.duel==null && h.attempt.state()==DRINKING) h.attempt.leaveDuel(true);
            }
            finish(demo,h,tick);
        }
    }

    void expireVisuals(long tick) {
        corpses.removeIf(body -> tick-body.since()>=(body.id()<0 ? combat.corpseTicks() : data.timing().corpse()));
        hits.removeIf(hit -> tick-hit.tick()>=10);
        // Keep recent notifications for missed frames. The renderer owns playback time.
        flashes.removeIf(f -> tick-f.tick()>=10);
    }

    void advance(Demo demo,long tick) {
        checkArrivals(demo,tick);
        for (Hero h : demo.heroes) {
            if (h.finished || h.duel!=null || dead.contains(h.id)) continue;
            if (h.rest!=null) {
                h.character.setHp(h.rest.hpAt(tick));
                if (h.rest.complete(tick)) {
                    demo.cancel(h);
                    h.returning = false;
                }
                continue;
            }
            if (h.attempt==null) continue;
            if (h.attempt.state()==MOVING) {
                if (h.path.isEmpty()) h.facing = h.goal.direction();
                h.attempt.returning(tick,h.path.isEmpty());
            }
            if (tick>=h.attempt.due()) play(demo,h,tick);
            finish(demo,h,tick);
        }
        attack(demo,tick);
        demo.heroes.removeIf(h -> dead.contains(h.id));
        dead.clear();
    }

    private void finish(Demo demo,Hero h,long tick) {
        if (h.attempt.state()!=TO_CAMP && h.attempt.state()!=DEAD) return;
        demo.cancel(h);
        h.walking = false;
        if (h.attempt.state()==DEAD) {
            h.character.setHp(0);
            corpses.add(new Corpse(h.id,h.feet,h.character.snapshot().job().spriteSet(),tick));
            if (demo.sample!=null) demo.sample.death(h,tick);
            dead.add(h.id);
        } else if (camp || fishing || hunting || mixed || tavern || cycling || immediate) {
            h.attempt = null;
            h.returning = true;
        } else h.finished = true;
    }

    private void attack(Demo demo,long tick) {
        var due = new ArrayList<Runnable>();
        var huntingHits = new ArrayList<Hunt.Strike>();
        hunts.values().forEach(h -> h.ready(tick,huntingHits));
        for (var strike : huntingHits) due.add(() -> huntStrike(demo,strike,tick));
        for (var duel : duels) {
            if (!duel.started()) continue;
            if (duel.a.due==tick) due.add(() -> duelStrike(demo,duel,duel.a,duel.b,tick));
            if (duel.b.due==tick) due.add(() -> duelStrike(demo,duel,duel.b,duel.a,tick));
        }
        Collections.shuffle(due,ties);
        due.forEach(Runnable::run);
    }

    private void huntStrike(Demo demo,Hunt.Strike strike,long tick) {
        var fight = strike.hunt();
        if (fight.closed) return;
        hits.add(fight.strike(strike.player(),tick,strikes));
        var h = fight.hero;
        if (h.character.hp()>0 && fight.hp>0) return;
        fight.closed = true;
        hunts.remove(h.id);
        String name = fight.monster.title(english);
        if (fight.hp==0) {
            corpses.add(new Corpse(fight.id,fight.feet,fight.monster.sprites(),tick));
            h.character.grantXp(fight.monster.xp());
            journal.victory(false,h.nick(),name,fight.monster.xp(),false);
            flash(fight.event,h,tick);
            h.attempt.won(tick,h.feet.equals(h.goal.point()));
            if (h.attempt.state()==MOVING) {
                if (demo.nav.grid.clear(h.feet,h.goal.point())) h.path.add(h.goal.point());
                else h.path.addAll(demo.nav.grid.route(h.feet,h.goal.point()));
            } else h.facing = h.goal.direction();
        } else {
            if (demo.sample!=null) demo.sample.events.merge("MONSTER_DEATH",1,Integer::sum);
            journal.defeat(h.nick(),name);
            h.attempt.killed();
        }
        finish(demo,h,tick);
    }

    private Map<Hero,List<Duel.Entry>> options(Demo demo,Hero hero,List<Hero> visitors) {
        var choices = new LinkedHashMap<Hero,List<Duel.Entry>>();
        if (hero.attempt.state()!=DRINKING || !demo.nav.tavern.contains(hero.feet)) return choices;
        var grid = demo.nav.grid;
        for (var arena : demo.nav.arenas) {
            if (duels.stream().anyMatch(d -> d.arena.equals(arena)) || !grid.clear(arena.a(),arena.b())) continue;
            var first = grid.route(hero.feet,arena.a());
            if (first.isEmpty()) continue;
            for (var rival : visitors) {
                if (rival.state()!=DRINKING || rival.duel!=null) continue;
                var second = grid.route(rival.feet,arena.b());
                if (second.isEmpty()) continue;
                choices.computeIfAbsent(rival,k -> new ArrayList<>()).add(new Duel.Entry(rival,arena,first,second));
            }
        }
        return choices;
    }

    private void play(Demo demo,Hero hero,long tick) {
        var visitors = demo.heroes.stream().filter(h -> h!=hero && h.character.hp()>0 && !dead.contains(h.id)
            && demo.nav.tavern.contains(h.feet)).toList();
        var choices = options(demo,hero,visitors);
        var spawn = hero.attempt.state()==SEEKING ? Hunt.spawn(demo.nav.grid,hero.goal,combat.offset()) : null;
        var available = new Attempt.Availability(!visitors.isEmpty(),!choices.isEmpty(),spawn!=null);
        Event event = hero.attempt.advance(tick,available);
        if (event==null) return;
        if (demo.sample!=null) demo.sample.events.merge(event.type().name(),1,Integer::sum);
        if (event.type()==Type.PVE) {
            var monster = combat.pick(spawns.nextDouble());
            hunts.put(hero.id,new Hunt(nextEnemy--,hero,spawn,monster,event,tick,combat.playerInterval()));
            journal.event(event,hero.nick(),monster.title(english));
            return;
        }
        if (event.type()==Type.PVP) {
            var rivals = List.copyOf(choices.keySet());
            var entries = choices.get(rivals.get(rng.nextInt(rivals.size())));
            var entry = entries.get(rng.nextInt(entries.size()));
            duels.add(new Duel(demo,hero,entry,event,combat.playerInterval()));
            return;
        }
        Hero other = event.type()==Type.SOCIAL_XP ? visitors.get(rng.nextInt(visitors.size())) : null;
        journal.event(event,hero.nick(),other==null ? "" : other.nick());
        if (event.type()!=Type.INSTANT_DEATH) {
            hero.character.grantXp(event.xp());
            if (other!=null) other.character.grantXp(event.xp());
        }
        flash(event,hero,tick);
    }
}
