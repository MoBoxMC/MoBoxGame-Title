package org.moboxmc.MoBoxGame.Title.Menu;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.MapConfig;
import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Lib.Message.YamlMessageService;
import org.moboxmc.MoBoxGame.Menu.API.IconSpec;
import org.moboxmc.MoBoxGame.Menu.API.MenuAction;
import org.moboxmc.MoBoxGame.Menu.API.MenuCanvas;
import org.moboxmc.MoBoxGame.Menu.API.MenuClick;
import org.moboxmc.MoBoxGame.Menu.API.MenuContext;
import org.moboxmc.MoBoxGame.Menu.API.MenuProvider;
import org.moboxmc.MoBoxGame.Title.API.TitleOperationCode;
import org.moboxmc.MoBoxGame.Title.API.TitleOperationResult;
import org.moboxmc.MoBoxGame.Title.API.TitleView;
import org.moboxmc.MoBoxGame.Title.Config.TitlePermissions;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;
import org.moboxmc.MoBoxGame.Title.Model.PlayerTitleState;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * 头衔 MenuProvider 渲染、点击回调、关闭与无 Menu 降级测试。
 */
public class MenuTitleProviderTest {
    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    public void rendersTitlesUsingTitleConfigAndFixedCloseSlot() {
        Fixture fixture = fixture(8);
        MenuTitleProvider provider = new MenuTitleProvider(fixture.view);
        FakeContext context = new FakeContext(fixture.player,provider);
        FakeCanvas canvas = new FakeCanvas(54);

        provider.render(context,canvas);

        assertEquals(MenuTitleProvider.MENU_ID,provider.getMenuId());
        assertEquals(54,provider.getSize());
        assertEquals(TitlePermissions.USE,provider.getPermission());
        assertEquals(fixture.view.messages.get("menu.title"),provider.getTitle(context));
        assertEquals(MenuAction.Type.CLOSE,canvas.actions.get(49).getType());
        assertEquals("BARRIER",canvas.icons.get(49).getMaterial());
        assertTrue(findSlot(context,"vip") != 49);

        Map<?,?> slots = (Map<?,?>) context.getState().get("title_slots");
        assertEquals(8,slots.size());
        int selectedSlot = findSlot(context,"player");
        assertNotNull(canvas.actions.get(selectedSlot));
        assertEquals("EMERALD",canvas.icons.get(selectedSlot).getMaterial());
        assertEquals(0,canvas.icons.get(selectedSlot).getData());

        int unlockedSlot = findSlot(context,"vip");
        assertEquals(MenuAction.Type.CUSTOM,canvas.actions.get(unlockedSlot).getType());
        assertEquals("WOOL",canvas.icons.get(unlockedSlot).getMaterial());
        assertEquals(3,canvas.icons.get(unlockedSlot).getData());

        int lockedSlot = findSlot(context,"title_2");
        assertEquals("STAINED_GLASS_PANE",canvas.icons.get(lockedSlot).getMaterial());
        assertEquals(8,canvas.icons.get(lockedSlot).getData());
        assertFalse(canvas.icons.get(lockedSlot).getLore().isEmpty());
    }

    @Test
    public void clickCallbackUsesExistingTitleMessagesAndRefresh() {
        Fixture fixture = fixture(8);
        MenuTitleProvider provider = new MenuTitleProvider(fixture.view);
        FakeContext context = new FakeContext(fixture.player,provider);
        FakeCanvas canvas = new FakeCanvas(54);
        provider.render(context,canvas);
        int vipSlot = findSlot(context,"vip");
        int lockedSlot = findSlot(context,"title_2");

        fixture.view.nextResult = new TitleOperationResult(TitleOperationCode.SUCCESS,
                fixture.view.settings.getCatalog().getView("vip"));
        provider.onClick(context,new MenuClick(vipSlot,vipSlot,ClickType.LEFT,0));
        assertEquals("vip",fixture.view.lastSelected);
        assertEquals(1,context.refreshCount);
        assertTrue(fixture.messagesSent.get(fixture.messagesSent.size() - 1).contains("selected Vip"));

        fixture.view.nextResult = new TitleOperationResult(TitleOperationCode.LOCKED,
                fixture.view.settings.getCatalog().getView("title_2"));
        provider.onClick(context,new MenuClick(lockedSlot,lockedSlot,ClickType.LEFT,0));
        assertEquals(1,context.refreshCount);
        assertTrue(fixture.messagesSent.get(fixture.messagesSent.size() - 1).contains("locked"));

        int selectedCalls = fixture.view.setCalls.size();
        provider.onClick(context,new MenuClick(49,49,ClickType.LEFT,0));
        assertEquals(selectedCalls,fixture.view.setCalls.size());

        provider.onClose(context);
        assertFalse(context.getState().containsKey("title_slots"));
    }

