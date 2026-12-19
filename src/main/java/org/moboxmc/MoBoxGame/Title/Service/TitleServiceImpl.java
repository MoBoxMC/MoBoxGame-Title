package org.moboxmc.MoBoxGame.Title.Service;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Title.API.TitleApi;
import org.moboxmc.MoBoxGame.Title.API.TitleOperationCode;
import org.moboxmc.MoBoxGame.Title.API.TitleOperationResult;
import org.moboxmc.MoBoxGame.Title.API.TitleView;
import org.moboxmc.MoBoxGame.Title.Config.TitleCatalog;
import org.moboxmc.MoBoxGame.Title.Config.TitleDefinition;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;
import org.moboxmc.MoBoxGame.Title.Database.Database;
import org.moboxmc.MoBoxGame.Title.Database.StoredSelection;
import org.moboxmc.MoBoxGame.Title.Database.TitleRepository;
import org.moboxmc.MoBoxGame.Title.Integration.LuckPermsHook;
import org.moboxmc.MoBoxGame.Title.MoBoxGameTitle;
import org.moboxmc.MoBoxGame.Title.Menu.TitleMenuView;
import org.moboxmc.MoBoxGame.Title.Model.PlayerTitleState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 头衔缓存、解锁、选择与展示的唯一服务实现。
 */
public final class TitleServiceImpl implements TitleApi, TitleMenuView {
    private final MoBoxGameTitle plugin;
    private final Database database;
    private final TitleRepository repository;
    private final LuckPermsHook luckPerms;
    private final TitleEffectService effectService;
    private final ConcurrentHashMap<UUID,PlayerTitleState> states;
    private final ConcurrentHashMap<UUID,String> appliedDisplayNames;
    private final Set<UUID> inFlight;
    private final ScheduledExecutorService executor;
    private final AtomicBoolean shuttingDown;
    private volatile TitleSettings settings;
    private volatile MessageService messages;
    private ScheduledFuture<?> databaseRetryTask;
    private ScheduledFuture<?> dirtyFlushTask;
    private BukkitTask onlineRefreshTask;

    public TitleServiceImpl(MoBoxGameTitle plugin,TitleSettings settings,MessageService messages,
                            Database database,TitleRepository repository,LuckPermsHook luckPerms) {
        if (plugin == null || settings == null || messages == null || database == null || repository == null) {
            throw new IllegalArgumentException("头衔服务依赖不能为空");
        }
        this.plugin = plugin;
        this.settings = settings;
        this.messages = messages;
        this.database = database;
        this.repository = repository;
        this.luckPerms = luckPerms;
        this.effectService = new TitleEffectService(plugin,this,settings);
        this.states = new ConcurrentHashMap<UUID,PlayerTitleState>();
        this.appliedDisplayNames = new ConcurrentHashMap<UUID,String>();
        this.inFlight = Collections.newSetFromMap(new ConcurrentHashMap<UUID,Boolean>());
        this.executor = Executors.newScheduledThreadPool(2,new TitleThreadFactory());
        this.shuttingDown = new AtomicBoolean(false);
    }

