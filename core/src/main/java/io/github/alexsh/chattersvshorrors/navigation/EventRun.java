package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Csv;
import io.github.alexsh.chattersvshorrors.events.*;
import java.nio.file.Path;
import java.util.*;
import static io.github.alexsh.chattersvshorrors.events.Attempt.State.*;
import static io.github.alexsh.chattersvshorrors.events.EventData.*;
import static io.github.alexsh.chattersvshorrors.navigation.Demo.*;

// Battles still use controlled outcomes. Fishing and camp use the shared rules.
final class EventRun {
    private record Battle(Hero hero, Hero opponent, Event event, long end) {}

    private final EventData data;
    private final SplittableRandom rng;
    private final List<Battle> battles = new ArrayList<>();
    private final String monster;
    private final long reward;
    final boolean english;
    final boolean camp;
    final boolean fishing;
    final List<Corpse> corpses = new ArrayList<>();
    final long alarm;
    final Journal journal;
    final List<Flash> flashes = new ArrayList<>();
    private final Set<Integer> dead = new HashSet<>();

    EventRun(Path assets,String[] args,EventData data,long seed) {
        this.data = data;
        camp = args[0].equals("--camp");
        fishing = args[0].equals("--fishing");
        rng = new SplittableRandom(seed).split();
        english = args.length>1 && args[1].equalsIgnoreCase("EN");
        alarm = args.length>2 ? Long.parseLong(args[2]) : Long.MAX_VALUE;
        if (alarm<=0 || args.length>3 || (args.length>1 && !english && !args[1].equalsIgnoreCase("RU")))
            throw new IllegalArgumentException("Usage: "+args[0]+" [RU|EN [alarmTick]]");
        journal = new Journal(english);
        if (fishing) {
            monster = "";
            reward = 0;
            return;
        }
        var row = Csv.read(assets.resolve("data/monsters.csv"),"name","name_en","xp").getFirst();
        monster = english && !row.fields().get("name_en").isBlank() ? row.required("name_en") : row.required("name");
        reward = row.integer("xp",false);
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
        battles.clear();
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

    private void resolve(Battle battle,long tick) {
        Hero hero = battle.hero, other = battle.opponent;
        hero.attempt.finishBattle(tick);
        if (other==null) {
            hero.character.grantXp(reward);
            journal.victory(false,hero.nick(),monster,reward,false);
        } else {
            other.attempt.finishBattle(tick);
            long xp = battle.event.xp();
            hero.character.setHp(Math.max(1,hero.character.hp()/2));
            hero.character.grantXp(xp);
            other.character.grantXp(xp);
            journal.victory(true,other.nick(),hero.nick(),xp,true);
        }
        flash(battle.event,hero,tick);
    }

    void advance(Demo demo,long tick) {
        corpses.removeIf(body -> tick-body.since()>=data.timing().corpse());
        // Keep recent notifications for missed frames. The renderer owns playback time.
        flashes.removeIf(f -> tick-f.tick()>=10);
        for (var it = battles.iterator(); it.hasNext();) {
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
            if (tick>=h.attempt.due()) play(demo,h,tick);
            if (h.attempt.state()==TO_CAMP || h.attempt.state()==DEAD) {
                demo.cancel(h);
                if (h.attempt.state()==DEAD) {
                    h.character.setHp(0);
                    corpses.add(new Corpse(h.id,h.feet,h.character.snapshot().job().spriteSet(),tick));
                    dead.add(h.id);
                } else if (camp || fishing) {
                    h.attempt = null;
                    h.returning = true;
                } else {
                    h.finished = true;
                }
            }
        }
        demo.heroes.removeIf(h -> dead.contains(h.id));
        dead.clear();
    }

    private void play(Demo demo,Hero hero,long tick) {
        var visitors = demo.heroes.stream().filter(h -> h!=hero && !dead.contains(h.id)
            && demo.nav.tavern.contains(h.feet)).toList();
        var rivals = visitors.stream().filter(h -> h.attempt!=null && h.attempt.state()==DRINKING).toList();
        long occupied = battles.stream().filter(b -> b.opponent!=null).count();
        var available = new Attempt.Availability(!visitors.isEmpty(),!rivals.isEmpty() && occupied<demo.nav.pairCount,true);
        Event event = hero.attempt.advance(tick,available);
        if (event==null) return;
        Hero other = switch (event.type()) {
            case SOCIAL_XP -> visitors.get(rng.nextInt(visitors.size()));
            case PVP -> rivals.get(rng.nextInt(rivals.size()));
            default -> null;
        };
        journal.event(event,hero.nick(),other==null ? monster : other.nick());
        if (event.type()==Type.PVP || event.type()==Type.PVE) {
            if (other!=null) other.attempt.joinDuel();
            battles.add(new Battle(hero,other,event,tick+20));
            return;
        }
        if (event.type()!=Type.INSTANT_DEATH) {
            hero.character.grantXp(event.xp());
            if (other!=null) other.character.grantXp(event.xp());
        }
        flash(event,hero,tick);
    }
}
