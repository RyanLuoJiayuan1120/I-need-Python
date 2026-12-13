package net.luojiayuan.ineedpython.runtime;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class RuntimeModuleResourceTest {

    @Test
    void bundledPythonModuleIsPresent() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/assets/ineedpython/ineedpython.py")) {
            assertNotNull(in, "ineedpython.py should be bundled in the mod resources");
            String source = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(source.contains("def on_tick"));
            assertTrue(source.contains("__INEEDPYTHON_REGISTRY__"));
        }
    }
}
