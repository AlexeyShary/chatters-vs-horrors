package io.github.alexsh.chattersvshorrors;

import io.github.alexsh.chattersvshorrors.events.Attempt;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import org.junit.jupiter.api.Test;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class OverlayTest {
    @Test void timerFormatsBothLanguages() {
        assertEquals("До появления босса: 02:00",Overlay.countdown(120,false));
        assertEquals("Boss arrives in: 00:01",Overlay.countdown(1,true));
        assertEquals("До появления босса: 09:45",Overlay.countdown(585,false));
    }

    @Test void centeredLabels() throws Exception {
        var preview = new BufferedImage(600,180,BufferedImage.TYPE_INT_RGB);
        var g = preview.createGraphics();
        g.setColor(new java.awt.Color(42,53,43));
        g.fillRect(0,0,600,180);
        for (boolean corrupted : List.of(false,true)) {
            var sample = new Demo.Label("Alex","Боец Бухарь",1,corrupted,10,10,0,Attempt.State.IDLE);
            var image = Overlay.label(sample);
            for (int[] band : List.of(new int[]{0,13},new int[]{13,27},new int[]{27,40})) {
                int left = image.getWidth(), right = -1;
                for (int y=band[0];y<band[1];y++) for (int x=0;x<image.getWidth();x++) {
                    if (image.getRGB(x,y)>>>24==0) continue;
                    left = Math.min(left,x);
                    right = Math.max(right,x);
                }
                assertTrue(right>left && left>0 && right<image.getWidth()-1);
                assertEquals(image.getWidth()-1,left+right,3);
            }
            int w = image.getWidth()*3;
            g.drawImage(image,(corrupted ? 450 : 150)-w/2,30,w,120,null);
        }
        g.dispose();
        Path reports = Files.createDirectories(Path.of("build/reports"));
        javax.imageio.ImageIO.write(preview,"png",reports.resolve("labels.png").toFile());
    }

    @Test void switches(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var file = dir.resolve("settings.json");
        assertEquals(new Overlay.Settings(true,true),Overlay.Settings.load(file));
        for (boolean damage : List.of(true,false)) for (boolean dodge : List.of(true,false)) {
            java.nio.file.Files.writeString(file,"{\"showDamage\":"+damage+",\"showDodge\":"+dodge+"}");
            var settings = Overlay.Settings.load(file);
            assertEquals(damage ? "7" : null,settings.text(7,false));
            assertEquals(dodge ? "Уворот" : null,settings.text(0,false));
            assertEquals(dodge ? "Dodge" : null,settings.text(0,true));
        }
        java.nio.file.Files.writeString(file,"{\"showDamage\":1}");
        assertThrows(IllegalArgumentException.class,() -> Overlay.Settings.load(file));
    }

    @Test void labelsAndPanel() {
        var label = new Demo.Label("Alex","Боец Бухарь",1,false,10,10,0,Attempt.State.IDLE);
        var full = Overlay.label(label);
        var half = Overlay.label(new Demo.Label("Alex","Боец Бухарь",1,false,5,10,0,Attempt.State.IDLE));
        int x = Overlay.barX(label,full.getWidth());
        assertNotEquals(full.getRGB(x+25,33),half.getRGB(x+25,33));
        assertEquals(40,full.getHeight());
        var cursed = new Demo.Label("Alex","Боец Бухарь",1,true,10,10,0,Attempt.State.IDLE);
        var skull = Overlay.label(cursed);
        assertEquals(0xffebc4ff,skull.getRGB(Overlay.barX(cursed,skull.getWidth())-9,30));
        for (boolean en : List.of(false,true)) {
            var panel = Overlay.journal(List.of("Ёж поймал рыбу! +5 xp","Cthulhu’s tentacles! ".repeat(20)),en);
            assertEquals(440,panel.getWidth());
            assertEquals(350,panel.getHeight());
        }
    }
}
