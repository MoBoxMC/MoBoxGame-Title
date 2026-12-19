package org.moboxmc.MoBoxGame.Title.Menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Menu.API.IconSpec;
import org.moboxmc.MoBoxGame.Menu.API.MenuAction;
import org.moboxmc.MoBoxGame.Menu.API.MenuActionHandler;
import org.moboxmc.MoBoxGame.Menu.API.MenuCanvas;
import org.moboxmc.MoBoxGame.Menu.API.MenuClick;
import org.moboxmc.MoBoxGame.Menu.API.MenuContext;
import org.moboxmc.MoBoxGame.Menu.API.MenuProvider;
import org.moboxmc.MoBoxGame.Menu.API.Pagination;
import org.moboxmc.MoBoxGame.Title.API.TitleOperationCode;
import org.moboxmc.MoBoxGame.Title.API.TitleOperationResult;
import org.moboxmc.MoBoxGame.Title.API.TitleView;
import org.moboxmc.MoBoxGame.Title.Config.TitleDefinition;
import org.moboxmc.MoBoxGame.Title.Config.TitleMenuSettings;
import org.moboxmc.MoBoxGame.Title.Config.TitlePermissions;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;
import org.moboxmc.MoBoxGame.Title.Model.PlayerTitleState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * MoBoxGame-Menu 的头衔 Provider。
 *
 * <p>Title 只提供业务图标规格、lore、权限和点击结果；Inventory、材质 data、
 * 点击/拖拽/数字键保护、会话和关闭后的清理全部由 Menu 插件统一处理。</p>
 */
