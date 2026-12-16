package org.moboxmc.MoBoxGame.Title.Config;

import org.moboxmc.MoBoxGame.Lib.Message.ColorCode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 配置中的单个头衔定义。
 */
public final class TitleDefinition {
    private final String id;
    private final String displayName;
    private final String prefix;
    private final String color;
    private final String group;
    private final String permission;
    private final int priority;
    private final boolean alwaysUnlocked;
    private final String source;
    private final String material;
    private final int data;
    private final ParticleDefinition particleDefinition;
    private final List<BuffDefinition> buffDefinitions;

    public TitleDefinition(String id, String displayName, String prefix, String color,
                           String group, String permission, int priority,
                           boolean alwaysUnlocked, String source, String material, int data) {
        this(id,displayName,prefix,color,group,permission,priority,alwaysUnlocked,source,
                material,data,null,Collections.<BuffDefinition>emptyList());
    }

    public TitleDefinition(String id, String displayName, String prefix, String color,
                           String group, String permission, int priority,
                           boolean alwaysUnlocked, String source, String material, int data,
                           ParticleDefinition particleDefinition,
                           List<BuffDefinition> buffDefinitions) {
        this.id = require(id,"头衔 ID");
        this.displayName = require(displayName,"display-name");
        this.prefix = prefix == null ? "" : prefix.trim();
        this.color = color == null ? "" : color.trim();
        this.group = group == null ? "" : group.trim();
        this.permission = permission == null ? "" : permission.trim();
        this.priority = priority;
        this.alwaysUnlocked = alwaysUnlocked;
        this.source = source == null || source.trim().isEmpty() ? "配置文件" : source.trim();
        this.material = material == null || material.trim().isEmpty() ? "PAPER" : material.trim();
        this.data = data < 0 ? 0 : data;
        this.particleDefinition = particleDefinition;
        this.buffDefinitions = buffDefinitions == null || buffDefinitions.isEmpty()
                ? Collections.<BuffDefinition>emptyList()
                : Collections.unmodifiableList(new ArrayList<BuffDefinition>(buffDefinitions));
    }

    private static String require(String value,String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " 不能为空");
        }
        return value.trim();
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPrefix() {
        return prefix;
    }

    public String getColoredPrefix() {
        String value = prefix.isEmpty()
                ? ColorCode.translate(color + displayName) : ColorCode.translate(prefix);
        if (!value.endsWith(" ")) {
            value = value + " ";
        }
        return value;
    }

    public String getColor() {
        return color;
    }

    public String getColoredColor() {
        return ColorCode.translate(color);
    }

    public String getGroup() {
        return group;
    }

    public String getPermission() {
        return permission;
    }

    public int getPriority() {
        return priority;
    }

    public boolean isAlwaysUnlocked() {
        return alwaysUnlocked;
    }

    public String getSource() {
        return source;
    }

    public String getMaterial() {
        return material;
    }

    public int getData() {
        return data;
    }

    public ParticleDefinition getParticleDefinition() {
        return particleDefinition;
    }

    public boolean hasParticleDefinition() {
        return particleDefinition != null;
    }

    public List<BuffDefinition> getBuffDefinitions() {
        return buffDefinitions;
    }

    public boolean hasBuffDefinitions() {
        return !buffDefinitions.isEmpty();
    }

    public boolean hasGroup() {
        return !group.isEmpty();
    }

    public boolean hasPermission() {
        return !permission.isEmpty();
    }

    public String getGroupKey() {
        return group.toLowerCase(Locale.ROOT);
    }

    public String getPermissionKey() {
        return permission.toLowerCase(Locale.ROOT);
    }
}
