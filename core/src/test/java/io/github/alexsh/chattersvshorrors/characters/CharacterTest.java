package io.github.alexsh.chattersvshorrors.characters;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CharacterTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    private static final Catalog DATA = Catalog.load(ROOT,true);

    private Progression fighter() {
        return new Progression(new Progression.Snapshot(DATA.base(),DATA.jobs().getFirst(),
            DATA.personalities().getFirst(),DATA.thresholds(),List.of()));
    }

    @Test void allCombinationsAndRounding() {
        assertEquals(4, DATA.jobs().size());
        assertEquals(4, DATA.personalities().size());
        var expected = Map.of(
            "FIGHTER", List.of(150L,5L,5L,6L,15L,5L),
            "BERSERK", List.of(170L,8L,4L,12L,5L,5L),
            "MAGE", List.of(70L,10L,7L,13L,5L,10L),
            "THEIF", List.of(70L,5L,4L,7L,8L,15L));
        for (var job : DATA.jobs()) for (var trait : DATA.personalities()) {
            var p = new Progression(new Progression.Snapshot(DATA.base(),job,trait,DATA.thresholds(),List.of()));
            var s = p.stats();
            assertEquals(expected.get(job.id()),List.of(p.hp(),s.attack(),s.minAttack(),s.maxAttack(),
                s.defense(),s.dodge()));
            assertEquals(10*Double.parseDouble(job.fields().get("attack_range")),s.rangePixels().doubleValue(),1e-8);
            assertEquals(0,p.xp());
            assertEquals(1,p.level());
            assertEquals(s.maxHp(),p.hp());
        }
    }

    @Test void xpAndHpAcrossThresholds() {
        var p = fighter();
        p.setHp(90);
        var before = p.stats();
        assertThrows(IllegalArgumentException.class, () -> p.grantXp(-1));
        assertEquals(before,p.stats());
        long[] thresholds = {0,49,50,99,100,175,250,324,325,400};
        int[] levels = {1,1,2,2,3,4,5,5,6,7};
        for (int i=0;i<levels.length;i++) {
            p.grantXp(thresholds[i]-p.xp());
            assertEquals(levels[i],p.level());
            assertEquals(60,p.stats().maxHp()-p.hp());
            if (p.xp()==50) assertEquals(110,p.hp());
        }
        var once = fighter();
        once.setHp(90);
        once.grantXp(400);
        assertEquals(p.stats(),once.stats());
        assertEquals(p.hp(),once.hp());
        assertEquals(400,once.xp());
    }

    @Test void availableWeightsAndBoundaries() {
        var trait = DATA.personalities().getFirst();
        assertEquals("DRUNKARD",trait.id());
        var all = List.of("HUNT","FISH","DRINK");
        for (int i=0;i<100;i++) {
            String type = i<20 ? "HUNT" : i<40 ? "FISH" : "DRINK";
            assertEquals(type,Catalog.pick(all,trait::weight,i/100d).orElseThrow());
            assertEquals(i<50 ? "HUNT":"FISH",Catalog.pick(all.subList(0,2),trait::weight,i/100d).orElseThrow());
        }
        var weights = List.of("0","0.25","0.75");
        assertEquals("0.25",Catalog.pick(weights,BigDecimal::new,0).orElseThrow());
        assertEquals("0.75",Catalog.pick(weights,BigDecimal::new,0.25).orElseThrow());
        assertTrue(Catalog.pick(List.of("0"),BigDecimal::new,0.5).isEmpty());
    }

    @Test void sameSeedAndImmutableValues() {
        var a = new SplittableRandom(42);
        var b = new SplittableRandom(42);
        for (int i=0;i<30;i++) {
            var p = DATA.generate(a).snapshot();
            assertEquals(p,DATA.generate(b).snapshot());
            assertThrows(UnsupportedOperationException.class, () -> p.job().fields().clear());
            assertThrows(UnsupportedOperationException.class, () -> p.personality().fields().clear());
            assertThrows(UnsupportedOperationException.class, () -> p.thresholds().clear());
            assertTrue(p.effects().isEmpty());
        }
    }

    private static Path copy(Path root) throws IOException {
        var data = Files.createDirectories(root.resolve("data"));
        for (String file : List.of("base_stats","experience","classes","personalities"))
            Files.copy(ROOT.resolve("data/"+file+".csv"),data.resolve(file+".csv"));
        return data;
    }

    @Test void catalogReplacementAndSingleThreshold(@TempDir Path root) throws IOException {
        var data = copy(root);
        var old = fighter();
        var base = data.resolve("base_stats.csv");
        Files.writeString(base,Files.readString(base).replace("MAX_HP,100","MAX_HP,200"));
        Files.writeString(data.resolve("experience.csv"),"level,required_xp\n2,25\n");
        var jobs = Files.readAllLines(data.resolve("classes.csv"));
        Files.write(data.resolve("classes.csv"),List.of(jobs.getFirst(),
            jobs.get(1).replace("FIGHTER","NEW_JOB").replace(",1.5,0.2,",",2.0,0.2,")));
        var traits = Files.readAllLines(data.resolve("personalities.csv"));
        Files.write(data.resolve("personalities.csv"),List.of(traits.getFirst(),"NEW_TRAIT,Новый,,0,0.5,0,1"));
        var updated = Catalog.load(root,false);
        var fresh = updated.generate(new SplittableRandom(1));
        assertEquals(400,fresh.hp());
        assertEquals("NEW_JOB",fresh.snapshot().job().id());
        assertEquals("Новый",fresh.snapshot().personality().englishName());
        fresh.grantXp(50);
        old.grantXp(50);
        assertEquals(3,fresh.level());
        assertEquals(2,old.level());
        assertEquals(170,old.hp());
        assertEquals("FIGHTER",old.snapshot().job().id());
        assertEquals(BigDecimal.valueOf(3),old.snapshot().personality().weight("DRINK"));
        assertEquals(BigDecimal.ZERO,fresh.snapshot().personality().weight("DRINK"));
    }

    @Test void escapedFieldsAndLineNumbers(@TempDir Path root) throws IOException {
        var file = root.resolve("quoted.csv");
        Files.writeString(file,"\uFEFFid,name\r\nA,\"one, two\r\n\"\"three\"\"\"\r\nB,last\r\n");
        var rows = Csv.read(file,"id","name");
        assertEquals("one, two\n\"three\"",rows.getFirst().required("name"));
        assertEquals(4,rows.getLast().line());
        Files.writeString(file,"id,name\nA,\"unfinished");
        assertThrows(IllegalArgumentException.class, () -> Csv.read(file));
    }

    @Test void diagnostics(@TempDir Path root) throws IOException {
        var data = copy(root);
        String[][] cases = {
            {"classes","BERSERK,","FIGHTER,","id"},
            {"classes","90,110","90,50","max_attack_percent"},
            {"classes","FIGHTER,","fighter,","id"},
            {"base_stats","MAX_HP,100","MAX_HP,0","value"},
            {"experience","3,100","3,50","required_xp"},
            {"experience","3,100","4,100","level"},
            {"personalities",",1,1,3,1",",0,0,0,1","hunting_weight"},
            {"personalities",",1,1,3,1",",NaN,1,3,1","hunting_weight"},
            {"personalities",",1,1,3,1",",1,1,3,-1","generation_weight"}
        };
        for (var c : cases) {
            var file = data.resolve(c[0]+".csv");
            String original = Files.readString(file);
            Files.writeString(file,original.replace(c[1],c[2]));
            var ex = assertThrows(IllegalArgumentException.class, () -> Catalog.load(root,false));
            assertTrue(ex.getMessage().contains(c[0]+".csv row ") && ex.getMessage().contains("field "+c[3]),ex.getMessage());
            Files.writeString(file,original);
        }
        var missing = assertThrows(IllegalArgumentException.class, () -> Catalog.load(root,true));
        assertTrue(missing.getMessage().contains("classes.csv row 2 field sprite_set"),missing.getMessage());
    }

    @Test void zeroPoolsCannotGenerate(@TempDir Path root) throws IOException {
        var data = copy(root);
        for (String file : List.of("classes.csv","personalities.csv")) {
            Path path = data.resolve(file);
            var original = Files.readAllLines(path);
            Files.write(path,original.stream().map(line -> line.replaceFirst(",1$",",0")).toList());
            var ex = assertThrows(IllegalArgumentException.class, () -> Catalog.load(root,false));
            assertTrue(ex.getMessage().contains(file+" row 2 field generation_weight"),ex.getMessage());
            Files.write(path,original);
        }
    }

    @Test void roundOnlyAfterAllModifiers() {
        var effects = List.of(
            new Progression.Effect("FIRST",Map.of("attack_multiplier",new BigDecimal("0.5"))),
            new Progression.Effect("SECOND",Map.of("attack_multiplier",new BigDecimal("2"))));
        var snapshot = new Progression.Snapshot(DATA.base(),DATA.jobs().getFirst(),
            DATA.personalities().getFirst(),DATA.thresholds(),effects);
        assertEquals(5,snapshot.stats(1).attack());
        assertEquals(6,snapshot.stats(1).maxAttack());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.effects().clear());
    }
}
