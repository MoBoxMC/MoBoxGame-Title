package org.moboxmc.MoBoxGame.Title.Util;

import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Title.Config.ParticleColor;
import org.moboxmc.MoBoxGame.Title.Config.ParticleColorParser;
import org.moboxmc.MoBoxGame.Title.Config.ParticleDefinition;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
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
 * <p>优先反射调用新版 Particle / DustOptions / spawnParticle；1.8.8 回退到
 * Effect 与 World.Spigot#playEffect，彩色尘埃的仅自己模式使用 v1_8 NMS 数据包。</p>
 */
public final class ParticleRenderer {
    private static final ResolvedParticle INVALID = new ResolvedParticle(null,null);
    private static final Map<String,String[]> ALIASES = createAliases();
    private static final float HEAD_CLEARANCE = 0.15F;

    private final LibLogger logger;
    private final Map<String,ResolvedParticle> cache =
            new ConcurrentHashMap<String,ResolvedParticle>();
    private final Set<String> warnedOnce = Collections.newSetFromMap(
            new ConcurrentHashMap<String,Boolean>());
    private final Random random = new Random();
    private final Class<?> particleClass;
    private final Method particleValueOf;
    private final Method worldSpawnParticle;
    private final Method playerSpawnParticle;
    private final Method worldSpawnParticleData;
    private final Method playerSpawnParticleData;
    private final Method colorFromRgb;
    private final Constructor<?> dustOptionsConstructor;
    private final Method legacyWorldPlayEffect;
    private final Method legacyPlayerPlayEffect;
    private final LegacyPacketSupport legacyPacketSupport;

    public ParticleRenderer(LibLogger logger) {
        this.logger = logger;
        Class<?> foundParticle = null;
        Method foundValueOf = null;
        Method foundWorldSpawn = null;
        Method foundPlayerSpawn = null;
        Method foundWorldSpawnData = null;
        Method foundPlayerSpawnData = null;
        Method foundColorFromRgb = null;
        Constructor<?> foundDustOptions = null;
        try {
            foundParticle = Class.forName("org.bukkit.Particle");
            foundValueOf = foundParticle.getMethod("valueOf",String.class);
            foundWorldSpawn = findSpawnMethod(World.class,foundParticle,false,null);
            foundPlayerSpawn = findSpawnMethod(Player.class,foundParticle,false,null);
        } catch (Exception ignored) {
            foundParticle = null;
            foundValueOf = null;
            foundWorldSpawn = null;
            foundPlayerSpawn = null;
        }
        if (foundParticle != null) {
            try {
                Class<?> dustOptionsClass = findDustOptionsClass();
                Class<?> colorClass = Class.forName("org.bukkit.Color");
                if (dustOptionsClass != null) {
                    foundDustOptions = dustOptionsClass.getConstructor(colorClass,float.class);
                    foundColorFromRgb = colorClass.getMethod("fromRGB",int.class,int.class,int.class);
                    foundWorldSpawnData = findSpawnMethod(World.class,foundParticle,true,
                            dustOptionsClass);
                    foundPlayerSpawnData = findSpawnMethod(Player.class,foundParticle,true,
                            dustOptionsClass);
                }
            } catch (Exception ignored) {
                foundDustOptions = null;
                foundColorFromRgb = null;
                foundWorldSpawnData = null;
                foundPlayerSpawnData = null;
            }
        }
        this.particleClass = foundParticle;
        this.particleValueOf = foundValueOf;
        this.worldSpawnParticle = foundWorldSpawn;
        this.playerSpawnParticle = foundPlayerSpawn;
        this.worldSpawnParticleData = foundWorldSpawnData;
        this.playerSpawnParticleData = foundPlayerSpawnData;
        this.colorFromRgb = foundColorFromRgb;
        this.dustOptionsConstructor = foundDustOptions;
        this.legacyWorldPlayEffect = findLegacyWorldMethod();
        this.legacyPlayerPlayEffect = findLegacyPlayerMethod();
        this.legacyPacketSupport = LegacyPacketSupport.create();
    }

