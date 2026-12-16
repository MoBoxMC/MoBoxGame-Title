package org.moboxmc.MoBoxGame.Title.Util;

import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Title.Config.ParticleDefinition;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 跨 Spigot 1.8.8 与 Paper 26.3 的粒子渲染适配器。
 *
 * <p>优先反射调用新版 Particle / spawnParticle，1.8.8 回退到 Effect 与
 * World.Spigot#playEffect 或 Player#playEffect。无法解析的类型只记录一次警告并跳过。</p>
 */
public final class ParticleRenderer {
    private static final ResolvedParticle INVALID = new ResolvedParticle(null,null);
    private static final Map<String,String[]> ALIASES = createAliases();

    private final LibLogger logger;
    private final Map<String,ResolvedParticle> cache =
            new ConcurrentHashMap<String,ResolvedParticle>();
    private final Random random = new Random();
    private final Class<?> particleClass;
    private final Method particleValueOf;
    private final Method worldSpawnParticle;
    private final Method playerSpawnParticle;
    private final Method legacyWorldPlayEffect;
    private final Method legacyPlayerPlayEffect;

    public ParticleRenderer(LibLogger logger) {
        this.logger = logger;
        Class<?> foundParticle = null;
        Method foundValueOf = null;
        Method foundWorldSpawn = null;
        Method foundPlayerSpawn = null;
        try {
            foundParticle = Class.forName("org.bukkit.Particle");
            foundValueOf = foundParticle.getMethod("valueOf",String.class);
            foundWorldSpawn = World.class.getMethod("spawnParticle",foundParticle,
                    Location.class,int.class,double.class,double.class,double.class,double.class);
            try {
                foundPlayerSpawn = Player.class.getMethod("spawnParticle",foundParticle,
                        Location.class,int.class,double.class,double.class,double.class,double.class);
            } catch (NoSuchMethodException ignored) {
                foundPlayerSpawn = null;
            }
        } catch (Exception ignored) {
            foundParticle = null;
            foundValueOf = null;
            foundWorldSpawn = null;
            foundPlayerSpawn = null;
        }
        this.particleClass = foundParticle;
        this.particleValueOf = foundValueOf;
        this.worldSpawnParticle = foundWorldSpawn;
        this.playerSpawnParticle = foundPlayerSpawn;
        this.legacyWorldPlayEffect = findLegacyWorldMethod();
        this.legacyPlayerPlayEffect = findLegacyPlayerMethod();
    }

    public boolean render(Player player,ParticleDefinition definition) {
        if (player == null || definition == null || !player.isOnline()) {
            return false;
        }
        ResolvedParticle resolved = resolve(definition.getType());
        if (resolved == null) {
            return false;
        }
        Location center = player.getLocation().clone();
        center.add(0.0D,definition.getYOffset(),0.0D);
        try {
            if (resolved.modernParticle != null) {
                if (definition.isSelfOnly() && playerSpawnParticle != null) {
                    playerSpawnParticle.invoke(player,resolved.modernParticle,center,
                            definition.getCount(),definition.getSpread(),definition.getSpread(),
                            definition.getSpread(),definition.getSpeed());
                } else if (worldSpawnParticle != null) {
                    worldSpawnParticle.invoke(player.getWorld(),resolved.modernParticle,center,
                            definition.getCount(),definition.getSpread(),definition.getSpread(),
                            definition.getSpread(),definition.getSpeed());
                }
                return true;
            }
            if (resolved.legacyEffect == null) {
                return false;
            }
            if (definition.isSelfOnly() && legacyPlayerPlayEffect != null) {
                for (int i = 0; i < definition.getCount(); i++) {
                    Location point = withSpread(center,definition.getSpread());
                    legacyPlayerPlayEffect.invoke(player,point,resolved.legacyEffect,Integer.valueOf(0));
                }
                return true;
            }
            if (legacyWorldPlayEffect != null) {
                legacyWorldPlayEffect.invoke(player.getWorld().spigot(),center,
                        resolved.legacyEffect,Integer.valueOf(0),Integer.valueOf(0),
                        Float.valueOf((float) definition.getSpread()),
                        Float.valueOf((float) definition.getSpread()),
                        Float.valueOf((float) definition.getSpread()),
                        Float.valueOf((float) definition.getSpeed()),
                        Integer.valueOf(definition.getCount()),Integer.valueOf(32));
                return true;
            }
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            invalidate(definition.getType(),"粒子效果执行失败：" + definition.getType()
                    + "（" + cause.getMessage() + "），已跳过该效果");
        } catch (Exception e) {
            invalidate(definition.getType(),"粒子效果执行失败：" + definition.getType()
                    + "（" + e.getMessage() + "），已跳过该效果");
        }
        return false;
    }

    private ResolvedParticle resolve(String configuredType) {
        String normalized = normalize(configuredType);
        if (normalized.isEmpty()) {
            return null;
        }
        ResolvedParticle cached = cache.get(normalized);
        if (cached != null) {
            return cached == INVALID ? null : cached;
        }
        String[] candidates = candidates(normalized);
        ResolvedParticle resolved = null;
        if (particleClass != null && particleValueOf != null && worldSpawnParticle != null) {
            for (String candidate : candidates) {
                try {
                    Object value = particleValueOf.invoke(null,candidate);
                    if (value != null) {
                        resolved = new ResolvedParticle(value,null);
                        break;
                    }
                } catch (Exception ignored) {
                    //继续尝试兼容别名
                }
            }
        }
        if (resolved == null && particleClass == null && legacyWorldPlayEffect != null) {
            for (String candidate : candidates) {
                try {
                    Effect effect = Effect.valueOf(candidate);
                    if (effect != null && effect.getType() == Effect.Type.PARTICLE) {
                        resolved = new ResolvedParticle(null,effect);
                        break;
                    }
                } catch (Exception ignored) {
                    //继续尝试兼容别名
                }
            }
        }
        if (resolved == null) {
            cache.put(normalized,INVALID);
            warn("粒子类型不可用：" + configuredType
                    + "，请使用当前服务端支持的 Particle 或 Effect 名称；已跳过该头衔粒子");
            return null;
        }
        cache.put(normalized,resolved);
        return resolved;
    }

