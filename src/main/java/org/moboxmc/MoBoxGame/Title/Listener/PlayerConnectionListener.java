package org.moboxmc.MoBoxGame.Title.Listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.moboxmc.MoBoxGame.Title.MoBoxGameTitle;

/**
 * 玩家加入时恢复头衔，退出时异步保存并安排缓存清理。
 */
public final class PlayerConnectionListener implements Listener {
    private final MoBoxGameTitle plugin;

    public PlayerConnectionListener(MoBoxGameTitle plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.getTitleService().onJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.getTitleService().onQuit(event.getPlayer());
    }
}