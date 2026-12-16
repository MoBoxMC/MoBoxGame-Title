package org.moboxmc.MoBoxGame.Title.Util;

import org.bukkit.potion.PotionEffectType;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 兼容 Spigot 1.8.8 与新版 Paper 药水类型名称的解析器。
 */
public final class PotionTypeResolver {
    private static final Map<String,String> ALIASES = createAliases();

    private PotionTypeResolver() {
    }

    public static PotionEffectType resolve(String configuredName) {
        String normalized = normalize(configuredName);
        if (normalized.isEmpty()) {
            return null;
        }
        PotionEffectType direct = PotionEffectType.getByName(normalized);
        if (direct != null) {
            return direct;
        }
        String alias = ALIASES.get(normalized);
        if (alias != null) {
            PotionEffectType aliased = PotionEffectType.getByName(alias);
            if (aliased != null) {
                return aliased;
            }
        }
        PotionEffectType field = resolveField(normalized);
        if (field != null) {
            return field;
        }
        return alias == null ? null : resolveField(alias);
    }

    public static String normalize(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "";
        }
        return name.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]+","_");
    }

    private static Map<String,String> createAliases() {
        Map<String,String> aliases = new HashMap<String,String>();
        pair(aliases,"SLOW","SLOWNESS");
        pair(aliases,"FAST_DIGGING","HASTE");
        pair(aliases,"SLOW_DIGGING","MINING_FATIGUE");
        pair(aliases,"INCREASE_DAMAGE","STRENGTH");
        pair(aliases,"HEAL","INSTANT_HEALTH");
        pair(aliases,"HARM","INSTANT_DAMAGE");
        pair(aliases,"JUMP","JUMP_BOOST");
        pair(aliases,"CONFUSION","NAUSEA");
        pair(aliases,"DAMAGE_RESISTANCE","RESISTANCE");
        return Collections.unmodifiableMap(aliases);
    }

    private static void pair(Map<String,String> aliases,String first,String second) {
        aliases.put(first,second);
        aliases.put(second,first);
    }

    private static PotionEffectType resolveField(String fieldName) {
        try {
            Object value = PotionEffectType.class.getField(fieldName).get(null);
            return value instanceof PotionEffectType ? (PotionEffectType) value : null;
        } catch (Exception ignored) {
            return null;
        }
    }
}
