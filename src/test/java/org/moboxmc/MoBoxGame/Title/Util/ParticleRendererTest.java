package org.moboxmc.MoBoxGame.Title.Util;

import org.bukkit.Effect;
import org.junit.Test;
import org.moboxmc.MoBoxGame.Title.Config.ParticleColor;
import org.moboxmc.MoBoxGame.Title.Config.ParticleDefinition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * 1.8 粒子别名、头顶位置与安全降级测试。
 */
public class ParticleRendererTest {
    @Test
    public void dustAliasesResolveToLegacyColouredDust() {
        assertEquals(Effect.COLOURED_DUST,ParticleRenderer.legacyEffectFor("DUST"));
        assertEquals(Effect.COLOURED_DUST,ParticleRenderer.legacyEffectFor("REDSTONE"));
        assertEquals(Effect.COLOURED_DUST,ParticleRenderer.legacyEffectFor("coloured_dust"));
        assertNull(ParticleRenderer.legacyEffectFor("UNKNOWN_PARTICLE"));
    }

    @Test
    public void headLocationStaysAboveEyes() {
        assertEquals(66.1D,ParticleRenderer.resolveY(64.0D,65.62D,2.1D,true),0.0001D);
        assertEquals(65.77D,ParticleRenderer.resolveY(64.0D,65.62D,0.0D,true),0.0001D);
        assertEquals(64.0D,ParticleRenderer.resolveY(64.0D,65.62D,0.0D,false),0.0001D);
    }

    @Test
    public void renderWithMissingPlayerIsSafe() {
        ParticleRenderer renderer = new ParticleRenderer(null);
        ParticleDefinition definition = new ParticleDefinition("DUST",3,0.2D,0.0D,2.1D,
                1,false,"","head",new ParticleColor(59,130,246));

        assertFalse(renderer.render(null,definition));
        assertFalse(renderer.render(null,null));
        assertTrue(definition.isHeadLocation());
    }
}
