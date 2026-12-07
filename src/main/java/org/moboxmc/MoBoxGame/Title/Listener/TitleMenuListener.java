package org.moboxmc.MoBoxGame.Title.Listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Title.API.TitleOperationCode;
import org.moboxmc.MoBoxGame.Title.API.TitleOperationResult;
import org.moboxmc.MoBoxGame.Title.API.TitleView;
import org.moboxmc.MoBoxGame.Title.Menu.TitleMenuHolder;
import org.moboxmc.MoBoxGame.Title.Menu.TitleMenuService;
import org.moboxmc.MoBoxGame.Title.Service.TitleServiceImpl;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 头衔菜单点击处理。
 */
public final class TitleMenuListener implements Listener {
    private final TitleServiceImpl service;
    private final TitleMenuService menuService;

    public TitleMenuListener(TitleServiceImpl service,TitleMenuService menuService) {
        this.service = service;
        this.menuService = menuService;
    }

    @EventHandler(priority = EventPriority.HIGHEST,ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        Inventory inventory = event.getInventory();
        if (!(inventory.getHolder() instanceof TitleMenuHolder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getWhoClicked();
        TitleMenuHolder holder = (TitleMenuHolder) inventory.getHolder();
        if (event.getRawSlot() == service.getSettings().getMenuSettings().getCloseSlot()) {
            player.closeInventory();
            return;
        }
        String titleId = holder.getTitleId(event.getRawSlot());
        if (titleId == null) {
            return;
        }
        TitleOperationResult result = service.setTitle(player.getUniqueId(),titleId);
        MessageService messages = service.getMessages();
        Map<String,Object> placeholders = new LinkedHashMap<String,Object>();
        TitleView view = result.getTitle();
        placeholders.put("title",view == null ? titleId : view.getColoredPrefix());
        placeholders.put("name",view == null ? titleId : view.getDisplayName());
        if (result.getCode() == TitleOperationCode.SUCCESS) {
            player.sendMessage(messages.prefix() + messages.get("menu.selected",placeholders));
            if (!service.isDatabaseAvailable()) {
                player.sendMessage(messages.prefix() + messages.get("general.database-pending"));
            }
            menuService.open(player);
        } else if (result.getCode() == TitleOperationCode.ALREADY_SELECTED) {
            player.sendMessage(messages.prefix() + messages.get("menu.already-selected",placeholders));
        } else if (result.getCode() == TitleOperationCode.LOCKED) {
            player.sendMessage(messages.prefix() + messages.get("menu.locked",placeholders));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST,ignoreCancelled = false)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof TitleMenuHolder) {
            event.setCancelled(true);
        }
    }
}