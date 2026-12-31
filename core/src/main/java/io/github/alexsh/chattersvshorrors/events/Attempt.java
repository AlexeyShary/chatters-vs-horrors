package io.github.alexsh.chattersvshorrors.events;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import java.util.SplittableRandom;
import static io.github.alexsh.chattersvshorrors.events.EventData.*;

public final class Attempt {
    public enum State { IDLE, MOVING, SEEKING, FISHING, DRINKING, CELEBRATING,
        PVE_COMBAT, PVP_COMBAT, RESTING, BOSS_COMBAT, DEAD, TO_CAMP, CANCELLED }

    public record Availability(boolean social, boolean duel, boolean monster) {
        public boolean allows(Event e) {
            return e.weight().signum()>0 && switch (e.type()) {
                case SOCIAL_XP -> social;
                case PVP -> duel;
                case PVE -> monster;
                default -> true;
            };
        }
    }

    private final Activity activity;
    private final Timing timing;
    private final SplittableRandom rng;
    private final long budgetEnd;
    private long due;
    private State state;

    public Attempt(Activity activity,long arrival,SplittableRandom rng,Timing timing) {
        this.activity = activity;
        this.timing = timing;
        this.rng = rng;
        budgetEnd = arrival+activity.duration();
        next(arrival);
    }

    public State state() { return state; }
    public long due() { return due; }

    private void next(long tick) {
        if (tick>=budgetEnd) {
            stop(State.TO_CAMP);
            return;
        }
        state = switch (activity.id()) {
            case "HUNT" -> State.SEEKING;
            case "FISH" -> State.FISHING;
            case "DRINK" -> State.DRINKING;
            default -> throw new IllegalArgumentException("Expected peaceful activity");
        };
        due = tick+rng.nextLong(activity.min(),(long)activity.max()+1);
    }

    public Event select(Availability world,double roll) {
        var pool = activity.events().stream().filter(world::allows).toList();
        return Catalog.pick(pool,Event::weight,roll).orElse(null);
    }

    public Event advance(long tick,Availability world) {
        if (tick<due) return null;
        if (state==State.CELEBRATING) {
            next(tick);
            return null;
        }
        Event event = select(world,rng.nextDouble());
        if (event==null) next(tick);
        else switch (event.type()) {
            case INSTANT_DEATH -> stop(State.DEAD);
            case PVP -> stop(State.PVP_COMBAT);
            case PVE -> stop(State.PVE_COMBAT);
            case SOCIAL_XP -> next(tick);
            case XP -> {
                if (state==State.FISHING) {
                    state = State.CELEBRATING;
                    due = tick+timing.celebration();
                } else next(tick);
            }
        }
        return event;
    }

    public void joinDuel() {
        if (state!=State.DRINKING) throw new IllegalStateException("Partner unavailable");
        stop(State.PVP_COMBAT);
    }

    public void finishBattle(long tick) {
        if (state!=State.PVE_COMBAT && state!=State.PVP_COMBAT) throw new IllegalStateException("No battle");
        next(tick);
    }

    public void won(long tick,boolean atTarget) {
        if (state!=State.PVE_COMBAT) throw new IllegalStateException("No hunt");
        if (atTarget || tick>=budgetEnd) next(tick);
        else stop(State.MOVING);
    }

    public void returning(long tick,boolean arrived) {
        if (state!=State.MOVING) throw new IllegalStateException("Not returning");
        if (arrived || tick>=budgetEnd) next(tick);
    }

    public boolean expired(long tick) { return tick>=budgetEnd; }

    public void leaveDuel(boolean returning) {
        stop(returning ? State.MOVING : State.TO_CAMP);
    }

    public void retryDrink(long tick) {
        state = State.DRINKING;
        due = tick;
    }

    public void killed() { stop(State.DEAD); }

    private void stop(State value) {
        state = value;
        due = Long.MAX_VALUE;
    }

    public void cancel() {
        if (state!=State.DEAD) stop(State.CANCELLED);
    }
}
