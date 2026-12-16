package org.moboxmc.MoBoxGame.Title.Config;

import org.bukkit.potion.PotionEffectType;
import org.moboxmc.MoBoxGame.Lib.Config.Config;
import org.moboxmc.MoBoxGame.Lib.Config.MapConfig;
import org.moboxmc.MoBoxGame.Title.Util.PotionTypeResolver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 解析头衔定义中的可选粒子与 Buff 配置。
 *
 * <p>单个头衔的扩展配置错误只禁用对应效果并记录警告，不阻止基础头衔加载。</p>
 */
final class TitleFeatureParser {
    private TitleFeatureParser() {
    }

    static ParticleDefinition parseParticle(String titleId,Config section,List<String> warnings) {
        Object raw = section.get("particles");
        if (raw == null) {
            return null;
        }
        String prefix = "titles." + titleId + ".particles";
        if (!(raw instanceof Map)) {
            warnings.add(prefix + " 必须是映射，已禁用该头衔粒子");
            return null;
        }
        Config particle = new MapConfig(TitleCatalog.toStringMap((Map<?,?>) raw));
        if (!readEnabled(particle,prefix + ".enabled",warnings)) {
            return null;
        }
        String type = trim(particle.getString("type",""));
        if (type.isEmpty()) {
            warnings.add(prefix + ".type 不能为空，已禁用该头衔粒子");
            return null;
        }
        int count = readInt(particle,"count",8,1,100,prefix + ".count",warnings);
        double spread = readDouble(particle,"spread",0.25D,0.0D,8.0D,
                prefix + ".spread",warnings);
        double speed = readDouble(particle,"speed",0.01D,0.0D,4.0D,
                prefix + ".speed",warnings);
        double yOffset = readDouble(particle,"y-offset",1.0D,-4.0D,8.0D,
                prefix + ".y-offset",warnings);
        int interval = readInt(particle,"refresh-interval-seconds",1,1,60,
                prefix + ".refresh-interval-seconds",warnings);
        boolean selfOnly = readBoolean(particle,"self-only",false,
                prefix + ".self-only",warnings);
        String permission = trim(particle.getString("permission",""));
        String location = trim(particle.getString("location","feet")).toLowerCase(Locale.ROOT);
        if (!"feet".equals(location) && !"head".equals(location)) {
            warnings.add(prefix + ".location 只能是 feet 或 head，已回退为 feet");
            location = "feet";
        }
        ParticleColor color = null;
        if (ParticleColorParser.isColorableType(type)) {
            String configuredColor = particle.getString("color","");
            color = ParticleColorParser.resolve(configuredColor,section.getString("color",""));
            if (color == null) {
                if (ParticleColorParser.isAuto(configuredColor)) {
                    warnings.add(prefix + ".color 无法从头衔 color 推导，已使用白色");
                    color = ParticleColorParser.WHITE;
                } else {
                    warnings.add(prefix + ".color 无法识别：" + configuredColor.trim()
                            + "，已禁用该头衔粒子");
                    return null;
                }
            }
        }
        return new ParticleDefinition(type,count,spread,speed,yOffset,interval,selfOnly,permission,
                location,color);
    }

