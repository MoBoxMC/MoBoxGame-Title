package org.moboxmc.MoBoxGame.Title.Config;

/**
 * 单个头衔的粒子表现定义。
 */
public final class ParticleDefinition {
    private final String type;
    private final int count;
    private final double spread;
    private final double speed;
    private final double yOffset;
    private final int refreshIntervalSeconds;
    private final boolean selfOnly;
    private final String permission;

    public ParticleDefinition(String type,int count,double spread,double speed,double yOffset,
                              int refreshIntervalSeconds,boolean selfOnly,String permission) {
        if (type == null || type.trim().isEmpty()) {
            throw new IllegalArgumentException("粒子效果类型不能为空");
        }
        this.type = type.trim();
        this.count = Math.max(1,Math.min(100,count));
        this.spread = Math.max(0.0D,Math.min(8.0D,spread));
        this.speed = Math.max(0.0D,Math.min(4.0D,speed));
        this.yOffset = Math.max(-4.0D,Math.min(8.0D,yOffset));
        this.refreshIntervalSeconds = Math.max(1,Math.min(60,refreshIntervalSeconds));
        this.selfOnly = selfOnly;
        this.permission = permission == null ? "" : permission.trim();
    }

    public String getType() {
        return type;
    }

    public int getCount() {
        return count;
    }

    public double getSpread() {
        return spread;
    }

    public double getSpeed() {
        return speed;
    }

    public double getYOffset() {
        return yOffset;
    }

    public int getRefreshIntervalSeconds() {
        return refreshIntervalSeconds;
    }

    public long getRefreshIntervalMillis() {
        return refreshIntervalSeconds * 1000L;
    }

    public boolean isSelfOnly() {
        return selfOnly;
    }

    public String getPermission() {
        return permission;
    }

    public boolean hasPermission() {
        return !permission.isEmpty();
    }

    public boolean sameConfig(ParticleDefinition other) {
        if (other == null) {
            return false;
        }
        return type.equalsIgnoreCase(other.type)
                && count == other.count
                && Double.compare(spread,other.spread) == 0
                && Double.compare(speed,other.speed) == 0
                && Double.compare(yOffset,other.yOffset) == 0
                && refreshIntervalSeconds == other.refreshIntervalSeconds
                && selfOnly == other.selfOnly
                && permission.equals(other.permission);
    }
}
