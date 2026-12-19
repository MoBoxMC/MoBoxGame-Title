package org.moboxmc.MoBoxGame.Title.Menu;

import org.bukkit.entity.Player;

/**
 * 菜单运行时句柄，隔离 Title 主类与 MoBoxGame-Menu 编译依赖。
 */
interface TitleMenuHandle {
    boolean register();

    void reload();

    void shutdown();

    boolean open(Player player);

    boolean isAvailable();
}
