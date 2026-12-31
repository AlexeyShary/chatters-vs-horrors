package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.events.*;
import java.util.*;
import static io.github.alexsh.chattersvshorrors.events.Attempt.State.*;
import static io.github.alexsh.chattersvshorrors.events.EventData.*;
import static io.github.alexsh.chattersvshorrors.navigation.Demo.*;

// Only tavern duels retain the controlled outcome from stage 07.
final class EventRun {
    private record Duel(Hero hero, Hero opponent, Event event, long end) {}

    private final EventData data;
    private final SplittableRandom rng;
    private final List<Duel> duels = new ArrayList<>();
    private final Combat combat;
    private final SplittableRandom strikes, ties, spawns;
    private final Map<Integer,Hunt> hunts = new LinkedHashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    private int nextEnemy = -1;
    final boolean hunting;
    final boolean mixed;
    final boolean english;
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
        mixed = args[0].equals("--demo");
        camp = args[0].equals("--camp");
        fishing = args[0].equals("--fishing");
        var root = new SplittableRandom(seed);
        rng = root.split();
        spawns = root.split();
        strikes = root.split();
        ties = root.split();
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
        }
    }

    void cancelAll(Demo demo) {
        duels.clear();
        hunts.clear();
        for (Hero h : demo.heroes) {
            if (h.attempt!=null) h.attempt.cancel();
            h.finished = true;
            h.walking = false;
            demo.cancel(h);
        }
    }

    private void flash(Event e,Hero h,long tick) {
        if (e.effect()!=null) flashes.add(new Flash(e.effect(),h.feet,tick));
    }

    private void resolve(Duel battle,long tick) {
        Hero hero = battle.hero, other = battle.opponent;
        hero.attempt.finishBattle(tick);
        other.attempt.finishBattle(tick);
        long xp = battle.event.xp();
        hero.character.setHp(Math.max(1,hero.character.hp()/2));
        hero.character.grantXp(xp);
        other.character.grantXp(xp);
        journal.victory(true,other.nick(),hero.nick(),xp,true);
        flash(battle.event,hero,tick);
    }

    void advance(Demo demo,long tick) {
        corpses.removeIf(body -> tick-body.since()>=(body.id()<0 ? combat.corpseTicks() : data.timing().corpse()));
        hits.removeIf(hit -> tick-hit.tick()>=10);
        // Keep recent notifications for missed frames. The renderer owns playback time.
        flashes.removeIf(f -> tick-f.tick()>=10);
        for (var it = duels.iterator(); it.hasNext();) {
            var battle = it.next();
            if (tick>=battle.end) {
                resolve(battle,tick);
                it.remove();
            }
        }
        for (Hero h : demo.heroes) {
            if (h.finished) continue;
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
            dead.add(h.id);
        } else if (camp || fishing || hunting || mixed) {
            h.attempt = null;
            h.returning = true;
        } else h.finished = true;
    }

    private void attack(Demo demo,long tick) {
        var due = new ArrayList<Hunt.Strike>();
        hunts.values().forEach(h -> h.ready(tick,due));
        Collections.shuffle(due,ties);
        for (var strike : due) {
            var fight = strike.hunt();
            if (fight.closed) continue;
            hits.add(fight.strike(strike.player(),tick,strikes));
            var h = fight.hero;
            if (h.character.hp()>0 && fight.hp>0) continue;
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
                journal.defeat(h.nick(),name);
                h.attempt.killed();
            }
            finish(demo,h,tick);
        }
    }

    private void play(Demo demo,Hero hero,long tick) {
        var visitors = demo.heroes.stream().filter(h -> h!=hero && !dead.contains(h.id)
            && demo.nav.tavern.contains(h.feet)).toList();
        var rivals = visitors.stream().filter(h -> h.attempt!=null && h.attempt.state()==DRINKING).toList();
        var spawn = hero.attempt.state()==SEEKING ? Hunt.spawn(demo.nav.grid,hero.goal,combat.offset()) : null;
        var available = new Attempt.Availability(!visitors.isEmpty(),!rivals.isEmpty() && duels.size()<demo.nav.pairCount,spawn!=null);
        Event event = hero.attempt.advance(tick,available);
        if (event==null) return;
        if (event.type()==Type.PVE) {
            var monster = combat.pick(spawns.nextDouble());
            hunts.put(hero.id,new Hunt(nextEnemy--,hero,spawn,monster,event,tick,combat.playerInterval()));
            journal.event(event,hero.nick(),monster.title(english));
            return;
        }
        Hero other = switch (event.type()) {
            case SOCIAL_XP -> visitors.get(rng.nextInt(visitors.size()));
            case PVP -> rivals.get(rng.nextInt(rivals.size()));
            default -> null;
        };
        journal.event(event,hero.nick(),other==null ? "" : other.nick());
        if (event.type()==Type.PVP) {
            other.attempt.joinDuel();
            duels.add(new Duel(hero,other,event,tick+20));
            return;
        }
        if (event.type()!=Type.INSTANT_DEATH) {
            hero.character.grantXp(event.xp());
            if (other!=null) other.character.grantXp(event.xp());
        }
        flash(event,hero,tick);
    }
}