    private void invalidate(String configuredType,String message) {
        cache.put(normalize(configuredType),INVALID);
        warn(message);
    }

    private Location withSpread(Location center,double spread) {
        double x = (random.nextDouble() - 0.5D) * 2.0D * spread;
        double y = (random.nextDouble() - 0.5D) * 2.0D * spread;
        double z = (random.nextDouble() - 0.5D) * 2.0D * spread;
        return center.clone().add(x,y,z);
    }

    private void warn(String message) {
        if (logger != null) {
            logger.warn(message);
        }
    }

    private static Method findLegacyWorldMethod() {
        try {
            Class<?> spigotClass = Class.forName("org.bukkit.World$Spigot");
            return spigotClass.getMethod("playEffect",Location.class,Effect.class,
                    int.class,int.class,float.class,float.class,float.class,float.class,
                    int.class,int.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Method findLegacyPlayerMethod() {
        try {
            return Player.class.getMethod("playEffect",Location.class,Effect.class,int.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String normalize(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "";
        }
        return value.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]+","_");
    }

    private static String[] candidates(String normalized) {
        Set<String> result = new LinkedHashSet<String>();
        result.add(normalized);
        String[] aliases = ALIASES.get(normalized);
        if (aliases != null) {
            result.addAll(Arrays.asList(aliases));
        }
        return result.toArray(new String[result.size()]);
    }

    private static Map<String,String[]> createAliases() {
        Map<String,String[]> aliases = new HashMap<String,String[]>();
        add(aliases,"FLAME","MOBSPAWNER_FLAMES");
        add(aliases,"MOBSPAWNER_FLAMES","FLAME");
        add(aliases,"EXPLOSION_NORMAL","POOF","SMOKE");
        add(aliases,"POOF","EXPLOSION_NORMAL","SMOKE");
        add(aliases,"EXPLOSION_LARGE","EXPLOSION");
        add(aliases,"EXPLOSION","EXPLOSION_LARGE");
        add(aliases,"EXPLOSION_HUGE","EXPLOSION_EMITTER");
        add(aliases,"EXPLOSION_EMITTER","EXPLOSION_HUGE");
        add(aliases,"CRIT_MAGIC","ENCHANTED_HIT");
        add(aliases,"ENCHANTED_HIT","CRIT_MAGIC");
        add(aliases,"ENCHANTMENT_TABLE","ENCHANT");
        add(aliases,"ENCHANT","ENCHANTMENT_TABLE");
        add(aliases,"SPELL_MOB","ENTITY_EFFECT");
        add(aliases,"ENTITY_EFFECT","SPELL_MOB");
        add(aliases,"SPELL_MOB_AMBIENT","ENTITY_EFFECT");
        add(aliases,"SPELL_WITCH","WITCH");
        add(aliases,"WITCH","SPELL_WITCH");
        add(aliases,"SPELL","EFFECT");
        add(aliases,"EFFECT","SPELL");
        add(aliases,"VILLAGER_HAPPY","HAPPY_VILLAGER");
        add(aliases,"HAPPY_VILLAGER","VILLAGER_HAPPY");
        add(aliases,"REDSTONE","DUST","COLOURED_DUST");
        add(aliases,"DUST","REDSTONE","COLOURED_DUST");
        add(aliases,"WATER_BUBBLE","BUBBLE");
        add(aliases,"BUBBLE","WATER_BUBBLE");
        add(aliases,"WATER_SPLASH","SPLASH");
        add(aliases,"SPLASH","WATER_SPLASH");
        add(aliases,"WATER_DRIP","DRIPPING_WATER","WATERDRIP");
        add(aliases,"DRIPPING_WATER","WATER_DRIP","WATERDRIP");
        add(aliases,"LAVA","LAVA_POP");
        add(aliases,"LAVA_POP","LAVA");
        add(aliases,"SNOWBALL","SNOWFLAKE");
        add(aliases,"SNOWFLAKE","SNOWBALL");
        add(aliases,"SLIME","ITEM_SLIME");
        add(aliases,"ITEM_SLIME","SLIME");
        add(aliases,"TOTEM","TOTEM_OF_UNDYING");
        add(aliases,"TOTEM_OF_UNDYING","TOTEM");
        add(aliases,"ENDER_SIGNAL","REVERSE_PORTAL");
        return Collections.unmodifiableMap(aliases);
    }

    private static void add(Map<String,String[]> aliases,String key,String... values) {
        aliases.put(key,values);
    }

    private static final class ResolvedParticle {
        private final Object modernParticle;
        private final Effect legacyEffect;

        private ResolvedParticle(Object modernParticle,Effect legacyEffect) {
            this.modernParticle = modernParticle;
            this.legacyEffect = legacyEffect;
        }
    }
}
