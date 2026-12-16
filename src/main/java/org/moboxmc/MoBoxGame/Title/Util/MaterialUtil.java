package org.moboxmc.MoBoxGame.Title.Util;

import org.bukkit.Material;

import java.util.Locale;

/**
 * 兼容 Spigot 1.8 与新版 Paper 的菜单物品解析。
 */
public final class MaterialUtil {
    private static final String[] COLORS = {
            "WHITE","ORANGE","MAGENTA","LIGHT_BLUE","YELLOW","LIME","PINK","GRAY",
            "LIGHT_GRAY","CYAN","PURPLE","BLUE","BROWN","GREEN","RED","BLACK"
    };

    private MaterialUtil() {
    }

    public static Material resolve(String name,Material fallback) {
        return resolve(name,fallback,0);
    }

    public static Material resolve(String name,Material fallback,int data) {
        if (name == null || name.trim().isEmpty()) {
            return fallback == null ? Material.PAPER : fallback;
        }
        String normalized = name.trim().toUpperCase(Locale.ROOT);
        Material material = Material.matchMaterial(normalized);
        if (material != null) {
            return material;
        }
        String modern = modernName(normalized,data);
        if (modern != null) {
            material = Material.matchMaterial(modern);
            if (material != null) {
                return material;
            }
        }
        return fallback == null ? Material.PAPER : fallback;
    }

    static String modernName(String legacyName,int data) {
        String normalized = legacyName == null
                ? "" : legacyName.trim().toUpperCase(Locale.ROOT);
        String color = COLORS[Math.max(0,Math.min(15,data))];
        if ("WOOL".equals(normalized)) {
            return color + "_WOOL";
        }
        if ("STAINED_GLASS_PANE".equals(normalized)) {
            return color + "_STAINED_GLASS_PANE";
        }
        return null;
    }
}
