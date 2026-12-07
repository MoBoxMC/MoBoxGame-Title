package org.moboxmc.MoBoxGame.Title.Util;

import org.bukkit.Material;

/**
 * Spigot 1.8 Material 名称解析。
 */
public final class MaterialUtil {
    private MaterialUtil() {
    }

    public static Material resolve(String name,Material fallback) {
        if (name == null || name.trim().isEmpty()) {
            return fallback;
        }
        Material material = Material.matchMaterial(name.trim());
        return material == null ? fallback : material;
    }
}