    public boolean render(Player player,ParticleDefinition definition) {
        if (player == null || definition == null || !player.isOnline()) {
            return false;
        }
        ResolvedParticle resolved = resolve(definition.getType());
        if (resolved == null) {
            return false;
        }
        Location center = buildCenter(player,definition);
        if (ParticleColorParser.isColorableType(definition.getType())) {
            if (definition.getColor() == null) {
                warnOnce("color-missing:" + normalize(definition.getType()),
                        "彩色粒子缺少有效颜色：" + definition.getType() + "，已跳过该头衔粒子");
                return false;
            }
            if (resolved.modernParticle != null) {
                return renderModernColor(player,definition,resolved,center);
            }
            if (resolved.legacyEffect != null) {
                return renderLegacyColor(player,definition,resolved,center);
            }
            return false;
        }
        try {
            if (resolved.modernParticle != null) {
                if (definition.isSelfOnly() && playerSpawnParticle != null) {
                    playerSpawnParticle.invoke(player,resolved.modernParticle,center,
                            definition.getCount(),definition.getSpread(),definition.getSpread(),
                            definition.getSpread(),definition.getSpeed());
                    return true;
                }
                if (worldSpawnParticle != null) {
                    worldSpawnParticle.invoke(player.getWorld(),resolved.modernParticle,center,
                            definition.getCount(),definition.getSpread(),definition.getSpread(),
                            definition.getSpread(),definition.getSpeed());
                    return true;
                }
                warnOnce("spawn-method:" + normalize(definition.getType()),
                        "当前服务端缺少可用的 spawnParticle 方法，已跳过粒子："
                                + definition.getType());
                return false;
            }
            if (resolved.legacyEffect == null) {
                return false;
            }
            if (definition.isSelfOnly() && legacyPlayerPlayEffect != null) {
                for (int i = 0; i < definition.getCount(); i++) {
                    Location point = withSpread(center,definition.getSpread());
                    legacyPlayerPlayEffect.invoke(player,point,resolved.legacyEffect,
                            Integer.valueOf(0));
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
            warnOnce("legacy-spawn:" + normalize(definition.getType()),
                    "当前 1.8 服务端缺少可用的粒子发送方法，已跳过粒子：" + definition.getType());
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

    private boolean renderModernColor(Player player,ParticleDefinition definition,
                                      ResolvedParticle resolved,Location center) {
        ParticleColor color = definition.getColor();
        if (colorFromRgb == null || dustOptionsConstructor == null
                || worldSpawnParticleData == null) {
            warnOnce("modern-dust-api",
                    "当前服务端缺少 Particle.DustOptions 反射接口，已跳过彩色尘埃粒子");
            return false;
        }
        Method target = definition.isSelfOnly() ? playerSpawnParticleData
                : worldSpawnParticleData;
        if (target == null) {
            warnOnce("modern-dust-target",
                    "当前服务端不支持该粒子接收方式，已跳过彩色尘埃粒子");
            return false;
        }
        try {
            Object bukkitColor = colorFromRgb.invoke(null,Integer.valueOf(color.getRed()),
                    Integer.valueOf(color.getGreen()),Integer.valueOf(color.getBlue()));
            Object dustOptions = dustOptionsConstructor.newInstance(bukkitColor,
                    Float.valueOf(1.0F));
            Object receiver = definition.isSelfOnly() ? player : player.getWorld();
            target.invoke(receiver,resolved.modernParticle,center,
                    Integer.valueOf(definition.getCount()),
                    Double.valueOf(definition.getSpread()),Double.valueOf(definition.getSpread()),
                    Double.valueOf(definition.getSpread()),Double.valueOf(definition.getSpeed()),
                    dustOptions);
            return true;
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            warnOnce("modern-dust-fail:" + color.toHex(),
                    "彩色尘埃粒子执行失败（" + cause.getMessage() + "），已跳过该效果");
            return false;
        } catch (Exception e) {
            warnOnce("modern-dust-fail:" + color.toHex(),
                    "彩色尘埃粒子执行失败（" + e.getMessage() + "），已跳过该效果");
            return false;
        }
    }

    private boolean renderLegacyColor(Player player,ParticleDefinition definition,
                                      ResolvedParticle resolved,Location center) {
        if (resolved.legacyEffect != Effect.COLOURED_DUST) {
            warnOnce("legacy-dust-effect:" + normalize(definition.getType()),
                    "当前 1.8 服务端无法将粒子类型映射为彩色尘埃，已跳过："
                            + definition.getType());
            return false;
        }
        ParticleColor color = definition.getColor();
        float red = color.getRed() / 255.0F;
        float green = color.getGreen() / 255.0F;
        float blue = color.getBlue() / 255.0F;
        if (definition.isSelfOnly()) {
            if (legacyPacketSupport == null) {
                warnOnce("legacy-nms-dust",
                        "当前 1.8 服务端不支持 NMS 彩色尘埃数据包，self-only 彩色粒子已跳过");
                return false;
            }
            try {
                for (int i = 0; i < definition.getCount(); i++) {
                    legacyPacketSupport.send(player,
                            withSpread(center,definition.getSpread()),red,green,blue);
                }
                return true;
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause() == null ? e : e.getCause();
                warnOnce("legacy-nms-fail",
                        "1.8 彩色尘埃数据包发送失败（" + cause.getMessage() + "），已跳过该效果");
                return false;
            } catch (Exception e) {
                warnOnce("legacy-nms-fail",
                        "1.8 彩色尘埃数据包发送失败（" + e.getMessage() + "），已跳过该效果");
                return false;
            }
        }
        if (legacyWorldPlayEffect == null) {
            warnOnce("legacy-world-dust",
                    "当前 1.8 服务端缺少 World.Spigot#playEffect，已跳过彩色尘埃粒子");
            return false;
        }
        try {
            //1.8 红石粒子通过 count=0、speed=1 以及 offsetX/Y/Z 承载 RGB 颜色。
            for (int i = 0; i < definition.getCount(); i++) {
                Location point = withSpread(center,definition.getSpread());
                legacyWorldPlayEffect.invoke(player.getWorld().spigot(),point,
                        resolved.legacyEffect,Integer.valueOf(0),Integer.valueOf(0),
                        Float.valueOf(red),Float.valueOf(green),Float.valueOf(blue),
                        Float.valueOf(1.0F),Integer.valueOf(0),Integer.valueOf(32));
            }
            return true;
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            warnOnce("legacy-world-dust-fail",
                    "1.8 彩色尘埃粒子执行失败（" + cause.getMessage() + "），已跳过该效果");
            return false;
        } catch (Exception e) {
            warnOnce("legacy-world-dust-fail",
                    "1.8 彩色尘埃粒子执行失败（" + e.getMessage() + "），已跳过该效果");
            return false;
        }
    }

    private Location buildCenter(Player player,ParticleDefinition definition) {
        Location center = player.getLocation().clone();
        double y = resolveY(center.getY(),player.getEyeLocation().getY(),
                definition.getYOffset(),definition.isHeadLocation());
        center.setY(y);
        return center;
    }

    static double resolveY(double feetY,double eyeY,double yOffset,boolean headLocation) {
        double y = feetY + yOffset;
        if (headLocation) {
            return Math.max(y,eyeY + HEAD_CLEARANCE);
        }
        return y;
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
        if (resolved == null && particleClass == null) {
            Effect effect = legacyEffectFor(configuredType);
            if (effect != null) {
                resolved = new ResolvedParticle(null,effect);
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

    static Effect legacyEffectFor(String configuredType) {
        String normalized = normalize(configuredType);
        if (normalized.isEmpty()) {
            return null;
        }
        for (String candidate : candidates(normalized)) {
            try {
                Effect effect = Effect.valueOf(candidate);
                if (effect != null && effect.getType() == Effect.Type.PARTICLE) {
                    return effect;
                }
            } catch (Exception ignored) {
                //继续尝试兼容别名
            }
        }
        return null;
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

    private void warnOnce(String key,String message) {
        if (warnedOnce.add(key)) {
            warn(message);
        }
    }

    private void warn(String message) {
        if (logger != null) {
            logger.warn(message);
        }
    }

    private static Method findSpawnMethod(Class<?> owner,Class<?> particleClass,
                                          boolean withData,Class<?> dataClass) {
        int expectedParameters = withData ? 8 : 7;
        for (Method method : owner.getMethods()) {
            if (!"spawnParticle".equals(method.getName())) {
                continue;
            }
            Class<?>[] parameters = method.getParameterTypes();
            if (parameters.length != expectedParameters) {
                continue;
            }
            if (parameters[0] != particleClass || parameters[1] != Location.class
                    || parameters[2] != int.class) {
                continue;
            }
            if (parameters[3] != double.class || parameters[4] != double.class
                    || parameters[5] != double.class || parameters[6] != double.class) {
                continue;
            }
            if (withData && (dataClass == null
                    || !parameters[7].isAssignableFrom(dataClass))) {
                continue;
            }
            return method;
        }
        return null;
    }

    private static Class<?> findDustOptionsClass() {
        String[] candidates = {
                "org.bukkit.Particle$DustOptions",
                "org.bukkit.inventory.meta.DustOptions"
        };
        for (String candidate : candidates) {
            try {
                return Class.forName(candidate);
            } catch (Exception ignored) {
                //尝试兼容其他版本命名
            }
        }
        return null;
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
        add(aliases,"COLOURED_DUST","DUST","REDSTONE");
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

    private static final class LegacyPacketSupport {
        private final Method getHandle;
        private final Field playerConnectionField;
        private final Method sendPacket;
        private final Constructor<?> packetConstructor;
        private final Object redstoneParticle;

        private LegacyPacketSupport(Method getHandle,Field playerConnectionField,Method sendPacket,
                                    Constructor<?> packetConstructor,Object redstoneParticle) {
            this.getHandle = getHandle;
            this.playerConnectionField = playerConnectionField;
            this.sendPacket = sendPacket;
            this.packetConstructor = packetConstructor;
            this.redstoneParticle = redstoneParticle;
        }

        private static LegacyPacketSupport create() {
            try {
                if (Bukkit.getServer() == null) {
                    return null;
                }
                String serverPackage = Bukkit.getServer().getClass().getPackage().getName();
                int separator = serverPackage.lastIndexOf('.');
                if (separator < 0) {
                    return null;
                }
                String version = serverPackage.substring(separator + 1);
                if (!version.startsWith("v1_8_")) {
                    return null;
                }
                String nmsPackage = "net.minecraft.server." + version;
                Class<?> enumParticle = Class.forName(nmsPackage + ".EnumParticle");
                Object redstone = enumParticle.getField("REDSTONE").get(null);
                Class<?> packetClass = Class.forName(nmsPackage
                        + ".PacketPlayOutWorldParticles");
                Constructor<?> constructor = packetClass.getConstructor(enumParticle,
                        boolean.class,float.class,float.class,float.class,float.class,
                        float.class,float.class,float.class,int.class,int[].class);
                Class<?> packetInterface = Class.forName(nmsPackage + ".Packet");
                Class<?> connectionClass = Class.forName(nmsPackage + ".PlayerConnection");
                Method send = connectionClass.getMethod("sendPacket",packetInterface);
                Field connectionField = Class.forName(nmsPackage + ".EntityPlayer")
                        .getField("playerConnection");
                Method handle = Class.forName(serverPackage + ".entity.CraftPlayer")
                        .getMethod("getHandle");
                return new LegacyPacketSupport(handle,connectionField,send,constructor,redstone);
            } catch (Exception ignored) {
                return null;
            }
        }

        private void send(Player player,Location location,float red,float green,float blue)
                throws Exception {
            Object handle = getHandle.invoke(player);
            Object connection = playerConnectionField.get(handle);
            Object packet = packetConstructor.newInstance(redstoneParticle,Boolean.TRUE,
                    Float.valueOf((float) location.getX()),
                    Float.valueOf((float) location.getY()),
                    Float.valueOf((float) location.getZ()),
                    Float.valueOf(red),Float.valueOf(green),Float.valueOf(blue),
                    Float.valueOf(1.0F),Integer.valueOf(0),new int[0]);
            sendPacket.invoke(connection,packet);
        }
    }
}
