package io.github.alexsh.chattersvshorrors.events;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class BossDataTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    private static final EventData EVENTS = EventData.load(ROOT,false);

    @Test void manifestWeightsAndTimings() {
        var data = BossData.load(ROOT,EVENTS,true);
        var boss = data.pick(0);
        assertEquals(0.7,data.reaction());
        assertEquals("Безликий",boss.title(false));
        assertEquals("The Hollow One",boss.title(true));
        assertEquals(boss.health(15),data.rollHealth(boss,15,new SplittableRandom(0)));
        assertEquals(350,boss.health(1));
        assertEquals(350,boss.health(4));
        assertEquals(1600,boss.health(30));
        assertEquals(List.of(35d,25d,20d),boss.attacks().stream().map(BossData.Attack::radius).toList());
        assertEquals(List.of(15,12,15),boss.attacks().stream().map(BossData.Attack::warning).toList());
        assertEquals("ABYSS_PULSE",boss.pick(0).id());
        assertEquals("DARK_STRIKE",boss.pick(.3).id());
        assertEquals("TENTACLE_RAIN",boss.pick(.6).id());
        assertEquals("CTHULHU_TENTACLES",boss.pick(.9).effect().id());
    }

    @Test void invalidScaling(@TempDir Path temp) throws Exception {
        var dir = Files.createDirectory(temp.resolve("data"));
        for (String file : List.of("bosses.csv","boss_attacks.csv"))
            Files.copy(ROOT.resolve("data/"+file),dir.resolve(file));
        String source = Files.readString(ROOT.resolve("data/simulation.csv"));
        for (var value : List.of("BOSS_HP_SPREAD_PERCENT,100","BOSS_HP_SPREAD_PERCENT,-1",
                "BOSS_HP_SPREAD_PERCENT,25,test\nBOSS_HP_SPREAD_PERCENT,25","BOSS_HP_PERCENT,75/80","BOSS_HP_PERCENT,75/60/85/90/95/100",
                "BOSS_HP_PERCENT,0/80/85/90/95/100","BOSS_SMALL_PARTY_DAMAGE,0")) {
            Files.writeString(dir.resolve("simulation.csv"),source+"\n"+value+",test\n");
            assertThrows(IllegalArgumentException.class,() -> BossData.load(temp,EVENTS,false));
        }
    }

    @Test void invalidReferencesAndWeights(@TempDir Path temp) throws Exception {
        var dir = Files.createDirectory(temp.resolve("data"));
        for (String file : List.of("bosses.csv","boss_attacks.csv","simulation.csv"))
            Files.copy(ROOT.resolve("data/"+file),dir.resolve(file));
        for (var change : List.of(
            List.of("bosses.csv",",1,75,",",0,75,"),
            List.of("bosses.csv",",10,0,",",10,100,"),
            List.of("boss_attacks.csv",",HORROR,",",MISSING,"),
            List.of("boss_attacks.csv","CTHULHU_TENTACLES","MISSING"),
            List.of("boss_attacks.csv","CIRCLE","CONE"),
            List.of("boss_attacks.csv","BOSS_CENTER,1","BOSS_CENTER,2"),
            List.of("boss_attacks.csv","1.5","1.51"),
            List.of("simulation.csv","PERCENT,70","PERCENT,101"))) {
            var file = dir.resolve(change.getFirst());
            var original = Files.readString(file);
            Files.writeString(file,original.replace(change.get(1),change.get(2)));
            var ex = assertThrows(IllegalArgumentException.class,() -> BossData.load(temp,EVENTS,false),change.toString());
            assertTrue(ex.getMessage().contains(change.getFirst()) && ex.getMessage().contains("row"),ex.getMessage());
            Files.writeString(file,original);
        }
        var file = dir.resolve("boss_attacks.csv");
        Files.writeString(file,Files.readString(file).replace(",1,3,",",1,0,").replace(",1,4,",",1,0,"));
        assertTrue(assertThrows(IllegalArgumentException.class,() -> BossData.load(temp,EVENTS,false))
            .getMessage().contains("no enabled attacks"));
    }
}
