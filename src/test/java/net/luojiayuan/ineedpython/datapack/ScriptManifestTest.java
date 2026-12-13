package net.luojiayuan.ineedpython.datapack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ScriptManifestTest {

    @Test
    void parsesOrderedScripts() {
        ScriptManifest manifest = ScriptManifest.parse("{\"version\":1,\"order\":[\"main.py\",\"world.py\"]}");
        assertEquals(List.of("main.py", "world.py"), manifest.order());
    }

    @Test
    void emptyOnGarbage() {
        assertTrue(ScriptManifest.parse("not json").order().isEmpty());
        assertTrue(ScriptManifest.parse(null).order().isEmpty());
    }

    @Test
    void ignoresNonStringEntries() {
        ScriptManifest manifest = ScriptManifest.parse("{\"order\":[\"a.py\",7,null,[\"b.py\"]]}");
        assertEquals(List.of("a.py"), manifest.order());
    }
}
