package io.github.alexsh.chattersvshorrors;

import io.github.alexsh.chattersvshorrors.events.Attempt;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class OverlayTest {
    @Test void labelsAndPanel() {
        var full = Overlay.label(new Demo.Label("Alex Боец Бухарь Lvl 5",10,10,0,Attempt.State.IDLE));
        var half = Overlay.label(new Demo.Label("Alex Боец Бухарь Lvl 5",5,10,0,Attempt.State.IDLE));
        assertNotEquals(full.getRGB(full.getWidth()/2+5,18),half.getRGB(half.getWidth()/2+5,18));
        for (boolean en : List.of(false,true)) {
            var panel = Overlay.journal(List.of("Ёж поймал рыбу! +5 xp","Cthulhu’s tentacles! ".repeat(20)),en);
            assertEquals(452,panel.getWidth());
            assertEquals(348,panel.getHeight());
        }
    }
}