    @Test
    public void largeTitleCatalogUsesPaginationWithoutOccupyingCloseSlot() {
        Fixture fixture = fixture(60);
        MenuTitleProvider provider = new MenuTitleProvider(fixture.view);
        FakeContext context = new FakeContext(fixture.player,provider);
        FakeCanvas firstPage = new FakeCanvas(54);

        provider.render(context,firstPage);

        assertEquals(1,context.getPage());
        assertEquals(2,context.getTotalPages());
        assertEquals(MenuAction.Type.CLOSE,firstPage.actions.get(49).getType());
        assertNull(firstPage.actions.get(48));
        assertNotNull(firstPage.icons.get(48));
        assertEquals(MenuAction.Type.CUSTOM,firstPage.actions.get(50).getType());
        Map<?,?> pageOneSlots = (Map<?,?>) context.getState().get("title_slots");
        assertFalse(pageOneSlots.containsKey(Integer.valueOf(48)));
        assertFalse(pageOneSlots.containsKey(Integer.valueOf(49)));
        assertFalse(pageOneSlots.containsKey(Integer.valueOf(50)));
        assertEquals(51,pageOneSlots.size());

        context.setPage(2);
        FakeCanvas secondPage = new FakeCanvas(54);
        provider.render(context,secondPage);
        assertEquals(MenuAction.Type.CUSTOM,secondPage.actions.get(48).getType());
        assertNull(secondPage.actions.get(50));
        assertEquals(MenuAction.Type.CLOSE,secondPage.actions.get(49).getType());
    }

    @Test
    public void missingMenuDegradesWithoutThrowingAndShutdownUnregisters() {
        Fixture fixture = fixture(8);
        TitleMenuService unavailable = new TitleMenuService(null,fixture.view,null);
        assertFalse(unavailable.isAvailable());
        assertFalse(unavailable.open(null));

        FakeHandle handle = new FakeHandle();
        TitleMenuService service = new TitleMenuService(null,fixture.view,handle);
        service.initialize();
        assertTrue(service.isAvailable());
        assertEquals(1,handle.registerCount);
        service.reload();
        assertEquals(1,handle.reloadCount);
        service.shutdown();
        assertEquals(1,handle.shutdownCount);
        assertFalse(service.isAvailable());
    }

    private int findSlot(FakeContext context,String titleId) {
        Map<?,?> slots = (Map<?,?>) context.getState().get("title_slots");
        for (Map.Entry<?,?> entry : slots.entrySet()) {
            if (titleId.equals(entry.getValue())) {
                return ((Integer) entry.getKey()).intValue();
            }
        }
        throw new AssertionError("未找到头衔槽位：" + titleId);
    }

    private Fixture fixture(int titleCount) {
        TitleSettings settings = settings(titleCount);
        MessageService messages = messages();
        List<String> sent = new ArrayList<String>();
        Player player = player(PLAYER_ID,sent);
        Set<String> unlocked = new LinkedHashSet<String>(Arrays.asList("player","vip"));
        PlayerTitleState state = PlayerTitleState.initial(PLAYER_ID,"Tester",settings.getCatalog())
                .withUnlocked(unlocked,settings.getCatalog(),1000L)
                .withSelected("player",2000L);
        FakeView view = new FakeView(settings,messages,state);
        return new Fixture(view,player,sent);
    }

    private TitleSettings settings(int titleCount) {
        Map<String,Object> titles = new LinkedHashMap<String,Object>();
        for (int i = 0; i < titleCount; i++) {
            String id = i == 0 ? "player" : (i == 1 ? "vip" : "title_" + i);
            Map<String,Object> title = map(
                    "display-name",i == 1 ? "Vip" : id,
                    "prefix","&a[" + id + "] ",
                    "color","&a",
                    "group","",
                    "permission","",
                    "priority",Integer.valueOf(100 - i),
                    "always-unlocked",Boolean.valueOf(i == 0),
                    "source","test",
                    "material",i == 1 ? "WOOL" : "PAPER",
                    "data",Integer.valueOf(i == 1 ? 3 : 0));
            titles.put(id,title);
        }
        return TitleSettings.load(new MapConfig(map(
                "config-version",Integer.valueOf(1),
                "menu",map(
                        "size",Integer.valueOf(54),
                        "close-slot",Integer.valueOf(49),
                        "close-material","BARRIER",
                        "close-data",Integer.valueOf(0),
                        "keep-title-material",Boolean.TRUE,
                        "unlocked-fallback-material","PAPER",
                        "unlocked-fallback-data",Integer.valueOf(0),
                        "locked-material","STAINED_GLASS_PANE",
                        "locked-data",Integer.valueOf(8),
                        "selected-material","EMERALD",
                        "selected-data",Integer.valueOf(0)),
                "titles",titles)));
    }

