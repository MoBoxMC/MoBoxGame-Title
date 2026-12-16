package org.moboxmc.MoBoxGame.Title.Service;

import org.bukkit.potion.PotionEffect;
import org.moboxmc.MoBoxGame.Title.Config.BuffDefinition;

/**
 * 本插件 Buff 归属判断。
 *
 * <p>清理前同时比较效果类型、等级、ambient、粒子开关与剩余持续时间，
 * 其他插件写入的同类 Buff 不会被误删。</p>
 */
public final class BuffOwnershipPolicy {
    private static final int REMOVE_GRACE_TICKS = 60;

    private BuffOwnershipPolicy() {
    }

    public static boolean matches(PotionEffect effect,BuffDefinition definition) {
        if (effect == null || definition == null || effect.getType() == null) {
            return false;
        }
        return definition.getType().equals(effect.getType())
                && effect.getAmplifier() == definition.getAmplifier()
                && effect.isAmbient() == definition.isAmbient()
                && effect.hasParticles() == definition.hasParticles();
    }

    public static boolean canRemove(PotionEffect effect,BuffDefinition definition) {
        if (!matches(effect,definition)) {
            return false;
        }
        return effect.getDuration() <= definition.getDurationTicks() + REMOVE_GRACE_TICKS;
    }
}