    public void start() {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                if (!database.isAvailable()) {
                    database.initialize();
                }
                flushDirty();
            }
        });
        scheduleRuntimeTasks();
        effectService.start();
    }

    public synchronized void reload(TitleSettings newSettings,MessageService newMessages) {
        this.settings = newSettings;
        this.messages = newMessages;
        cancelRuntimeTasks();
        scheduleRuntimeTasks();
        refreshAllOnline();
        for (Player player : Bukkit.getOnlinePlayers()) {
            applyDisplayName(player,true);
        }
        effectService.reload(newSettings);
    }

    private void scheduleRuntimeTasks() {
        TitleSettings current = settings;
        databaseRetryTask = executor.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                if (!database.isAvailable()) {
                    database.initialize();
                    flushDirty();
                }
            }
        },current.getDatabaseRetrySeconds(),current.getDatabaseRetrySeconds(),TimeUnit.SECONDS);
        dirtyFlushTask = executor.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                flushDirty();
            }
        },current.getDirtyFlushSeconds(),current.getDirtyFlushSeconds(),TimeUnit.SECONDS);
        if (current.getOnlineCacheSeconds() > 0) {
            long ticks = current.getOnlineCacheSeconds() * 20L;
            onlineRefreshTask = Bukkit.getScheduler().runTaskTimer(plugin,new Runnable() {
                @Override
                public void run() {
                    refreshAllOnline();
                }
            },ticks,ticks);
        }
    }

    private synchronized void cancelRuntimeTasks() {
        if (databaseRetryTask != null) {
            databaseRetryTask.cancel(false);
            databaseRetryTask = null;
        }
        if (dirtyFlushTask != null) {
            dirtyFlushTask.cancel(false);
            dirtyFlushTask = null;
        }
        if (onlineRefreshTask != null) {
            onlineRefreshTask.cancel();
            onlineRefreshTask = null;
        }
    }

    public void onJoin(final Player player) {
        UUID playerId = player.getUniqueId();
        PlayerTitleState state = states.get(playerId);
        if (state == null) {
            state = PlayerTitleState.initial(playerId,player.getName(),settings.getCatalog());
        } else {
            state = state.withName(player.getName());
        }
        states.put(playerId,state);
        appliedDisplayNames.remove(playerId);
        applyDisplayName(player,true);
        effectService.onJoin(player);
        queueRefresh(playerId,player.getName(),false);
    }

    public void onQuit(final Player player) {
        effectService.onQuit(player);
        UUID playerId = player.getUniqueId();
        PlayerTitleState state = states.get(playerId);
        if (state != null) {
            state = state.withName(player.getName());
            states.put(playerId,state);
            persistState(state);
        }
        appliedDisplayNames.remove(playerId);
        scheduleCacheCleanup(playerId,settings.getCacheRetentionSeconds());
    }

    private void scheduleCacheCleanup(final UUID playerId,long delaySeconds) {
        if (shuttingDown.get()) {
            return;
        }
        executor.schedule(new Runnable() {
            @Override
            public void run() {
                PlayerTitleState state = states.get(playerId);
                if (state == null) {
                    return;
                }
                if (state.isDirty() && repository.isAvailable()) {
                    persistState(state);
                }
                if (state.isDirty()) {
                    scheduleCacheCleanup(playerId,settings.getCacheRetentionSeconds());
                } else {
                    states.remove(playerId,state);
                    appliedDisplayNames.remove(playerId);
                }
            }
        },delaySeconds,TimeUnit.SECONDS);
    }

    public void refreshAllOnline() {
        final List<UUID> ids = new ArrayList<UUID>();
        final Map<UUID,String> names = new LinkedHashMap<UUID,String>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            ids.add(player.getUniqueId());
            names.put(player.getUniqueId(),player.getName());
        }
        if (ids.isEmpty()) {
            return;
        }
        executor.execute(new Runnable() {
            @Override
            public void run() {
                refreshPlayers(ids,names,true);
            }
        });
    }

    private void queueRefresh(final UUID playerId,final String playerName,final boolean applyResult) {
        if (shuttingDown.get()) {
            return;
        }
        executor.execute(new Runnable() {
            @Override
            public void run() {
                PlayerTitleState current = states.get(playerId);
                boolean existingState = current != null;
                if (current == null) {
                    current = PlayerTitleState.initial(playerId,playerName,settings.getCatalog());
                }
                PlayerTitleState refreshed = refreshOne(current,playerName);
                if (existingState) {
                    if (!states.replace(playerId,current,refreshed)) {
                        //刷新期间玩家已切换选择，保留更新的本地状态，等待下一次同步。
                        return;
                    }
                } else if (states.putIfAbsent(playerId,refreshed) != null) {
                    return;
                }
                if (refreshed.isDirty()) {
                    persistState(refreshed);
                }
                if (applyResult) {
                    applyLater(playerId);
                }
            }
        });
    }

    @Override
    public boolean refresh(UUID playerId) {
        if (playerId == null || shuttingDown.get()) {
            return false;
        }
        PlayerTitleState state = states.get(playerId);
        String name = state == null ? "" : state.getPlayerName();
        queueRefresh(playerId,name,true);
        return true;
    }

    private void refreshPlayers(List<UUID> ids,Map<UUID,String> names,boolean applyResult) {
        Map<UUID,StoredSelection> stored = Collections.emptyMap();
        boolean storedReadOk = false;
        if (repository.isAvailable()) {
            try {
                stored = repository.load(ids);
                storedReadOk = true;
            } catch (Exception ignored) {
                storedReadOk = false;
            }
        }
        TitleSettings currentSettings = settings;
        for (UUID playerId : ids) {
            PlayerTitleState state = states.get(playerId);
            boolean existingState = state != null;
            String name = names.get(playerId);
            if (state == null) {
                state = PlayerTitleState.initial(playerId,name,currentSettings.getCatalog());
            }
            PlayerTitleState refreshed = refreshOneWithData(state,name,
                    storedReadOk ? stored.get(playerId) : null,storedReadOk,currentSettings);
            if (existingState) {
                if (!states.replace(playerId,state,refreshed)) {
                    //刷新期间玩家已切换选择，保留更新的本地状态。
                    continue;
                }
            } else if (states.putIfAbsent(playerId,refreshed) != null) {
                continue;
            }
            if (refreshed.isDirty()) {
                persistState(refreshed);
            }
            if (applyResult) {
                applyLater(playerId);
            }
        }
    }

    private PlayerTitleState refreshOne(PlayerTitleState state,String playerName) {
        StoredSelection stored = null;
        boolean storedReadOk = false;
        if (repository.isAvailable()) {
            try {
                stored = repository.load(state.getPlayerId());
                storedReadOk = true;
            } catch (Exception ignored) {
                storedReadOk = false;
            }
        }
        return refreshOneWithData(state,playerName,stored,storedReadOk,settings);
    }

    private PlayerTitleState refreshOneWithData(PlayerTitleState state,String playerName,
                                                 StoredSelection stored,boolean storedReadOk,
                                                 TitleSettings currentSettings) {
        PlayerTitleState next = state.withName(playerName);
        LuckPermsHook.UnlockResult unlock = readUnlocked(state.getPlayerId(),currentSettings);
        if (unlock.isAvailable()) {
            next = next.withUnlocked(unlock.getUnlockedIds(),currentSettings.getCatalog(),
                    System.currentTimeMillis());
        } else if (stored != null && !next.isLoadedFromDatabase()
                && currentSettings.getCatalog().contains(stored.getTitleId())) {
            Set<String> preserved = new LinkedHashSet<String>(next.getUnlockedIds());
            preserved.add(stored.getTitleId());
            next = next.withUnlocked(preserved,currentSettings.getCatalog(),System.currentTimeMillis());
        }
        if (storedReadOk) {
            next = next.withStoredSelection(stored,currentSettings.getCatalog(),System.currentTimeMillis());
        }
        return next;
    }

    private LuckPermsHook.UnlockResult readUnlocked(UUID playerId,TitleSettings currentSettings) {
        LuckPermsHook hook = luckPerms;
        if (!currentSettings.isLuckPermsEnabled() || hook == null || !hook.isAvailable()) {
            return LuckPermsHook.UnlockResult.unavailable("LuckPerms 未启用或不可用");
        }
        return hook.resolve(playerId,currentSettings.getCatalog());
    }

    @Override
    public TitleView getTitle(String titleId) {
        return settings.getCatalog().getView(titleId);
    }

    @Override
    public List<TitleView> getTitles() {
        return settings.getCatalog().asViews();
    }

    @Override
    public TitleView getCurrent(UUID playerId) {
        PlayerTitleState state = playerId == null ? null : states.get(playerId);
        if (state == null) {
            return settings.getCatalog().getView(settings.getCatalog().getDefaultTitleId());
        }
        TitleView view = settings.getCatalog().getView(state.getSelectedTitleId());
        return view == null ? settings.getCatalog().getView(settings.getCatalog().getDefaultTitleId()) : view;
    }

    @Override
    public List<TitleView> getUnlocked(UUID playerId) {
        PlayerTitleState state = playerId == null ? null : states.get(playerId);
        Set<String> unlocked = state == null
                ? PlayerTitleState.alwaysUnlocked(settings.getCatalog()) : state.getUnlockedIds();
        List<TitleView> result = new ArrayList<TitleView>();
        for (TitleDefinition definition : settings.getCatalog().asList()) {
            if (unlocked.contains(definition.getId())) {
                result.add(TitleCatalog.toView(definition));
            }
        }
        return Collections.unmodifiableList(result);
    }

    @Override
    public TitleOperationResult setTitle(UUID playerId,String titleId) {
        if (playerId == null || titleId == null) {
            return new TitleOperationResult(TitleOperationCode.UNKNOWN_TITLE,null);
        }
        TitleDefinition definition = settings.getCatalog().getDefinition(titleId);
        if (definition == null) {
            return new TitleOperationResult(TitleOperationCode.UNKNOWN_TITLE,null);
        }
        PlayerTitleState state = states.get(playerId);
        if (state == null) {
            return new TitleOperationResult(TitleOperationCode.PLAYER_NOT_LOADED,
                    settings.getCatalog().getView(titleId));
        }
        if (!state.getUnlockedIds().contains(titleId)) {
            return new TitleOperationResult(TitleOperationCode.LOCKED,
                    settings.getCatalog().getView(titleId));
        }
        if (titleId.equals(state.getSelectedTitleId())) {
            return new TitleOperationResult(TitleOperationCode.ALREADY_SELECTED,
                    settings.getCatalog().getView(titleId));
        }
        PlayerTitleState selected = state.withSelected(titleId,System.currentTimeMillis());
        states.put(playerId,selected);
        applyLater(playerId);
        persistState(selected);
        return new TitleOperationResult(TitleOperationCode.SUCCESS,
                settings.getCatalog().getView(titleId));
    }

    private void persistState(final PlayerTitleState state) {
        if (state == null || !state.isDirty() || shuttingDown.get()) {
            return;
        }
        if (!repository.isAvailable()) {
            return;
        }
        final UUID playerId = state.getPlayerId();
        if (!inFlight.add(playerId)) {
            return;
        }
        final String expectedTitle = state.getSelectedTitleId();
        final long expectedUpdatedAt = state.getSelectionUpdatedAt();
        final String playerName = state.getPlayerName();
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    repository.save(playerId,playerName,expectedTitle,expectedUpdatedAt);
                    PlayerTitleState current = states.get(playerId);
                    if (current != null) {
                        PlayerTitleState persisted = current.withPersisted(expectedTitle,
                                expectedUpdatedAt,expectedUpdatedAt);
                        states.replace(playerId,current,persisted);
                        if (persisted.isDirty() && repository.isAvailable()) {
                            persistState(persisted);
                        }
                    }
                } catch (Exception ignored) {
                    //仓库已记录失败，周期任务会继续重试未写入状态
                } finally {
                    inFlight.remove(playerId);
                }
            }
        });
    }

    private void flushDirty() {
        if (!repository.isAvailable() || shuttingDown.get()) {
            return;
        }
        for (PlayerTitleState state : states.values()) {
            if (state.isDirty()) {
                persistState(state);
            }
        }
    }

    public interface ClearCallback {
        void onComplete(boolean persisted);
    }

    public void clearPlayer(final UUID playerId,final String playerName,final ClearCallback callback) {
        PlayerTitleState current = states.get(playerId);
        if (current == null) {
            current = PlayerTitleState.initial(playerId,playerName,settings.getCatalog());
        }
        String defaultTitle = settings.getCatalog().getDefaultTitleId();
        PlayerTitleState cleared = current.withName(playerName).withSelected(defaultTitle,
                System.currentTimeMillis());
        states.put(playerId,cleared);
        applyLater(playerId);
        if (!repository.isAvailable()) {
            if (callback != null) {
                callback.onComplete(false);
            }
            return;
        }
        final PlayerTitleState snapshot = cleared;
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    repository.save(playerId,playerName,defaultTitle,snapshot.getSelectionUpdatedAt());
                    PlayerTitleState latest = states.get(playerId);
                    if (latest != null) {
                        states.replace(playerId,latest,latest.withPersisted(defaultTitle,
                                snapshot.getSelectionUpdatedAt(),snapshot.getSelectionUpdatedAt()));
                    }
                    if (callback != null) {
                        callback.onComplete(true);
                    }
                } catch (Exception ignored) {
                    if (callback != null) {
                        callback.onComplete(false);
                    }
                }
            }
        });
    }

    public void applyDisplayName(final Player player,boolean force) {
        if (player == null || !player.isOnline()) {
            return;
        }
        TitleView title = getCurrent(player.getUniqueId());
        if (title == null) {
            return;
        }
        UUID playerId = player.getUniqueId();
        String desired = title.getColoredPrefix() + player.getName();
        if (!settings.isApplyDisplayName()) {
            String previous = appliedDisplayNames.remove(playerId);
            if (previous != null && previous.equals(player.getDisplayName())) {
                player.setDisplayName(player.getName());
            }
            if (!settings.isApplyPlayerListName() && previous != null
                    && previous.equals(player.getPlayerListName())) {
                player.setPlayerListName(player.getName());
            }
            return;
        }
        if (force || !desired.equals(player.getDisplayName())) {
            player.setDisplayName(desired);
            appliedDisplayNames.put(playerId,desired);
        }
        if (settings.isApplyPlayerListName()) {
            if (force || !desired.equals(player.getPlayerListName())) {
                player.setPlayerListName(desired);
            }
        } else {
            String current = player.getPlayerListName();
            if (current != null && current.equals(desired)) {
                player.setPlayerListName(player.getName());
            }
        }
    }

    private void applyLater(final UUID playerId) {
        plugin.runSync(new Runnable() {
            @Override
            public void run() {
                Player player = Bukkit.getPlayer(playerId);
                if (player != null) {
                    applyDisplayName(player,true);
                    effectService.onTitleChanged(player);
                }
            }
        });
    }

    public void restoreDisplayNames() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            String previous = appliedDisplayNames.remove(player.getUniqueId());
            if (previous == null) {
                continue;
            }
            if (previous.equals(player.getDisplayName())) {
                player.setDisplayName(player.getName());
            }
            if (previous.equals(player.getPlayerListName())) {
                player.setPlayerListName(player.getName());
            }
        }
    }

    public void shutdown() {
        if (shuttingDown.get()) {
            return;
        }
        cancelRuntimeTasks();
        flushDirty();
        effectService.shutdown();
        shuttingDown.set(true);
        executor.shutdown();
        try {
            executor.awaitTermination(2L,TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        restoreDisplayNames();
    }

    public PlayerTitleState getState(UUID playerId) {
        return playerId == null ? null : states.get(playerId);
    }

    public UUID findPlayerIdByName(String playerName) {
        if (playerName == null) {
            return null;
        }
        for (PlayerTitleState state : states.values()) {
            if (playerName.equalsIgnoreCase(state.getPlayerName())) {
                return state.getPlayerId();
            }
        }
        return null;
    }

    public int getCacheSize() {
        return states.size();
    }

    public int getDirtyCount() {
        int count = 0;
        for (PlayerTitleState state : states.values()) {
            if (state.isDirty()) {
                count++;
            }
        }
        return count;
    }

    public boolean isDatabaseAvailable() {
        return database.isAvailable();
    }

    public boolean isLuckPermsAvailable() {
        return luckPerms != null && luckPerms.isAvailable();
    }

    public TitleEffectService getEffectService() {
        return effectService;
    }

    public Database getDatabase() {
        return database;
    }

    public TitleSettings getSettings() {
        return settings;
    }

    public MessageService getMessages() {
        return messages;
    }

    public boolean isShuttingDown() {
        return shuttingDown.get();
    }

    private static final class TitleThreadFactory implements ThreadFactory {
        private final AtomicInteger sequence = new AtomicInteger();

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable,"MoBoxGame-Title-DB-" + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    }
}