    static List<BuffDefinition> parseBuffs(String titleId,Config section,List<String> warnings) {
        Object raw = section.get("buffs");
        if (raw == null) {
            return Collections.emptyList();
        }
        String base = "titles." + titleId + ".buffs";
        List<?> entries;
        if (raw instanceof List) {
            entries = (List<?>) raw;
        } else if (raw instanceof Map) {
            entries = Collections.singletonList(raw);
        } else {
            warnings.add(base + " 必须是列表或映射，已禁用该头衔 Buff");
            return Collections.emptyList();
        }
        List<BuffDefinition> result = new ArrayList<BuffDefinition>();
        Set<String> seenTypes = new LinkedHashSet<String>();
        for (int i = 0; i < entries.size(); i++) {
            Object item = entries.get(i);
            String prefix = base + "[" + i + "]";
            if (!(item instanceof Map)) {
                warnings.add(prefix + " 必须是映射，已跳过");
                continue;
            }
            Config buff = new MapConfig(TitleCatalog.toStringMap((Map<?,?>) item));
            if (!readEnabled(buff,prefix + ".enabled",warnings)) {
                continue;
            }
            String configuredType = trim(buff.getString("type",""));
            if (configuredType.isEmpty()) {
                warnings.add(prefix + ".type 不能为空，已跳过");
                continue;
            }
            PotionEffectType effectType = PotionTypeResolver.resolve(configuredType);
            if (effectType == null) {
                warnings.add(prefix + ".type 无法识别：" + configuredType + "，已跳过");
                continue;
            }
            String key = PotionTypeResolver.normalize(configuredType);
            if (!seenTypes.add(key)) {
                warnings.add(prefix + ".type 重复：" + configuredType + "，已跳过");
                continue;
            }
            int amplifier = readInt(buff,"amplifier",0,0,255,prefix + ".amplifier",warnings);
            boolean ambient = readBoolean(buff,"ambient",false,prefix + ".ambient",warnings);
            boolean particles = readBoolean(buff,"particles",false,prefix + ".particles",warnings);
            int interval = readInt(buff,"refresh-interval-seconds",5,1,60,
                    prefix + ".refresh-interval-seconds",warnings);
            String permission = trim(buff.getString("permission",""));
            result.add(new BuffDefinition(configuredType,effectType,amplifier,ambient,
                    particles,interval,permission));
        }
        return Collections.unmodifiableList(result);
    }

    private static boolean readBoolean(Config config,String path,boolean defaultValue,
                                       String fullPath,List<String> warnings) {
        Object raw = config.get(path);
        if (raw == null) {
            return defaultValue;
        }
        if (raw instanceof Boolean) {
            return ((Boolean) raw).booleanValue();
        }
        String value = String.valueOf(raw).trim();
        if ("true".equalsIgnoreCase(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value)) {
            return false;
        }
        warnings.add(fullPath + " 必须为 true 或 false，已使用默认值 " + defaultValue);
        return defaultValue;
    }

    private static boolean readEnabled(Config config,String fullPath,List<String> warnings) {
        Object raw = config.get("enabled");
        if (raw == null) {
            return true;
        }
        if (raw instanceof Boolean) {
            return ((Boolean) raw).booleanValue();
        }
        String value = String.valueOf(raw).trim();
        if ("true".equalsIgnoreCase(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value)) {
            return false;
        }
        warnings.add(fullPath + " 必须为 true 或 false，已禁用该效果");
        return false;
    }

    private static int readInt(Config config,String path,int defaultValue,int min,int max,
                               String fullPath,List<String> warnings) {
        Object raw = config.get(path);
        if (raw == null) {
            return defaultValue;
        }
        int value;
        try {
            if (raw instanceof Number) {
                value = ((Number) raw).intValue();
            } else {
                value = Integer.parseInt(String.valueOf(raw).trim());
            }
        } catch (RuntimeException e) {
            warnings.add(fullPath + " 不是有效整数，已使用默认值 " + defaultValue);
            return defaultValue;
        }
        if (value < min || value > max) {
            int clamped = Math.max(min,Math.min(max,value));
            warnings.add(fullPath + " 超出范围 " + min + "-" + max + "，已调整为 " + clamped);
            return clamped;
        }
        return value;
    }

    private static double readDouble(Config config,String path,double defaultValue,
                                     double min,double max,String fullPath,List<String> warnings) {
        Object raw = config.get(path);
        if (raw == null) {
            return defaultValue;
        }
        double value;
        try {
            if (raw instanceof Number) {
                value = ((Number) raw).doubleValue();
            } else {
                value = Double.parseDouble(String.valueOf(raw).trim());
            }
        } catch (RuntimeException e) {
            warnings.add(fullPath + " 不是有效数字，已使用默认值 " + defaultValue);
            return defaultValue;
        }
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            warnings.add(fullPath + " 不是有效数字，已使用默认值 " + defaultValue);
            return defaultValue;
        }
        if (value < min || value > max) {
            double clamped = Math.max(min,Math.min(max,value));
            warnings.add(fullPath + " 超出范围 " + min + "-" + max + "，已调整为 " + clamped);
            return clamped;
        }
        return value;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
