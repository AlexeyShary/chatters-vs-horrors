package io.github.alexsh.chattersvshorrors.events;

import io.github.alexsh.chattersvshorrors.characters.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.*;

public record BossData(List<Boss> bosses,double reaction,long smallPartyDamage,int hpSpread) {
    public static final int MIN_PARTY = 5;

    public BossData(List<Boss> bosses,double reaction) {
        this(bosses,reaction,1,0);
    }

    public long rollHealth(Boss boss,int players,SplittableRandom random) {
        long hp = boss.health(players);
        if (hpSpread==0) return hp;
        return scaled(hp,random.nextInt(100-hpSpread,101+hpSpread));
    }

    private static long scaled(long hp,int percent) {
        return Math.max(1,BigDecimal.valueOf(hp).multiply(BigDecimal.valueOf(percent))
            .movePointLeft(2).setScale(0,java.math.RoundingMode.HALF_UP).longValueExact());
    }

    public long damageMultiplier(int startingPlayers) {
        return startingPlayers<MIN_PARTY ? smallPartyDamage : 1;
    }
    public enum Target { BOSS_CENTER, RANDOM_PLAYER, RANDOM_PLAYERS }

    public record Attack(String id,Target target,int count,double radius,int warning,long damage,
                         int pause,BigDecimal weight,EventData.Effect effect) {}

    public record Boss(String id,String name,String english,long base,long perPlayer,long defense,
                       long dodge,BigDecimal weight,long xp,String sprites,List<Attack> attacks,List<Integer> hpPercent) {
        public Boss(String id,String name,String english,long base,long perPlayer,long defense,
                    long dodge,BigDecimal weight,long xp,String sprites,List<Attack> attacks) {
            this(id,name,english,base,perPlayer,defense,dodge,weight,xp,sprites,attacks,List.of());
        }
        public String title(boolean en) { return en && !english.isBlank() ? english : name; }
        public long health(int count) {
            int players = Math.max(MIN_PARTY,count);
            long raw = Math.addExact(base,Math.multiplyExact(perPlayer,players));
            if (hpPercent.isEmpty()) return raw;
            int index = players/5-1, remainder = players%5;
            int factor = hpPercent.get(index)*5;
            if (remainder>0) factor += remainder*(hpPercent.get(index+1)-hpPercent.get(index));
            return BigDecimal.valueOf(raw).multiply(BigDecimal.valueOf(factor))
                .divide(BigDecimal.valueOf(500),0,java.math.RoundingMode.HALF_UP).longValueExact();
        }
        public Attack pick(double roll) { return Catalog.pick(attacks,Attack::weight,roll).orElseThrow(); }
    }

    public Boss pick(double roll) { return Catalog.pick(bosses,Boss::weight,roll).orElseThrow(); }

    private static String unique(Csv.Row row,Set<String> seen) {
        var id = row.required("id");
        if (!id.matches("[A-Z][A-Z0-9_]*") || !seen.add(id)) throw row.error("id","invalid or duplicate "+id);
        return id;
    }

