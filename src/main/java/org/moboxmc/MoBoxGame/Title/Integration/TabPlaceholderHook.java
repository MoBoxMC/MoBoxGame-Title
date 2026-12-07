package org.moboxmc.MoBoxGame.Title.Integration;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.ServicesManager;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Title.API.TitleView;
import org.moboxmc.MoBoxGame.Title.MoBoxGameTitle;
import org.moboxmc.MoBoxGame.Title.Service.TitleServiceImpl;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Locale;

/**
 * 向 MoBoxGame-Tab 的 TabPlaceholderProvider 注册头衔占位符。
 *
 * <p>使用动态代理，避免把 MoBoxGame-Tab 变成编译期或运行期硬依赖。</p>
 */
public final class TabPlaceholderHook {
    private static final String TAB_PLUGIN = "MoBoxGame-Tab";
    private static final String PROVIDER_CLASS =
            "org.moboxmc.MoBoxGame.Tab.API.TabPlaceholderProvider";
    private final MoBoxGameTitle plugin;
    private final LibLogger logger;
    private volatile Class<?> serviceClass;
    private volatile Object provider;

    public TabPlaceholderHook(MoBoxGameTitle plugin,LibLogger logger) {
        this.plugin = plugin;
        this.logger = logger;
    }

    public boolean register() {
        Plugin tab = Bukkit.getPluginManager().getPlugin(TAB_PLUGIN);
        if (tab == null || !tab.isEnabled()) {
            return false;
        }
        try {
            final Class<?> apiClass = Class.forName(PROVIDER_CLASS,true,tab.getClass().getClassLoader());
            Object proxy = Proxy.newProxyInstance(tab.getClass().getClassLoader(),
                    new Class<?>[]{apiClass},new InvocationHandler() {
                        @Override
                        public Object invoke(Object proxy,Method method,Object[] args) {
                            String name = method.getName();
                            if ("getApiVersion".equals(name)) {
                                return "1.0";
                            }
                            if ("resolve".equals(name)) {
                                Player player = args != null && args.length > 0
                                        && args[0] instanceof Player ? (Player) args[0] : null;
                                String key = args != null && args.length > 1
                                        ? String.valueOf(args[1]).toLowerCase(Locale.ROOT) : "";
                                return resolve(player,key);
                            }
                            if ("toString".equals(name)) {
                                return "MoBoxGameTitleTabProvider";
                            }
                            if ("hashCode".equals(name)) {
                                return Integer.valueOf(System.identityHashCode(proxy));
                            }
                            if ("equals".equals(name)) {
                                return Boolean.valueOf(proxy == args[0]);
                            }
                            return null;
                        }
                    });
            ServicesManager manager = Bukkit.getServicesManager();
            Method register = ServicesManager.class.getMethod("register",Class.class,Object.class,
                    Plugin.class,ServicePriority.class);
            register.invoke(manager,apiClass,proxy,plugin,ServicePriority.Normal);
            this.serviceClass = apiClass;
            this.provider = proxy;
            logger.info("已向 MoBoxGame-Tab 注册头衔占位符：title、title_colored");
            return true;
        } catch (Exception e) {
            logger.warn("MoBoxGame-Tab 头衔占位符注册失败：" + e.getMessage());
            stop();
            return false;
        }
    }

    private String resolve(Player player,String key) {
        TitleServiceImpl service = plugin.getTitleService();
        TitleView title = service.getCurrent(player == null ? null : player.getUniqueId());
        if (title == null) {
            return "";
        }
        if ("title".equals(key)) {
            return title.getDisplayName();
        }
        if ("title_colored".equals(key)) {
            return title.getColoredPrefix();
        }
        if ("title_id".equals(key)) {
            return title.getId();
        }
        if ("title_source".equals(key)) {
            return title.getSource();
        }
        if ("title_priority".equals(key)) {
            return String.valueOf(title.getPriority());
        }
        return null;
    }

    public void stop() {
        Class<?> currentClass = serviceClass;
        Object currentProvider = provider;
        serviceClass = null;
        provider = null;
        if (currentClass == null || currentProvider == null) {
            return;
        }
        try {
            Method unregister = ServicesManager.class.getMethod("unregister",Class.class,Object.class);
            unregister.invoke(Bukkit.getServicesManager(),currentClass,currentProvider);
        } catch (Exception ignored) {
            //Tab 已停服时服务管理器可能已经清理
        }
    }

    public boolean isRegistered() {
        return provider != null;
    }
}