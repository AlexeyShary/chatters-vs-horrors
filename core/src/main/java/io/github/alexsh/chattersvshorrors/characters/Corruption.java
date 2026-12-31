package io.github.alexsh.chattersvshorrors.characters;

import java.nio.file.Path;
import java.util.*;
import java.util.random.RandomGenerator;

public record Corruption(List<Entry> entries) {
    public Corruption { entries = List.copyOf(entries); }

    public record Entry(Progression.Effect effect,String name,String english) {
        public String title(boolean en) { return en && !english.isBlank() ? english : name; }
    }

    public static Corruption load(Path assets) {
        var entries = new ArrayList<Entry>();
        var ids = new HashSet<String>();
        for (var row : Csv.read(assets.resolve("data/corruption.csv"),"id","name","name_en",
                "hp_multiplier","attack_multiplier","defense_multiplier","dodge_multiplier")) {
            String id = row.required("id");
            if (!id.matches("[A-Z][A-Z0-9_]*") || !ids.add(id))
                throw row.error("id","invalid or duplicate corruption ID");
            var effect = new Progression.Effect(id,Map.of(
                "hp_multiplier",row.number("hp_multiplier",true),
                "attack_multiplier",row.number("attack_multiplier",true),
                "defense_multiplier",row.number("defense_multiplier",false),
                "dodge_multiplier",row.number("dodge_multiplier",false)));
            entries.add(new Entry(effect,row.required("name"),row.fields().get("name_en")));
        }
        return new Corruption(entries);
    }

    public Optional<Entry> grant(Progression hero,RandomGenerator random) {
        var available = entries.stream().filter(entry -> hero.snapshot().effects().stream()
            .noneMatch(old -> old.id().equals(entry.effect().id()))).toList();
        if (available.isEmpty() || hero.hp()==0) return Optional.empty();
        var entry = available.get(random.nextInt(available.size()));
        hero.apply(entry.effect());
        return Optional.of(entry);
    }
}
