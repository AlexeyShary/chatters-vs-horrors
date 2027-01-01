package io.github.alexsh.chattersvshorrors;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReleaseTest {
    @Test void onlyNormalLaunchCreatesTwitchPanel() {
        assertTrue(new Main().interactive());
        assertFalse(new Main("--demo","15","12345","--refill").interactive());
        assertFalse(new Main("--demo","15","--save").interactive());
    }
}
