package io.github.alexsh.chattersvshorrors.events;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static io.github.alexsh.chattersvshorrors.events.EventData.*;
import static io.github.alexsh.chattersvshorrors.events.Attempt.State.*;
import static org.junit.jupiter.api.Assertions.*;

class EventTest {
    static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    static final EventData DATA = EventData.load(ROOT,false);
    static final Attempt.Availability ALL = new Attempt.Availability(true,true,true);
    static final Attempt.Availability NONE = new Attempt.Availability(false,false,false);
    static Event event(String id) {
        return DATA.activities().values().stream().flatMap(a -> a.events().stream())
            .filter(e -> e.id().equals(id)).findFirst().orElseThrow();
    }

    private Attempt attempt(String activity,int budget,String id) {
        return new Attempt(new Activity(activity,budget,7,7,List.of(event(id))),20,new SplittableRandom(42),DATA.timing());
    }

    @Test void boundaryAndCurrentAvailability() {
        var a = new Attempt(DATA.activities().get("DRINK"),20,new SplittableRandom(42),DATA.timing());
        var visitor = new Attempt.Availability(true,false,false);
        assertEquals("BEER",a.select(visitor,Math.nextDown(10d/13)).id());
        assertEquals("QUARREL",a.select(visitor,10d/13).id());
        assertEquals("BEER",a.select(NONE,0.999).id());
        assertEquals("BRAWL",a.select(ALL,0.999).id());
        assertNull(a.advance(a.due()-1,ALL));
        assertEquals("BEER",a.advance(a.due(),NONE).id());
    }

    @Test void budgetCannotInterruptReaction() {
        for (int budget : List.of(5,7,15)) {
            var a = attempt("FISH",budget,"SMALL_FISH");
            assertNull(a.advance(25,ALL));
            assertEquals(27,a.due());
            assertEquals(5,a.advance(27,ALL).xp());
            assertEquals(CELEBRATING,a.state());
            assertNull(a.advance(66,ALL));
            assertEquals(67,a.due());
            assertNull(a.advance(67,ALL));
            assertEquals(TO_CAMP,a.state());
        }
    }

    @Test void emptyPoolAndBattle() {
        var a = attempt("HUNT",10,"HUNT_MONSTER");
        assertNull(a.advance(27,NONE));
        assertEquals(34,a.due());
        assertNull(a.advance(34,NONE));
        assertEquals(TO_CAMP,a.state());
        var b = attempt("HUNT",10,"HUNT_MONSTER");
        assertEquals(Type.PVE,b.advance(27,ALL).type());
        assertNull(b.advance(120,ALL));
        assertEquals(PVE_COMBAT,b.state());
        b.finishBattle(121);
        assertEquals(TO_CAMP,b.state());
    }

    @Test void alarmBeforeAndAfter() {
        var a = attempt("FISH",5,"SMALL_FISH");
        a.cancel();
        assertNull(a.advance(27,ALL));
        var b = attempt("FISH",5,"SMALL_FISH");
        long award = b.advance(27,ALL).xp();
        b.cancel();
        assertEquals(5,award);
        assertNull(b.advance(67,ALL));
        assertEquals(CANCELLED,b.state());
    }

    @Test void localizedMessagesAndHistory() {
        for (boolean en : List.of(false,true)) {
            Journal journal = new Journal(en);
            for (String id : List.of("BEER","QUARREL","HUNT_MONSTER","BRAWL","WASP_DEATH")) {
                var e = event(id);
                journal.event(e,"A","B");
                assertEquals((en ? e.en() : e.ru()).replace("{hero}","A").replace("{other}","B")
                    .replace("{xp}",Long.toString(e.xp())),journal.lines().getLast());
            }
            journal.victory(false,"A","Ghoul",15,false);
            journal.victory(true,"B","A",5,true);
            assertEquals(8,journal.lines().size());
            assertTrue(journal.lines().get(5).endsWith("+15 xp"));
            assertEquals(en ? "B defeats A in a drunken brawl! +5 xp" :
                "B одерживает победу над A в пьяной драке! +5 xp",journal.lines().get(6));
            assertTrue(journal.lines().getLast().startsWith("A "));
            var history = new Journal(en);
            for (int i=1;i<=501;i++) history.event(event("BEER"),"H"+i,"");
            assertEquals(500,history.lines().size());
            assertTrue(history.lines().getFirst().startsWith("H2 "));
            assertTrue(history.lines().getLast().startsWith("H501 "));
            history.event(event("BEER"),"H501","");
            assertEquals(history.lines().get(498),history.lines().getLast());
        }
    }

    @Test void invalidRows(@TempDir Path temp) throws Exception {
        for (String file : List.of("activities.csv","simulation.csv","effects.csv","events/hunting.csv","events/drinking.csv","events/fishing.csv")) {
            Path to = temp.resolve("data/"+file);
            Files.createDirectories(to.getParent());
            Files.copy(ROOT.resolve("data/"+file),to);
        }
        String fish = "events/fishing.csv";
        for (String[] change : new String[][]{
            {fish,"SMALL_FISH","GPU_5090","id"},{fish,"XP,10","PVP,10","event_type"},
            {fish,"XP,10","XP,NaN","weight"},{fish,",10,5,",",10,,","xp"},
            {fish,"GOLDEN_SPARKLES","UNKNOWN","vfx_id"},{fish,"{xp}","{other}","log_template"},
            {fish,"caught","{bad}","log_template_en"},{"activities.csv",",120,",",0.15,","duration_seconds"},
            {"activities.csv",",5,15,",",16,15,","event_interval_max_seconds"},
            {"effects.csv",",8,6,",",0,6,","frames"},{"effects.csv",",8,6,",",8,0,","fps"},
            {"effects.csv",",0,-9,",",0,NaN,","offset_y"}}) {
            Path file = temp.resolve("data/"+change[0]);
            String original = Files.readString(file);
            Files.writeString(file,original.replace(change[1],change[2]));
            var ex = assertThrows(IllegalArgumentException.class,() -> EventData.load(temp,false));
            assertTrue(ex.getMessage().contains(file.getFileName()+" row ") &&
                ex.getMessage().contains("field "+change[3]+":"),ex.getMessage());
            Files.writeString(file,original);
        }
        Path file = temp.resolve("data/"+fish);
        Files.writeString(file,Files.readString(file).replaceAll("(,XP,|,INSTANT_DEATH,)[0-9]+,","$1"+"0,"));
        assertTrue(assertThrows(IllegalArgumentException.class,() -> EventData.load(temp,false))
            .getMessage().contains("field weight"));
    }

    @Test void sheetsAndTiming(@TempDir Path temp) throws Exception {
        var data = EventData.load(ROOT,true);
        assertEquals(3,data.effects().size());
        var e = data.effects().get("GOLDEN_SPARKLES");
        assertEquals(3,e.frame(0.65));
        assertEquals(-1,e.frame(4d/6));
        Files.createDirectories(temp.resolve("data"));
        Files.copy(ROOT.resolve("data/effects.csv"),temp.resolve("data/effects.csv"));
        Path image = temp.resolve(ROOT.relativize(data.effects().get("CTHULHU_TENTACLES").sheet()));
        Files.createDirectories(image.getParent());
        for (int i=0;i<3;i++) {
            if (i==1) Files.writeString(image,"broken");
            if (i==2) javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(7,3,2),"png",image.toFile());
            var ex = assertThrows(IllegalArgumentException.class,() -> EventData.load(temp,true));
            assertTrue(ex.getMessage().contains("effects.csv row 2 field sprite_sheet"),ex.getMessage());
        }
    }
}