    public static BossData load(Path assets,EventData data,boolean graphics) {
        var dir = assets.resolve("data");
        var rows = Csv.read(dir.resolve("bosses.csv"),"id","name","name_en","hp_base","hp_per_player",
            "defense","dodge_chance","spawn_weight","xp","sprite_set");
        var pools = new LinkedHashMap<String,List<Attack>>();
        var ids = new HashSet<String>();
        for (var row : rows) pools.put(unique(row,ids),new ArrayList<>());
        ids.clear();
        var file = dir.resolve("boss_attacks.csv");
        for (var row : Csv.read(file,"id","boss_id","area_shape","target_mode","target_count",
                "area_size","warning_seconds","damage","interval_seconds","weight","vfx_id")) {
            String id = unique(row,ids);
            var pool = pools.get(row.required("boss_id"));
            if (pool==null) throw row.error("boss_id","unknown boss for "+id);
            if (!row.required("area_shape").equals("CIRCLE")) throw row.error("area_shape","expected CIRCLE");
            Target mode;
            try { mode = Target.valueOf(row.required("target_mode")); }
            catch (IllegalArgumentException ex) { throw row.error("target_mode","invalid mode for "+id); }
            long count = row.integer("target_count",true);
            if ((mode!=Target.RANDOM_PLAYERS && count!=1) || count>Integer.MAX_VALUE)
                throw row.error("target_count","invalid count for "+mode);
            String effect = row.fields().get("vfx_id");
            if (!effect.isEmpty() && !data.effects().containsKey(effect))
                throw row.error("vfx_id","unknown effect "+effect);
            pool.add(new Attack(id,mode,(int)count,Combat.distance(row,"area_size",1),
                Combat.ticks(row,"warning_seconds"),row.integer("damage",true),Combat.ticks(row,"interval_seconds"),
                row.number("weight",false),data.effects().get(effect)));
        }
        var settings = Csv.read(dir.resolve("simulation.csv"),"id","value");
        var curve = new ArrayList<Integer>();
        for (var row : settings) if (row.required("id").equals("BOSS_HP_PERCENT")) {
            for (String value : row.required("value").split("/",-1)) {
                if (!value.matches("[1-9][0-9]?|100") || (!curve.isEmpty() && Integer.parseInt(value)<curve.getLast()))
                    throw row.error("value","expected ascending BOSS_HP_PERCENT values in 1..100");
                curve.add(Integer.parseInt(value));
            }
            if (curve.size()!=6) throw row.error("value","expected six BOSS_HP_PERCENT values for 5..30 heroes");
        }
        var bosses = new ArrayList<Boss>();
        for (var row : rows) {
            var id = row.required("id");
            var attacks = pools.get(id);
            if (attacks.stream().noneMatch(a -> a.weight.signum()>0))
                throw row.error("id",file+" no enabled attacks for "+id);
            long dodge = row.integer("dodge_chance",false);
            if (dodge>=100) throw row.error("dodge_chance","must be below 100");
            SpriteContract.boss(assets,row,graphics);
            var boss = new Boss(id,row.required("name"),row.fields().get("name_en"),row.integer("hp_base",false),
                row.integer("hp_per_player",false),row.integer("defense",false),dodge,row.number("spawn_weight",false),
                row.integer("xp",false),row.required("sprite_set"),List.copyOf(attacks),List.copyOf(curve));
            try {
                if (boss.health(1)==0) throw row.error("hp_base","expected positive total HP");
                boss.health(30);
            } catch (ArithmeticException ex) {
                throw row.error("hp_per_player","total HP exceeds range");
            }
            bosses.add(boss);
        }
        if (bosses.stream().noneMatch(b -> b.weight.signum()>0))
            throw rows.getFirst().error("spawn_weight","no enabled bosses");
        String key = "BOSS_DODGE_REACTION_PERCENT";
        BigDecimal reaction = null;
        for (var row : settings) if (row.required("id").equals(key)) {
            if (reaction!=null) throw row.error("id","duplicate "+key);
            reaction = row.number("value",false);
            if (reaction.compareTo(BigDecimal.valueOf(100))>0) throw row.error("value",key+" exceeds 100");
        }
        if (reaction==null) throw settings.getFirst().error("id","missing "+key);
        Long multiplier = null;
        for (var row : settings) if (row.required("id").equals("BOSS_SMALL_PARTY_DAMAGE")) {
            if (multiplier!=null) throw row.error("id","duplicate BOSS_SMALL_PARTY_DAMAGE");
            multiplier = row.integer("value",true);
            for (var boss : bosses) for (var attack : boss.attacks())
                if (attack.damage()>Long.MAX_VALUE/multiplier)
                    throw row.error("value","damage overflow for "+attack.id());
        }
        Integer spread = null;
        for (var row : settings) if (row.required("id").equals("BOSS_HP_SPREAD_PERCENT")) {
            if (spread!=null) throw row.error("id","duplicate BOSS_HP_SPREAD_PERCENT");
            long value = row.integer("value",false);
            if (value>99) throw row.error("value","BOSS_HP_SPREAD_PERCENT must be 0..99");
            spread = (int)value;
            try {
                for (var boss : bosses) scaled(boss.health(30),100+spread);
            } catch (ArithmeticException ex) {
                throw row.error("value","boss HP with spread exceeds range");
            }
        }
        return new BossData(List.copyOf(bosses),reaction.movePointLeft(2).doubleValue(),
            multiplier==null ? 1 : multiplier,spread==null ? 0 : spread);
    }
}
