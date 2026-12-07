package org.moboxmc.MoBoxGame.Title.API;

/**
 * 只读头衔视图。
 *
 * <p>该对象不依赖 Bukkit 实体，可安全传给其他插件。displayName 为无颜色文本，
 * coloredPrefix 已转换为 Minecraft 颜色控制符。</p>
 */
public final class TitleView {
    private final String id;
    private final String displayName;
    private final String coloredPrefix;
    private final String color;
    private final String source;
    private final int priority;
    private final String group;
    private final String permission;
    private final boolean alwaysUnlocked;

    public TitleView(String id, String displayName, String coloredPrefix, String color,
                     String source, int priority, String group, String permission,
                     boolean alwaysUnlocked) {
        this.id = id;
        this.displayName = displayName;
        this.coloredPrefix = coloredPrefix;
        this.color = color;
        this.source = source;
        this.priority = priority;
        this.group = group;
        this.permission = permission;
        this.alwaysUnlocked = alwaysUnlocked;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getColoredPrefix() {
        return coloredPrefix;
    }

    public String getColor() {
        return color;
    }

    public String getSource() {
        return source;
    }

    public int getPriority() {
        return priority;
    }

    public String getGroup() {
        return group;
    }

    public String getPermission() {
        return permission;
    }

    public boolean isAlwaysUnlocked() {
        return alwaysUnlocked;
    }
}