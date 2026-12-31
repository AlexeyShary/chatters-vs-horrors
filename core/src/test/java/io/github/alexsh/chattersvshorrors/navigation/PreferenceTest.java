package io.github.alexsh.chattersvshorrors.navigation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PreferenceTest {
    @Test void onlyFishingThenRest(@TempDir Path root) throws Exception {
        Path source = Path.of(System.getProperty("assetsDir"));
        Files.createDirectories(root.resolve("maps"));
        Files.createDirectories(root.resolve("data"));
        for (String file : List.of("maps/world.tmx","data/base_stats.csv","data/experience.csv","data/simulation.csv"))
            Files.copy(source.resolve(file),root.resolve(file));
        var jobs = Files.readAllLines(source.resolve("data/classes.csv"));
        Files.write(root.resolve("data/classes.csv"),List.of(jobs.getFirst(),
            jobs.get(1).replaceFirst("1$","0"),jobs.get(3)));
        var traits = Files.readAllLines(source.resolve("data/personalities.csv"));
        Files.write(root.resolve("data/personalities.csv"),List.of(traits.getFirst(),
            "FISHER,Рыболов,Fisher,0,1,0,0.5","DISABLED,Другой,Other,1,1,1,0"));
        var demo = new Demo(root,new String[]{"--navigation","1","42"});
        var hero = demo.heroes.getFirst();
        assertEquals("MAGE",hero.character.snapshot().job().id());
        assertEquals("FISHER",hero.character.snapshot().personality().id());
        var fishing = demo.nav.targets.stream().filter(t -> t.activity()==Navigation.Activity.FISH).toList();
        fishing.forEach(t -> demo.owners.put(t.id(),99));
        demo.tick(1);
        assertNull(hero.goal);
        demo.owners.remove(fishing.getFirst().id());
        demo.tick(2);
        assertEquals(fishing.getFirst(),hero.goal);
        for (int tick=3;tick<=600;tick++) {
            demo.tick(tick);
            if (hero.returning) break;
        }
        assertTrue(hero.returning);
        assertEquals(Navigation.Activity.REST,hero.goal.activity());
        assertEquals(0,hero.character.xp());
    }
}
