package io.github.alexsh.chattersvshorrors;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FighterViewTest {
    @Test void directionRowsAndSinglePassDeath() {
        var rows = new TextureRegion[4][4];
        for (var row : rows) java.util.Arrays.setAll(row,i -> new TextureRegion());
        var fish = new FighterView.Clip(rows,4,true);
        var single = new TextureRegion[][]{rows[0]};
        var joy = new FighterView.Clip(single,6,true);
        var death = new FighterView.Clip(single,5,false);
        for (int dir=0;dir<4;dir++) {
            assertSame(rows[dir][0],fish.at(dir,0));
            assertSame(rows[dir][1],fish.at(dir,1.25));
            assertSame(rows[0][2],joy.at(dir,1));
            assertSame(rows[0][0],death.at(dir,0));
            assertSame(rows[0][1],death.at(dir,0.2));
            assertSame(rows[0][3],death.at(dir,0.8));
            assertSame(rows[0][3],death.at(dir,29.9));
        }
    }
}