public final class MenuTitleProvider implements MenuProvider {
    public static final String MENU_ID = "moboxgame.title";
    private static final String SLOT_STATE = "title_slots";
    private static final MenuAction TITLE_CLICK_ACTION = MenuAction.custom(new MenuActionHandler() {
        @Override
        public void handle(MenuContext context, MenuClick click) {
            //点击业务处理在 MenuTitleProvider#onClick 中完成。
        }
    });
    private static final Set<String> LEGACY_MATERIALS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("WOOL","STAINED_GLASS_PANE","CARPET",
                    "STAINED_CLAY","SKULL_ITEM","THIN_GLASS","GRASS")));
    private final TitleMenuView view;

    public MenuTitleProvider(TitleMenuView view) {
        if (view == null) {
            throw new IllegalArgumentException("头衔菜单数据源不能为空");
        }
        this.view = view;
    }

    @Override
    public String getMenuId() {
        return MENU_ID;
    }

    @Override
    public int getSize() {
        return view.getSettings().getMenuSettings().getSize();
    }

    @Override
    public String getTitle(MenuContext context) {
        return view.getMessages().get("menu.title");
    }

    @Override
    public String getPermission() {
        return TitlePermissions.USE;
    }

    @Override
    public void render(MenuContext context, MenuCanvas canvas) {
        TitleSettings settings = view.getSettings();
        TitleMenuSettings menu = settings.getMenuSettings();
        MessageService messages = view.getMessages();
        int closeSlot = normalizeCloseSlot(menu);
        List<TitleDefinition> definitions = settings.getCatalog().asList();
        List<Integer> allSlots = new ArrayList<Integer>();
        for (int slot = 0; slot < menu.getSize(); slot++) {
            if (slot != closeSlot) {
                allSlots.add(Integer.valueOf(slot));
            }
        }
        boolean pagination = definitions.size() > allSlots.size();
        int previousSlot = -1;
        int nextSlot = -1;
        if (pagination) {
            Set<Integer> used = new HashSet<Integer>();
            used.add(Integer.valueOf(closeSlot));
            previousSlot = pickControlSlot(closeSlot - 1,menu.getSize(),closeSlot,used);
            used.add(Integer.valueOf(previousSlot));
            nextSlot = pickControlSlot(closeSlot + 1,menu.getSize(),closeSlot,used);
        }
        List<Integer> contentSlots = new ArrayList<Integer>();
        for (Integer slot : allSlots) {
            if (slot.intValue() != previousSlot && slot.intValue() != nextSlot) {
                contentSlots.add(slot);
            }
        }
        int[] slots = new int[contentSlots.size()];
        for (int i = 0; i < contentSlots.size(); i++) {
            slots[i] = contentSlots.get(i).intValue();
        }
        final Map<Integer,String> titleSlots = new LinkedHashMap<Integer,String>();
        context.getState().put(SLOT_STATE,titleSlots);
        final PlayerTitleState state = view.getState(context.getPlayer().getUniqueId());
        final TitleMenuSettings currentMenu = menu;
        final MessageService currentMessages = messages;
        Pagination.render(context,canvas,definitions,slots.length,slots,
                new Pagination.ItemRenderer<TitleDefinition>() {
                    @Override
                    public void render(MenuContext currentContext,MenuCanvas currentCanvas,
                                       int slot,TitleDefinition definition,int absoluteIndex) {
                        titleSlots.put(Integer.valueOf(slot),definition.getId());
                        currentCanvas.button(slot,buildTitleIcon(state,definition,
                                currentMenu,currentMessages),TITLE_CLICK_ACTION);
                    }
                },previousSlot,
                pagination ? buildPageIcon(currentMessages,"menu.previous-page") : null,
                nextSlot,pagination ? buildPageIcon(currentMessages,"menu.next-page") : null);
        canvas.button(closeSlot,buildCloseIcon(menu,messages),MenuAction.close());
    }

    @Override
    @SuppressWarnings("unchecked")
    public void onClick(MenuContext context,MenuClick click) {
        Object raw = context.getState().get(SLOT_STATE);
        if (!(raw instanceof Map)) {
            return;
        }
        Object value = ((Map<?,?>) raw).get(Integer.valueOf(click.getTopSlot()));
        if (!(value instanceof String)) {
            return;
        }
        String titleId = (String) value;
        Player player = context.getPlayer();
        TitleOperationResult result = view.setTitle(player.getUniqueId(),titleId);
        MessageService messages = view.getMessages();
        Map<String,Object> placeholders = new LinkedHashMap<String,Object>();
        TitleView title = result.getTitle();
        placeholders.put("title",title == null ? titleId : title.getColoredPrefix());
        placeholders.put("name",title == null ? titleId : title.getDisplayName());
        if (result.getCode() == TitleOperationCode.SUCCESS) {
            player.sendMessage(messages.prefix() + messages.get("menu.selected",placeholders));
            if (!view.isDatabaseAvailable()) {
                player.sendMessage(messages.prefix() + messages.get("general.database-pending"));
            }
            context.refresh();
        } else if (result.getCode() == TitleOperationCode.ALREADY_SELECTED) {
            player.sendMessage(messages.prefix() + messages.get("menu.already-selected",placeholders));
        } else if (result.getCode() == TitleOperationCode.LOCKED) {
            player.sendMessage(messages.prefix() + messages.get("menu.locked",placeholders));
        }
    }

    @Override
    public void onClose(MenuContext context) {
        context.getState().remove(SLOT_STATE);
    }

    private IconSpec buildTitleIcon(PlayerTitleState state,TitleDefinition definition,
                                    TitleMenuSettings menu,MessageService messages) {
        boolean unlocked = state != null && state.getUnlockedIds().contains(definition.getId());
        boolean selected = state != null && definition.getId().equals(state.getSelectedTitleId());
        String material;
        int data;
        if (selected) {
            data = menu.getSelectedData();
            material = materialName(menu.getSelectedMaterial(),"EMERALD");
        } else if (!unlocked) {
            data = menu.getLockedData();
            material = materialName(menu.getLockedMaterial(),"STAINED_GLASS_PANE");
        } else if (menu.isKeepTitleMaterial()) {
            data = definition.getData();
            material = materialName(definition.getMaterial(),"PAPER");
        } else {
            data = menu.getUnlockedFallbackData();
            material = materialName(menu.getUnlockedFallbackMaterial(),"PAPER");
        }
        String name = definition.getColor() + definition.getDisplayName();
        if (selected) {
            name = "&a" + name;
        }
        Map<String,Object> placeholders = new LinkedHashMap<String,Object>();
        placeholders.put("name",definition.getDisplayName());
        placeholders.put("title",definition.getDisplayName());
        placeholders.put("id",definition.getId());
        placeholders.put("status",statusText(messages,unlocked,selected));
        placeholders.put("color",definition.getColoredColor());
        placeholders.put("source",definition.getSource());
        placeholders.put("priority",Integer.valueOf(definition.getPriority()));
        placeholders.put("requirement",requirementText(messages,definition));
        placeholders.put("action",actionText(messages,unlocked,selected));
        return IconSpec.builder(material).data(data).name(name)
                .lore(formatList(messages.getList("menu.lore"),placeholders)).build();
    }

    private IconSpec buildCloseIcon(TitleMenuSettings menu,MessageService messages) {
        return IconSpec.builder(materialName(menu.getCloseMaterial(),"BARRIER"))
                .data(menu.getCloseData()).name(messages.get("menu.close-name"))
                .lore(messages.getList("menu.close-lore")).build();
    }

    private IconSpec buildPageIcon(MessageService messages,String nameKey) {
        return IconSpec.builder("ARROW").name(messages.get(nameKey))
                .lore(messages.getList("menu.page-lore")).build();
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

    private List<String> formatList(List<String> templates,Map<String,Object> placeholders) {
        List<String> result = new ArrayList<String>(templates.size());
        for (String template : templates) {
            String line = template == null ? "" : template;
            for (Map.Entry<String,Object> entry : placeholders.entrySet()) {
                line = line.replace("{" + entry.getKey() + "}",
                        entry.getValue() == null ? "" : String.valueOf(entry.getValue()));
            }
            result.add(line);
        }
        return result;
    }

    private int normalizeCloseSlot(TitleMenuSettings menu) {
        return Math.max(0,Math.min(menu.getSize() - 1,menu.getCloseSlot()));
    }

    private int pickControlSlot(int preferred,int size,int closeSlot,Set<Integer> used) {
        if (preferred >= 0 && preferred < size && preferred != closeSlot
                && !used.contains(Integer.valueOf(preferred))) {
            return preferred;
        }
        for (int offset = 1; offset < size; offset++) {
            int before = closeSlot - offset;
            if (before >= 0 && !used.contains(Integer.valueOf(before))) {
                return before;
            }
            int after = closeSlot + offset;
            if (after < size && !used.contains(Integer.valueOf(after))) {
                return after;
            }
        }
        return -1;
    }

    private String materialName(String configured,String fallback) {
        String value = configured == null ? "" : configured.trim();
        if (value.isEmpty()) {
            return fallback;
        }
        Material material = Material.matchMaterial(value);
        if (material != null) {
            return value;
        }
        return LEGACY_MATERIALS.contains(value.toUpperCase(Locale.ROOT)) ? value : fallback;
    }
}
