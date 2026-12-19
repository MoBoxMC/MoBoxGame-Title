package org.moboxmc.MoBoxGame.Title.Menu;

import org.bukkit.entity.Player;
import org.moboxmc.MoBoxGame.Menu.API.MenuApi;
import org.moboxmc.MoBoxGame.Title.MoBoxGameTitle;

import java.util.Collections;

/**
 * MoBoxGame-Menu 的运行时适配器。仅在 Menu 插件存在时由反射加载。
 */
public final class MenuTitleAdapter implements TitleMenuHandle {
    private final MoBoxGameTitle plugin;
    private final TitleMenuView view;
    private final MenuApi menuApi;
    private MenuTitleProvider provider;
    private boolean registered;

    public MenuTitleAdapter(MoBoxGameTitle plugin,TitleMenuView view,MenuApi menuApi) {
        if (plugin == null || view == null || menuApi == null) {
            throw new IllegalArgumentException("菜单元依赖不能为空");
        }
        this.plugin = plugin;
        this.view = view;
        this.menuApi = menuApi;
    }

    @Override
    public boolean register() {
        try {
            if (registered && menuApi.isRegistered(MenuTitleProvider.MENU_ID)) {
                return true;
            }
            provider = new MenuTitleProvider(view);
            registered = menuApi.register(plugin,provider);
            return registered;
        } catch (Exception e) {
            warn("注册头衔菜单 Provider 失败：" + e.getMessage());
            registered = false;
            return false;
        }
    }

    @Override
    public void reload() {
        unregister();
        register();
    }

    @Override
    public void shutdown() {
        unregister();
        provider = null;
    }

    @Override
    public boolean open(Player player) {
        if (!isAvailable()) {
            return false;
        }
        try {
            return menuApi.open(player,MenuTitleProvider.MENU_ID,
                    Collections.<String,Object>emptyMap());
        } catch (Exception e) {
            warn("打开头衔菜单失败：" + e.getMessage());
            return false;
        }
    }

    @Override
    public boolean isAvailable() {
        try {
            return registered && menuApi.isRegistered(MenuTitleProvider.MENU_ID);
        } catch (Exception e) {
            return false;
        }
    }

    private void unregister() {
        if (registered) {
            try {
                menuApi.unregister(plugin,MenuTitleProvider.MENU_ID);
            } catch (Exception e) {
                warn("注销头衔菜单 Provider 失败：" + e.getMessage());
            }
            registered = false;
        }
    }

    private void warn(String message) {
        if (plugin.getLibLogger() != null) {
            plugin.getLibLogger().warn(message);
        } else {
            plugin.getLogger().warning(message);
        }
    }
}