    private MessageService messages() {
        Map<String,Object> menu = map(
                "title","&8head-title",
                "lore",Arrays.<Object>asList("{status}","{name}","{requirement}"),
                "status-selected","selected",
                "status-unlocked","unlocked",
                "status-locked","locked",
                "action-unlocked","click",
                "action-locked","locked-action",
                "action-selected","current",
                "requirement-always","all",
                "requirement-group","group {group}",
                "requirement-permission","perm {permission}",
                "requirement-group-or-permission","group {group} / {permission}",
                "requirement-none","none",
                "selected","selected {name}",
                "already-selected","already {name}",
                "locked","locked {name}",
                "close-name","&cclose",
                "close-lore",Arrays.<Object>asList("close"),
                "previous-page","prev",
                "next-page","next",
                "page-lore",Arrays.<Object>asList("page {page}/{total_pages}"),
                "unavailable","menu unavailable");
        Map<String,Object> root = map("prefix","","menu",menu,
                "general",map("database-pending","pending"));
        return new YamlMessageService(new MapConfig(root));
    }

    private Player player(final UUID uuid,final List<String> sent) {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(),
                new Class<?>[]{Player.class},new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy,Method method,Object[] args) {
                        String name = method.getName();
                        if ("getUniqueId".equals(name)) {
                            return uuid;
                        }
                        if ("getName".equals(name)) {
                            return "Tester";
                        }
                        if ("sendMessage".equals(name) && args != null && args.length > 0
                                && args[0] instanceof String) {
                            sent.add((String) args[0]);
                            return null;
                        }
                        if ("hashCode".equals(name)) {
                            return Integer.valueOf(System.identityHashCode(proxy));
                        }
                        if ("equals".equals(name)) {
                            return Boolean.valueOf(proxy == args[0]);
                        }
                        if ("toString".equals(name)) {
                            return "FakePlayer";
                        }
                        Class<?> returnType = method.getReturnType();
                        if (returnType == boolean.class) {
                            return Boolean.FALSE;
                        }
                        if (returnType == int.class) {
                            return Integer.valueOf(0);
                        }
                        if (returnType == long.class) {
                            return Long.valueOf(0L);
                        }
                        return null;
                    }
                });
    }

    private Map<String,Object> map(Object... pairs) {
        Map<String,Object> result = new LinkedHashMap<String,Object>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            result.put(String.valueOf(pairs[i]),pairs[i + 1]);
        }
        return result;
    }

    private static final class Fixture {
        private final FakeView view;
        private final Player player;
        private final List<String> messagesSent;

        private Fixture(FakeView view,Player player,List<String> messagesSent) {
            this.view = view;
            this.player = player;
            this.messagesSent = messagesSent;
        }
    }

    private static final class FakeView implements TitleMenuView {
        private final TitleSettings settings;
        private final MessageService messages;
        private final PlayerTitleState state;
        private final List<String> setCalls = new ArrayList<String>();
        private TitleOperationResult nextResult;
        private String lastSelected;

        private FakeView(TitleSettings settings,MessageService messages,PlayerTitleState state) {
            this.settings = settings;
            this.messages = messages;
            this.state = state;
        }

        @Override
        public TitleSettings getSettings() {
            return settings;
        }

        @Override
        public MessageService getMessages() {
            return messages;
        }

        @Override
        public PlayerTitleState getState(UUID playerId) {
            return state;
        }

        @Override
        public TitleOperationResult setTitle(UUID playerId,String titleId) {
            setCalls.add(titleId);
            lastSelected = titleId;
            if (nextResult != null) {
                return nextResult;
            }
            TitleView view = settings.getCatalog().getView(titleId);
            return new TitleOperationResult(TitleOperationCode.ALREADY_SELECTED,view);
        }

        @Override
        public boolean isDatabaseAvailable() {
            return true;
        }
    }

    private static final class FakeContext implements MenuContext {
        private final Player player;
        private final MenuProvider provider;
        private final Map<String,Object> state = new LinkedHashMap<String,Object>();
        private int page = 1;
        private int totalPages = 1;
        private int refreshCount;

        private FakeContext(Player player,MenuProvider provider) {
            this.player = player;
            this.provider = provider;
        }

        @Override
        public Player getPlayer() {
            return player;
        }

        @Override
        public MenuProvider getProvider() {
            return provider;
        }

        @Override
        public Map<String,Object> getState() {
            return state;
        }

        @Override
        public <T> T getArgument(String key,Class<T> type,T defaultValue) {
            Object value = state.get(key);
            return type.isInstance(value) ? type.cast(value) : defaultValue;
        }

        @Override
        public String getString(String key,String defaultValue) {
            return getArgument(key,String.class,defaultValue);
        }

        @Override
        public int getPage() {
            return page;
        }

        @Override
        public int getTotalPages() {
            return totalPages;
        }

        @Override
        public void setPage(int page) {
            this.page = Math.max(1,page);
        }

        @Override
        public void setPage(int page,int totalPages) {
            this.page = Math.max(1,page);
            this.totalPages = Math.max(1,totalPages);
        }

        @Override
        public boolean hasParent() {
            return false;
        }

        @Override
        public String getParentMenuId() {
            return null;
        }

        @Override
        public String format(String text) {
            String result = text == null ? "" : text;
            result = result.replace("{player}",player.getName());
            result = result.replace("{menu_id}",provider.getMenuId());
            result = result.replace("{page}",String.valueOf(page));
            result = result.replace("{total_pages}",String.valueOf(totalPages));
            return result;
        }

        @Override
        public List<String> format(List<String> lines) {
            List<String> result = new ArrayList<String>();
            if (lines != null) {
                for (String line : lines) {
                    result.add(format(line));
                }
            }
            return result;
        }

        @Override
        public boolean refresh() {
            refreshCount++;
            return true;
        }

        @Override
        public boolean back() {
            return false;
        }

        @Override
        public void close() {
            //测试只关心 Provider 行为。
        }

        @Override
        public boolean isCurrent() {
            return true;
        }
    }

    private static final class FakeCanvas implements MenuCanvas {
        private final int size;
        private final Map<Integer,IconSpec> icons = new LinkedHashMap<Integer,IconSpec>();
        private final Map<Integer,MenuAction> actions = new LinkedHashMap<Integer,MenuAction>();

        private FakeCanvas(int size) {
            this.size = size;
        }

        @Override
        public int getSize() {
            return size;
        }

        @Override
        public void set(int slot,org.bukkit.inventory.ItemStack item) {
            icons.remove(Integer.valueOf(slot));
            actions.remove(Integer.valueOf(slot));
        }

        @Override
        public void set(int slot,IconSpec icon) {
            icons.put(Integer.valueOf(slot),icon);
            actions.remove(Integer.valueOf(slot));
        }

        @Override
        public void button(int slot,org.bukkit.inventory.ItemStack item,MenuAction action) {
            actions.put(Integer.valueOf(slot),action);
        }

        @Override
        public void button(int slot,IconSpec icon,MenuAction action) {
            icons.put(Integer.valueOf(slot),icon);
            actions.put(Integer.valueOf(slot),action);
        }

        @Override
        public void fill(org.bukkit.inventory.ItemStack item) {
            actions.clear();
        }

        @Override
        public void fill(IconSpec icon) {
            actions.clear();
        }

        @Override
        public void border(org.bukkit.inventory.ItemStack item) {
            actions.clear();
        }

        @Override
        public void border(IconSpec icon) {
            actions.clear();
        }

        @Override
        public void clear(int slot) {
            icons.remove(Integer.valueOf(slot));
            actions.remove(Integer.valueOf(slot));
        }
    }

    private static final class FakeHandle implements TitleMenuHandle {
        private boolean available;
        private int registerCount;
        private int reloadCount;
        private int shutdownCount;

        @Override
        public boolean register() {
            registerCount++;
            available = true;
            return true;
        }

        @Override
        public void reload() {
            reloadCount++;
        }

        @Override
        public void shutdown() {
            shutdownCount++;
            available = false;
        }

        @Override
        public boolean open(Player player) {
            return available;
        }

        @Override
        public boolean isAvailable() {
            return available;
        }
    }
}
