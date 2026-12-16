package org.moboxmc.MoBoxGame.Title.Menu;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.moboxmc.MoBoxGame.Lib.Message.ColorCode;
import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Title.API.TitleView;
import org.moboxmc.MoBoxGame.Title.Config.TitleDefinition;
import org.moboxmc.MoBoxGame.Title.Config.TitleMenuSettings;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;
import org.moboxmc.MoBoxGame.Title.Model.PlayerTitleState;
import org.moboxmc.MoBoxGame.Title.Service.TitleServiceImpl;
import org.moboxmc.MoBoxGame.Title.Util.MaterialUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 构建和打开头衔菜单。
 */
public final class TitleMenuService {
    private final TitleServiceImpl service;

    public TitleMenuService(TitleServiceImpl service) {
        if (service == null) {
            throw new IllegalArgumentException("头衔服务不能为空");
        }
        this.service = service;
    }

    public void open(Player player) {
        TitleSettings settings = service.getSettings();
        TitleMenuSettings menu = settings.getMenuSettings();
        Map<Integer,String> slots = new LinkedHashMap<Integer,String>();
        int slot = 0;
        for (TitleDefinition definition : settings.getCatalog().asList()) {
            while (slot == menu.getCloseSlot()) {
                slot++;
            }
            if (slot >= menu.getSize()) {
                break;
            }
            slots.put(Integer.valueOf(slot),definition.getId());
            slot++;
        }
        TitleMenuHolder holder = new TitleMenuHolder(slots);
        Inventory inventory = Bukkit.createInventory(holder,menu.getSize(),
                service.getMessages().get("menu.title"));
        holder.setInventory(inventory);
        PlayerTitleState state = service.getState(player.getUniqueId());
        for (Map.Entry<Integer,String> entry : slots.entrySet()) {
            inventory.setItem(entry.getKey().intValue(),buildTitleItem(state,entry.getValue(),menu));
        }
        inventory.setItem(menu.getCloseSlot(),buildCloseItem(menu));
        player.openInventory(inventory);
    }

    private ItemStack buildTitleItem(PlayerTitleState state,String titleId,TitleMenuSettings menu) {
        TitleSettings settings = service.getSettings();
        TitleDefinition definition = settings.getCatalog().getDefinition(titleId);
        MessageService messages = service.getMessages();
        boolean unlocked = state != null && state.getUnlockedIds().contains(titleId);
        boolean selected = state != null && titleId.equals(state.getSelectedTitleId());
        Material material;
        int data;
        if (selected) {
            data = menu.getSelectedData();
            material = MaterialUtil.resolve(menu.getSelectedMaterial(),Material.EMERALD,data);
        } else if (!unlocked) {
            data = menu.getLockedData();
            Material paneFallback = MaterialUtil.resolve("STAINED_GLASS_PANE",Material.PAPER,data);
            material = MaterialUtil.resolve(menu.getLockedMaterial(),paneFallback,data);
        } else if (menu.isKeepTitleMaterial()) {
            data = definition.getData();
            material = MaterialUtil.resolve(definition.getMaterial(),Material.PAPER,data);
        } else {
            data = menu.getUnlockedFallbackData();
            material = MaterialUtil.resolve(menu.getUnlockedFallbackMaterial(),Material.PAPER,data);
        }
        ItemStack item = new ItemStack(material,1,(short)data);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String name = ColorCode.translate(definition.getColor()) + definition.getDisplayName();
            if (selected) {
                name = "&a" + name;
            }
            meta.setDisplayName(ColorCode.translate(name));
            Map<String,Object> placeholders = new LinkedHashMap<String,Object>();
            placeholders.put("name",definition.getDisplayName());
            placeholders.put("title",definition.getDisplayName());
            placeholders.put("id",definition.getId());
            placeholders.put("status",statusText(messages,unlocked,selected));
            placeholders.put("color",definition.getColoredColor());
            placeholders.put("source",definition.getSource());
            placeholders.put("priority",definition.getPriority());
            placeholders.put("requirement",requirementText(messages,definition));
            placeholders.put("action",actionText(messages,unlocked,selected));
            meta.setLore(formatList(messages,messages.getList("menu.lore"),placeholders));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack buildCloseItem(TitleMenuSettings menu) {
        Material material = MaterialUtil.resolve(menu.getCloseMaterial(),Material.BARRIER,
                menu.getCloseData());
        ItemStack item = new ItemStack(material,1,(short)menu.getCloseData());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            MessageService messages = service.getMessages();
            meta.setDisplayName(messages.get("menu.close-name"));
            List<String> lore = new ArrayList<String>();
            for (String line : messages.getList("menu.close-lore")) {
                lore.add(line);
            }
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private String statusText(MessageService messages,boolean unlocked,boolean selected) {
        if (selected) {
            return messages.get("menu.status-selected");
        }
        return messages.get(unlocked ? "menu.status-unlocked" : "menu.status-locked");
    }

    private String actionText(MessageService messages,boolean unlocked,boolean selected) {
        if (selected) {
            return messages.get("menu.action-selected");
        }
        return messages.get(unlocked ? "menu.action-unlocked" : "menu.action-locked");
    }

    private String requirementText(MessageService messages,TitleDefinition definition) {
        if (definition.isAlwaysUnlocked()) {
            return messages.get("menu.requirement-always");
        }
        Map<String,Object> values = new LinkedHashMap<String,Object>();
        values.put("group",definition.getGroup());
        values.put("permission",definition.getPermission());
        if (definition.hasGroup() && definition.hasPermission()) {
            return messages.get("menu.requirement-group-or-permission",values);
        }
        if (definition.hasGroup()) {
            return messages.get("menu.requirement-group",values);
        }
        if (definition.hasPermission()) {
            return messages.get("menu.requirement-permission",values);
        }
        return messages.get("menu.requirement-none");
    }

    private List<String> formatList(MessageService messages,List<String> templates,
                                    Map<String,Object> placeholders) {
        List<String> result = new ArrayList<String>(templates.size());
        for (String template : templates) {
            String line = template == null ? "" : template;
            for (Map.Entry<String,Object> entry : placeholders.entrySet()) {
                line = line.replace("{" + entry.getKey() + "}",
                        entry.getValue() == null ? "" : String.valueOf(entry.getValue()));
            }
            result.add(ColorCode.translate(line));
        }
        return result;
    }
}
