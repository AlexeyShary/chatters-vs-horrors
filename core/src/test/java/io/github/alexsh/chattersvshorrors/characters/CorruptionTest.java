package io.github.alexsh.chattersvshorrors.characters;

import io.github.alexsh.chattersvshorrors.events.Combat;
import io.github.alexsh.chattersvshorrors.events.Rest;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CorruptionTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    private static final Catalog DATA = Catalog.load(ROOT,false);
    private static final Corruption TABLE = Corruption.load(ROOT);

    private Progression fighter() {
        var job = DATA.jobs().stream().filter(j -> j.id().equals("FIGHTER")).findFirst().orElseThrow();
        return new Progression(new Progression.Snapshot(DATA.base(),job,DATA.personalities().getFirst(),
            DATA.thresholds(),List.of()));
    }

    @Test void cumulativeRoundingAndRest() {
        var hero = fighter();
        hero.setHp(90);
        hero.apply(TABLE.entries().getFirst().effect());
        assertEquals(75,hero.hp());
        hero.setHp(40);
        hero.apply(TABLE.entries().getLast().effect());
        assertEquals(40,hero.hp());
        hero.grantXp(DATA.thresholds().get(1));
        assertEquals(60,hero.stats().maxHp());
        assertEquals(47,hero.hp());
        assertEquals(60,new Rest(0,20,hero.hp(),hero.stats().maxHp()).hpAt(20));
    }

    @Test void allFactors() {
        var keys = List.of("hp_multiplier","attack_multiplier","defense_multiplier","dodge_multiplier");
        assertEquals(List.of("0.5 1.2 1 1","1 1.15 1 0.25","1 1.2 0.25 1","0.7 1.1 0.5 1"),
            TABLE.entries().stream().map(entry -> String.join(" ",keys.stream()
                .map(key -> entry.effect().parameters().get(key).toPlainString()).toList())).toList());
    }

    @Test void reloadKeepsPreviousEffects(@TempDir Path temp) throws Exception {
        var file = Files.createDirectory(temp.resolve("data")).resolve("corruption.csv");
        String header = Files.readAllLines(ROOT.resolve("data/corruption.csv")).getFirst()+"\n";
        var hero = fighter();
        var rng = new SplittableRandom(42);
        Files.writeString(file,header+"A,Эхо,,0.5,1,1,1,\n");
        assertEquals("Эхо",Corruption.load(temp).grant(hero,rng).orElseThrow().title(true));
        var before = hero.snapshot();
        Files.writeString(file,header+"A,Эхо,,2,1,1,1,\nB,Шум,Noise,1,1,0,0,\n");
        var updated = Corruption.load(temp);
        assertEquals("Noise",updated.grant(hero,rng).orElseThrow().title(true));
        assertEquals(1,before.effects().size());
        assertEquals(75,hero.stats().maxHp());
        assertEquals(0,hero.stats().defense());
        assertEquals(0,hero.stats().dodge());
        assertTrue(updated.grant(hero,rng).isEmpty());
    }

    @Test void invalidRows(@TempDir Path temp) throws Exception {
        var file = Files.createDirectory(temp.resolve("data")).resolve("corruption.csv");
        String header = Files.readAllLines(ROOT.resolve("data/corruption.csv")).getFirst()+"\n";
        String row = "A,Эхо,,1,1,1,1,\n";
        for (var pair : Map.of("","1 field record",row+row,"3 field id","a,Х,,1,1,1,1,","2 field id",
                "A,,,1,1,1,1,","2 field name","A,Х,,0,1,1,1,","2 field hp_multiplier",
                "A,Х,,1,0,1,1,","2 field attack_multiplier","A,Х,,1,1,-1,1,","2 field defense_multiplier",
                "A,Х,,1,1,1,-1,","2 field dodge_multiplier").entrySet()) {
            Files.writeString(file,header+pair.getKey());
            var error = assertThrows(IllegalArgumentException.class,() -> Corruption.load(temp));
            assertTrue(error.getMessage().contains("corruption.csv row "+pair.getValue()),error.getMessage());
        }
    }

    private int hits(Progression hero) {
        var rng = new SplittableRandom(1);
        int count = 0;
        while (hero.hp()>0) {
            long damage = Combat.hit(rng,30,30,hero.stats().defense(),0);
            hero.setHp(Math.max(0,hero.hp()-damage));
            count++;
        }
        return count;
    }

    @Test void fewerHitsToDeath() {
        var hero = fighter();
        hero.apply(TABLE.entries().getFirst().effect());
        assertTrue(hits(hero)<hits(fighter()));
    }
}
