package org.moboxmc.MoBoxGame.Title.Menu;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Title.MoBoxGameTitle;

import java.lang.reflect.Constructor;

/**
 * 头衔菜单门面。
 *
 * <p>本类不直接引用 MoBoxGame-Menu 类型，确保 Menu 缺失时 Title 仍能启动并提供
 * 头衔命令/API；菜单能力通过反射加载 {@link MenuTitleAdapter}。</p>
 */
public final class TitleMenuService {
    private static final String MENU_API_CLASS = "org.moboxmc.MoBoxGame.Menu.API.MenuApi";
    private static final String MENU_ADAPTER_CLASS =
            "org.moboxmc.MoBoxGame.Title.Menu.MenuTitleAdapter";

    private final MoBoxGameTitle plugin;
    private final TitleMenuView view;
    private final boolean injectedHandle;
    private TitleMenuHandle handle;
    private boolean warnedUnavailable;

    public TitleMenuService(MoBoxGameTitle plugin,TitleMenuView view) {
        if (view == null) {
            throw new IllegalArgumentException("头衔菜单数据源不能为空");
        }
        this.plugin = plugin;
        this.view = view;
        this.injectedHandle = false;
    }

    TitleMenuService(MoBoxGameTitle plugin,TitleMenuView view,TitleMenuHandle handle) {
        if (view == null) {
            throw new IllegalArgumentException("头衔菜单数据源不能为空");
        }
        this.plugin = plugin;
        this.view = view;
        this.handle = handle;
        this.injectedHandle = true;
    }

    public synchronized void initialize() {
        if (injectedHandle) {
            if (handle != null && !handle.register()) {
                warn("MoBoxGame-Title 头衔菜单 Provider 注册失败，菜单功能已禁用");
                handle = null;
            }
            return;
        }
        if (handle != null && handle.isAvailable()) {
            return;
        }
        handle = loadHandle();
        if (handle != null && !handle.register()) {
            warn("MoBoxGame-Title 头衔菜单 Provider 注册失败，菜单功能已禁用");
            handle = null;
        }
    }

    /**
     * 重新注册 Provider。Menu 注销会关闭对应会话，避免旧配置残留。
     */
    public synchronized void reload() {
        if (injectedHandle) {
            if (handle != null) {
                handle.reload();
            }
            return;
        }
        if (handle != null) {
            handle.shutdown();
            handle = null;
        }
        initialize();
    }

    public synchronized void shutdown() {
        if (handle != null) {
            handle.shutdown();
            handle = null;
        }
    }

    public boolean isAvailable() {
        return handle != null && handle.isAvailable();
    }

    public boolean open(Player player) {
        TitleMenuHandle current = handle;
        if (current == null || !current.isAvailable()) {
            warnUnavailable();
            if (player != null && plugin != null) {
                plugin.send(player,"menu.unavailable");
            }
            return false;
        }
        return current.open(player);
    }

    private TitleMenuHandle loadHandle() {
        try {
            Plugin menuPlugin = Bukkit.getPluginManager().getPlugin("MoBoxGame-Menu");
            if (menuPlugin == null || !menuPlugin.isEnabled()) {
                warn("MoBoxGame-Menu 未安装或未启用，头衔菜单功能已禁用；头衔命令/API 仍可使用");
                return null;
            }
            Class<?> apiClass = Class.forName(MENU_API_CLASS,true,
                    menuPlugin.getClass().getClassLoader());
            Object menuApi = Bukkit.getServicesManager().load(apiClass);
            if (menuApi == null) {
                warn("MoBoxGame-Menu 未安装或未启用，头衔菜单功能已禁用；头衔命令/API 仍可使用");
                return null;
            }
            Class<?> adapterClass = Class.forName(MENU_ADAPTER_CLASS);
            Constructor<?> constructor = adapterClass.getConstructor(
                    MoBoxGameTitle.class,TitleMenuView.class,apiClass);
            Object adapter = constructor.newInstance(plugin,view,menuApi);
            return adapter instanceof TitleMenuHandle ? (TitleMenuHandle) adapter : null;
        } catch (ClassNotFoundException e) {
            warn("未找到 MoBoxGame-Menu API，头衔菜单功能已禁用；头衔命令/API 仍可使用");
            return null;
        } catch (Exception e) {
            error("MoBoxGame-Menu 适配初始化失败，头衔菜单功能已禁用",e);
            return null;
        }
    }

    private void warnUnavailable() {
        if (warnedUnavailable) {
            return;
        }
        warnedUnavailable = true;
        warn("玩家请求打开头衔菜单，但 MoBoxGame-Menu 不可用；已返回提示并保持头衔 API 可用");
    }

    private void warn(String message) {
        LibLogger logger = plugin == null ? null : plugin.getLibLogger();
        if (logger != null) {
            logger.warn(message);
        } else if (plugin != null) {
            plugin.getLogger().warning(message);
        }
    }

    private void error(String message,Throwable throwable) {
        LibLogger logger = plugin == null ? null : plugin.getLibLogger();
        if (logger != null) {
            logger.error(message,throwable);
        } else if (plugin != null) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE,message,throwable);
        }
    }
}
