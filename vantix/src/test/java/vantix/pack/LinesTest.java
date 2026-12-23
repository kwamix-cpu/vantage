package vantix.pack;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class LinesTest {
    @Test void joins() {
        assertEquals("#version 330\n#define A 1 + 2\n\nfloat x;\n", Lines.join("#version 330\n#define A 1 +\\\n 2\nfloat x;\n"));
        assertEquals("#version 150\n#define A 1 + 2 + 3\n\n\nx", Lines.join("#version 150\n#define A 1 +\\\r\n 2 +\\\n 3\nx"));
    }

    @Test void comments() {
        assertEquals("/* a \n b */ c d\n\n// e \nf", Lines.join("/* a \\\n b */ c\\\n d\n// e \\\nf"));
        assertEquals("a // \\ not one\nb c\n\n", Lines.join("a // \\ not one\nb\\\n c\n"));
    }

    @Test void newer() {
        String s = "// hi\n/* there */\n#version 450\na\\\nb";
        assertSame(s, Lines.join(s));
        String none = "#version 330\nvoid main() {}";
        assertSame(none, Lines.join(none));
    }
}
