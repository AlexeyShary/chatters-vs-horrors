package io.github.alexsh.chattersvshorrors.lwjgl3;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AssetIndexTest {
    @Test
    void packagedIndexMatchesExternalFiles() throws Exception {
        Path root = Path.of(System.getProperty("assetsDir"));
        try (var files = Files.walk(root)) {
            var expected = files.filter(Files::isRegularFile)
                .map(root::relativize)
                .map(path -> path.toString().replace('\\', '/'))
                .filter(name -> !name.equals("assets.txt"))
                .sorted().toList();
            assertFalse(expected.isEmpty());
            var index = getClass().getResource("/assets.txt");
            assertNotNull(index);
            assertEquals(expected, Files.readAllLines(Path.of(index.toURI())));
        }
    }
}
