package org.moboxmc.MoBoxGame.Title.Integration;

import org.bukkit.plugin.Plugin;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Title.Config.TitleCatalog;
import org.moboxmc.MoBoxGame.Title.Service.TitleUnlockMatcher;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * LuckPerms API 可选适配器。
 *
 * <p>通过 LuckPerms 插件 ClassLoader 反射调用公共 API，不把 LuckPerms 变成硬依赖。
 * 只读取玩家继承组和有效权限，不修改任何权限数据。</p>
 */
public final class LuckPermsHook {
    private final LibLogger logger;
    private final Object userManager;
    private final Method getUser;
    private final Method getInheritedGroups;
    private final Method getQueryOptions;
    private final Method getPrimaryGroup;
    private final Method getCachedData;
    private final Method getPermissionData;
    private final Method checkPermission;
    private final Method asBoolean;
    private final Method getGroupName;
    private final AtomicBoolean warned;

    private LuckPermsHook(LibLogger logger,Object userManager,Method getUser,
                          Method getInheritedGroups,Method getQueryOptions,Method getPrimaryGroup,
                          Method getCachedData,Method getPermissionData,Method checkPermission,
                          Method asBoolean,Method getGroupName) {
        this.logger = logger;
        this.userManager = userManager;
        this.getUser = getUser;
        this.getInheritedGroups = getInheritedGroups;
        this.getQueryOptions = getQueryOptions;
        this.getPrimaryGroup = getPrimaryGroup;
        this.getCachedData = getCachedData;
        this.getPermissionData = getPermissionData;
        this.checkPermission = checkPermission;
        this.asBoolean = asBoolean;
        this.getGroupName = getGroupName;
        this.warned = new AtomicBoolean(false);
    }

    public static LuckPermsHook create(Plugin luckPermsPlugin,LibLogger logger) {
        if (luckPermsPlugin == null || logger == null) {
            return null;
        }
        try {
            ClassLoader loader = luckPermsPlugin.getClass().getClassLoader();
            Class<?> providerClass = Class.forName("net.luckperms.api.LuckPermsProvider",true,loader);
            Object luckPerms = providerClass.getMethod("get").invoke(null);
            Class<?> luckPermsClass = Class.forName("net.luckperms.api.LuckPerms",true,loader);
            Object userManager = luckPermsClass.getMethod("getUserManager").invoke(luckPerms);
            Class<?> userManagerClass = Class.forName("net.luckperms.api.model.user.UserManager",true,loader);
            Method getUser = userManagerClass.getMethod("getUser",UUID.class);
            Class<?> userClass = Class.forName("net.luckperms.api.model.user.User",true,loader);
            Method getQueryOptions = userClass.getMethod("getQueryOptions");
            Class<?> queryOptionsClass = Class.forName("net.luckperms.api.query.QueryOptions",true,loader);
            Method getInheritedGroups = userClass.getMethod("getInheritedGroups",queryOptionsClass);
            Method getPrimaryGroup = userClass.getMethod("getPrimaryGroup");
            Method getCachedData = userClass.getMethod("getCachedData");
            Class<?> cachedDataClass = Class.forName("net.luckperms.api.cacheddata.CachedDataManager",true,loader);
            Method getPermissionData = cachedDataClass.getMethod("getPermissionData");
            Class<?> permissionDataClass = Class.forName("net.luckperms.api.cacheddata.CachedPermissionData",true,loader);
            Method checkPermission = permissionDataClass.getMethod("checkPermission",String.class);
            Class<?> tristateClass = Class.forName("net.luckperms.api.util.Tristate",true,loader);
            Method asBoolean = tristateClass.getMethod("asBoolean");
            Class<?> groupClass = Class.forName("net.luckperms.api.model.group.Group",true,loader);
            Method getGroupName = groupClass.getMethod("getName");
            return new LuckPermsHook(logger,userManager,getUser,getInheritedGroups,getQueryOptions,
                    getPrimaryGroup,getCachedData,getPermissionData,checkPermission,asBoolean,getGroupName);
        } catch (Exception e) {
            logger.warn("LuckPerms API 适配初始化失败，头衔将只使用缓存和默认解锁：" + e.getMessage());
            return null;
        }
    }

    public boolean isAvailable() {
        return userManager != null;
    }

    public UnlockResult resolve(UUID playerId,TitleCatalog catalog) {
        try {
            Object user = getUser.invoke(userManager,playerId);
            if (user == null) {
                return UnlockResult.unavailable("LuckPerms 用户尚未加载");
            }
            Object queryOptions = getQueryOptions.invoke(user);
            Object inherited = getInheritedGroups.invoke(user,queryOptions);
            final Set<String> groups = new LinkedHashSet<String>();
            if (inherited instanceof Collection) {
                for (Object group : (Collection<?>) inherited) {
                    if (group != null) {
                        Object name = getGroupName.invoke(group);
                        if (name != null) {
                            groups.add(String.valueOf(name));
                        }
                    }
                }
            }
            Object primary = getPrimaryGroup.invoke(user);
            if (primary != null) {
                groups.add(String.valueOf(primary));
            }
            final Object userCachedData = getCachedData.invoke(user);
            final Object permissionData = getPermissionData.invoke(userCachedData);
            Set<String> unlocked = TitleUnlockMatcher.match(catalog,groups,
                    new TitleUnlockMatcher.PermissionChecker() {
                        @Override
                        public boolean hasPermission(String permission) {
                            try {
                                Object value = checkPermission.invoke(permissionData,permission);
                                return value != null && Boolean.TRUE.equals(asBoolean.invoke(value));
                            } catch (Exception e) {
                                warnOnce("LuckPerms 权限节点读取失败：" + e.getMessage());
                                return false;
                            }
                        }
                    });
            return UnlockResult.available(unlocked);
        } catch (Exception e) {
            warnOnce("LuckPerms 头衔解锁状态读取失败：" + e.getMessage());
            return UnlockResult.unavailable(e.getMessage());
        }
    }

    private void warnOnce(String message) {
        if (warned.compareAndSet(false,true)) {
            logger.warn(message);
        }
    }

    /**
     * LuckPerms 读取结果。available=false 时调用方应保留现有缓存。
     */
    public static final class UnlockResult {
        private final boolean available;
        private final Set<String> unlockedIds;
        private final String reason;

        private UnlockResult(boolean available,Set<String> unlockedIds,String reason) {
            this.available = available;
            this.unlockedIds = unlockedIds;
            this.reason = reason == null ? "" : reason;
        }

        public static UnlockResult available(Set<String> unlockedIds) {
            return new UnlockResult(true,unlockedIds == null
                    ? new LinkedHashSet<String>() : unlockedIds,"");
        }

        public static UnlockResult unavailable(String reason) {
            return new UnlockResult(false,new LinkedHashSet<String>(),reason);
        }

        public boolean isAvailable() {
            return available;
        }

        public Set<String> getUnlockedIds() {
            return unlockedIds;
        }

        public String getReason() {
            return reason;
        }
    }
}