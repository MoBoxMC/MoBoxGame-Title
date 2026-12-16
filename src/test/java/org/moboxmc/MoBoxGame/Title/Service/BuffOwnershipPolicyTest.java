package org.moboxmc.MoBoxGame.Title.Service;

import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.Test;
import org.moboxmc.MoBoxGame.Title.Config.BuffDefinition;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 本插件 Buff 归属与外部同类 Buff 保护测试。
 */
public class BuffOwnershipPolicyTest {
    private final BuffDefinition definition = new BuffDefinition("SPEED",
            PotionEffectType.SPEED,1,false,false,5,"");

    @Test
    public void ownedEffectCanBeCleanedUp() {
        PotionEffect owned = new PotionEffect(PotionEffectType.SPEED,definition.getDurationTicks(),
                1,false,false);

        assertTrue(BuffOwnershipPolicy.matches(owned,definition));
        assertTrue(BuffOwnershipPolicy.canRemove(owned,definition));
    }

    @Test
    public void foreignAmplifierIsNotTreatedAsOwned() {
        PotionEffect foreign = new PotionEffect(PotionEffectType.SPEED,120,2,false,false);

        assertFalse(BuffOwnershipPolicy.matches(foreign,definition));
        assertFalse(BuffOwnershipPolicy.canRemove(foreign,definition));
    }

    @Test
    public void foreignLongDurationIsNotRemoved() {
        PotionEffect foreign = new PotionEffect(PotionEffectType.SPEED,600,1,false,false);

        assertTrue(BuffOwnershipPolicy.matches(foreign,definition));
        assertFalse(BuffOwnershipPolicy.canRemove(foreign,definition));
    }

    @Test
    public void foreignVisibilityFlagsAreNotTreatedAsOwned() {
        PotionEffect ambient = new PotionEffect(PotionEffectType.SPEED,120,1,true,false);
        PotionEffect visible = new PotionEffect(PotionEffectType.SPEED,120,1,false,true);

        assertFalse(BuffOwnershipPolicy.matches(ambient,definition));
        assertFalse(BuffOwnershipPolicy.matches(visible,definition));
    }
}
