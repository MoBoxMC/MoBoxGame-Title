package org.moboxmc.MoBoxGame.Title.Config;

import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * 单个头衔的 Buff 定义。
 */
public final class BuffDefinition {
    private final String configuredType;
    private final PotionEffectType type;
    private final int amplifier;
    private final boolean ambient;
    private final boolean particles;
    private final int refreshIntervalSeconds;
    private final String permission;

    public BuffDefinition(String configuredType,PotionEffectType type,int amplifier,
                          boolean ambient,boolean particles,int refreshIntervalSeconds,
                          String permission) {
        if (type == null) {
            throw new IllegalArgumentException("药水效果类型不能为空");
        }
        this.configuredType = configuredType == null || configuredType.trim().isEmpty()
                ? "UNKNOWN" : configuredType.trim();
        this.type = type;
        this.amplifier = Math.max(0,Math.min(255,amplifier));
        this.ambient = ambient;
        this.particles = particles;
        this.refreshIntervalSeconds = Math.max(1,Math.min(60,refreshIntervalSeconds));
        this.permission = permission == null ? "" : permission.trim();
    }

    public String getConfiguredType() {
        return configuredType;
    }

    public PotionEffectType getType() {
        return type;
    }

    public int getAmplifier() {
        return amplifier;
    }

    public boolean isAmbient() {
        return ambient;
    }

    public boolean hasParticles() {
        return particles;
    }

    public int getRefreshIntervalSeconds() {
        return refreshIntervalSeconds;
    }

    public long getRefreshIntervalMillis() {
        return refreshIntervalSeconds * 1000L;
    }

    public String getPermission() {
        return permission;
    }

    public boolean hasPermission() {
        return !permission.isEmpty();
    }

    public int getDurationTicks() {
        return refreshIntervalSeconds * 20 + 20;
    }

    public PotionEffect createPotionEffect() {
        return new PotionEffect(type,getDurationTicks(),amplifier,ambient,particles);
    }

    public boolean sameConfig(BuffDefinition other) {
        if (other == null) {
            return false;
        }
        return type.equals(other.type)
                && amplifier == other.amplifier
                && ambient == other.ambient
                && particles == other.particles
                && refreshIntervalSeconds == other.refreshIntervalSeconds
                && permission.equals(other.permission);
    }
}
