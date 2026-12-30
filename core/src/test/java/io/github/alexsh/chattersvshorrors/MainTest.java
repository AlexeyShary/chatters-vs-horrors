package io.github.alexsh.chattersvshorrors;

import com.badlogic.gdx.Gdx;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MainTest {
    @Test
    void constructionRequiresNoGraphicsContext() {
        assertNull(Gdx.app);
        assertNull(Gdx.gl);
        assertDoesNotThrow(() -> { new Main(); });
        assertNull(Gdx.gl);
    }
}
