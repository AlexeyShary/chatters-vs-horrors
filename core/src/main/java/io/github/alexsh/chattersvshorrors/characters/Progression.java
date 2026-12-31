package io.github.alexsh.chattersvshorrors.characters;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

public final class Progression {
    public record Stats(long maxHp, long attack, long minAttack, long maxAttack,
                        long defense, long dodge, BigDecimal rangePixels) {}

    public record Effect(String id, Map<String,BigDecimal> parameters) {
        public Effect { parameters = Map.copyOf(parameters); }
    }

    public record Snapshot(Map<String,String> base, Catalog.Job job, Catalog.Personality personality,
                           List<Long> thresholds, List<Effect> effects) {
        public Snapshot {
            base = Map.copyOf(base);
            thresholds = List.copyOf(thresholds);
            effects = List.copyOf(effects);
        }

        public long level(long xp) {
            if (xp<0) throw new IllegalArgumentException("Negative XP");
            int last = thresholds.size()-1;
            long end = thresholds.get(last);
            if (xp >= end) {
                long step = end-thresholds.get(last-1);
                return Math.addExact(last+1L,(xp-end)/step);
            }
            int index = java.util.Collections.binarySearch(thresholds,xp);
            return index>=0 ? index+1L : -index-1L;
        }

        private long stat(String key,String prefix,long level,long floor) {
            var factor = job.decimal(prefix+"_multiplier")
                .add(job.decimal(prefix+"_per_level").multiply(BigDecimal.valueOf(level-1)));
            var value = new BigDecimal(base.get(key)).multiply(factor);
            for (var effect : effects)
                value = value.multiply(effect.parameters().getOrDefault(prefix+"_multiplier",BigDecimal.ONE));
            return Math.max(floor,round(value));
        }

        private long percent(long attack,String field) {
            return Math.max(1,round(BigDecimal.valueOf(attack).multiply(job.decimal(field)).movePointLeft(2)));
        }

        private static long round(BigDecimal value) {
            return value.setScale(0,RoundingMode.HALF_UP).longValueExact();
        }

        public Stats stats(long level) {
            long attack = stat("ATTACK","attack",level,1);
            return new Stats(stat("MAX_HP","hp",level,1),attack,percent(attack,"min_attack_percent"),
                percent(attack,"max_attack_percent"),stat("DEFENSE","defense",level,0),
                stat("DODGE_CHANCE","dodge",level,0),job.decimal("attack_range").movePointRight(1));
        }
    }

    private Snapshot snapshot;
    private long xp;
    private long hp;
    private Stats stats;

    public Progression(Snapshot snapshot) {
        this.snapshot = snapshot;
        stats = snapshot.stats(1);
        hp = stats.maxHp();
    }

    public Snapshot snapshot() { return snapshot; }
    public long xp() { return xp; }
    public long level() { return snapshot.level(xp); }
    public long hp() { return hp; }
    public Stats stats() { return stats; }

    public void setHp(long value) {
        if (value<0 || value>stats.maxHp()) throw new IllegalArgumentException("HP outside valid range");
        hp = value;
    }

    void apply(Effect effect) {
        if (hp==0 || snapshot.effects().stream().anyMatch(old -> old.id().equals(effect.id())))
            throw new IllegalStateException("Cannot apply "+effect.id());
        var effects = new java.util.ArrayList<>(snapshot.effects());
        effects.add(effect);
        var next = new Snapshot(snapshot.base(),snapshot.job(),snapshot.personality(),snapshot.thresholds(),effects);
        stats = next.stats(level());
        snapshot = next;
        hp = Math.min(hp,stats.maxHp());
    }

    public void grantXp(long amount) {
        if (amount<0) throw new IllegalArgumentException("Negative XP award");
        long next = Math.addExact(xp,amount);
        long level = snapshot.level(next);
        if (level != level()) {
            Stats updated = snapshot.stats(level);
            hp += updated.maxHp()-stats.maxHp();
            stats = updated;
        }
        xp = next;
    }
}
