package org.moboxmc.MoBoxGame.Title.Config;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * 粒子颜色格式与自动推导测试。
 */
public class ParticleColorParserTest {
    @Test
    public void hexColorSupportsWithAndWithoutHash() {
        ParticleColor withHash = ParticleColorParser.parse("#3B82F6");
        ParticleColor withoutHash = ParticleColorParser.parse("3b82f6");

        assertEquals(new ParticleColor(59,130,246),withHash);
        assertEquals(withHash,withoutHash);
        assertEquals("#3B82F6",withHash.toHex());
    }

    @Test
    public void legacyColorCodesMapToRgb() {
        assertEquals(new ParticleColor(85,85,255),ParticleColorParser.parse("&9"));
        assertEquals(new ParticleColor(255,85,85),ParticleColorParser.parse("\u00a7c"));
        assertEquals(new ParticleColor(255,170,0),ParticleColorParser.parse("&6"));
    }

    @Test
    public void autoAndOmittedColorUseTitleColor() {
        assertEquals(new ParticleColor(85,255,85),
                ParticleColorParser.resolve("auto","&a"));
        assertEquals(new ParticleColor(59,130,246),
                ParticleColorParser.resolve("","#3B82F6"));
        assertEquals(new ParticleColor(85,255,255),
                ParticleColorParser.resolve(null,"\u00a7b"));
    }

    @Test
    public void invalidColorReturnsNull() {
        assertNull(ParticleColorParser.parse("#123"));
        assertNull(ParticleColorParser.parse("#GGGGGG"));
        assertNull(ParticleColorParser.parse("&z"));
        assertNull(ParticleColorParser.parse("not-a-color"));
        assertNull(ParticleColorParser.resolve("auto","not-a-color"));
    }

    @Test
    public void dustAliasesAreRecognizedAsColorable() {
        assertTrue(ParticleColorParser.isColorableType("DUST"));
        assertTrue(ParticleColorParser.isColorableType("redstone"));
        assertTrue(ParticleColorParser.isColorableType("COLOURED_DUST"));
        assertFalse(ParticleColorParser.isColorableType("FLAME"));
        assertFalse(ParticleColorParser.isColorableType("UNKNOWN"));
    }
}
