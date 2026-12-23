package vantix.look;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeldLightTest {
    /** The shader's side: 16 for each level of light. */
    private static float read(float end) { return (end - (float) Math.floor(end)) * 256; }

    @Test void everyLevelComesOutOfTheFogAgain() {
        for (float end : new float[] {0, 16, 2048, 4095.7f, 32768, 1e9f, Float.MAX_VALUE}) {
            for (int light = 0; light <= 15; light++) assertEquals(light * 16, read(HeldLight.with(end, light)), "light " + light + " at " + end);
        }
    }

    @Test void theCloudsStayWhereTheyAre() {
        assertEquals(2048, HeldLight.with(2048, 0));
        assertEquals(2048, HeldLight.with(2048, 15), 0.95);
    }

    @Test void onlyShadersWithLightAndFogChange() {
        String none = "in vec3 Position;\nvoid main() {\n}\n";
        assertSame(none, HeldLight.shader(none));
        String lit = "uniform sampler2D Sampler2;\nfloat FogCloudsEnd;\nin vec3 Position;\nin ivec2 UV2;\nvoid main() {\n    vec3 pos = Position + ModelOffset;\n    gl_Position = ModelViewMat * vec4(pos, 1.0);\n    c = light(Sampler2, UV2);\n}\n";
        String got = HeldLight.shader(lit);
        assertTrue(got.contains("vec4(Position + ModelOffset, 1.0)"));
        assertTrue(got.indexOf("#define UV2") > got.indexOf("in ivec2 UV2") && got.indexOf("#define UV2") < got.indexOf("void main"));
    }
}
