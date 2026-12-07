package org.moboxmc.MoBoxGame.Title.Model;

import org.moboxmc.MoBoxGame.Title.Config.TitleCatalog;
import org.moboxmc.MoBoxGame.Title.Config.TitleDefinition;
import org.moboxmc.MoBoxGame.Title.Database.StoredSelection;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 玩家头衔内存快照。对象本身不可变，更新时整体替换。
 */
public final class PlayerTitleState {
    private final UUID playerId;
    private final String playerName;
    private final Set<String> unlockedIds;
    private final String selectedTitleId;
    private final long selectionUpdatedAt;
    private final long persistedUpdatedAt;
    private final boolean dirty;
    private final boolean loadedFromDatabase;

    public PlayerTitleState(UUID playerId,String playerName,Set<String> unlockedIds,
                            String selectedTitleId,long selectionUpdatedAt,long persistedUpdatedAt,
                            boolean dirty,boolean loadedFromDatabase) {
        if (playerId == null) {
            throw new IllegalArgumentException("玩家 UUID 不能为空");
        }
        this.playerId = playerId;
        this.playerName = playerName == null ? "" : playerName;
        this.unlockedIds = Collections.unmodifiableSet(new LinkedHashSet<String>(
                unlockedIds == null ? Collections.<String>emptySet() : unlockedIds));
        this.selectedTitleId = selectedTitleId == null ? "" : selectedTitleId;
        this.selectionUpdatedAt = Math.max(0L,selectionUpdatedAt);
        this.persistedUpdatedAt = Math.max(0L,persistedUpdatedAt);
        this.dirty = dirty;
        this.loadedFromDatabase = loadedFromDatabase;
    }

    public static PlayerTitleState initial(UUID playerId,String playerName,TitleCatalog catalog) {
        Set<String> unlocked = alwaysUnlocked(catalog);
        String selected = catalog.getDefaultTitleId();
        if (!unlocked.contains(selected)) {
            selected = bestUnlocked(unlocked,catalog);
        }
        return new PlayerTitleState(playerId,playerName,unlocked,selected,0L,0L,false,false);
    }

    public static Set<String> alwaysUnlocked(TitleCatalog catalog) {
        Set<String> result = new LinkedHashSet<String>();
        for (TitleDefinition definition : catalog.asList()) {
            if (definition.isAlwaysUnlocked()) {
                result.add(definition.getId());
            }
        }
        return result;
    }

    public static String bestUnlocked(Set<String> unlockedIds,TitleCatalog catalog) {
        if (unlockedIds != null) {
            for (TitleDefinition definition : catalog.asList()) {
                if (unlockedIds.contains(definition.getId())) {
                    return definition.getId();
                }
            }
        }
        return catalog.getDefaultTitleId();
    }

    public PlayerTitleState withName(String name) {
        if (name == null || name.equals(playerName)) {
            return this;
        }
        return new PlayerTitleState(playerId,name,unlockedIds,selectedTitleId,selectionUpdatedAt,
                persistedUpdatedAt,dirty,loadedFromDatabase);
    }

    /**
     * 合并 LuckPerms 解锁结果。当前选择失效时回退到最高优先级的可用头衔，
     * 并标记为待写入。
     */
    public PlayerTitleState withUnlocked(Set<String> newUnlocked,TitleCatalog catalog,long now) {
        Set<String> merged = new LinkedHashSet<String>(alwaysUnlocked(catalog));
        if (newUnlocked != null) {
            merged.addAll(newUnlocked);
        }
        String selected = selectedTitleId;
        long changedAt = selectionUpdatedAt;
        boolean changedDirty = dirty;
        boolean firstResolve = !loadedFromDatabase && !dirty && selectionUpdatedAt == 0L;
        if (firstResolve) {
            //首次获得 LuckPerms 数据且没有共享记录时，自动使用最高优先级头衔。
            selected = bestUnlocked(merged,catalog);
        } else if (!merged.contains(selected)) {
            selected = bestUnlocked(merged,catalog);
            changedAt = now;
            changedDirty = true;
        }
        return new PlayerTitleState(playerId,playerName,merged,selected,changedAt,
                persistedUpdatedAt,changedDirty,true);
    }

    /**
     * 合并 MySQL 记录。未写入的本地选择优先，避免跨服轮询覆盖本地刚切换的结果。
     */
    public PlayerTitleState withStoredSelection(StoredSelection stored,TitleCatalog catalog,long now) {
        if (stored == null) {
            return new PlayerTitleState(playerId,playerName,unlockedIds,selectedTitleId,
                    selectionUpdatedAt,persistedUpdatedAt,dirty,true);
        }
        if (dirty) {
            long persisted = Math.max(persistedUpdatedAt,stored.getUpdatedAt());
            return new PlayerTitleState(playerId,playerName,unlockedIds,selectedTitleId,
                    selectionUpdatedAt,persisted,dirty,true);
        }
        if (stored.getUpdatedAt() < persistedUpdatedAt) {
            return new PlayerTitleState(playerId,playerName,unlockedIds,selectedTitleId,
                    selectionUpdatedAt,persistedUpdatedAt,false,true);
        }
        String selected = stored.getTitleId();
        long changedAt = selectionUpdatedAt;
        boolean changedDirty = dirty;
        if (!unlockedIds.contains(selected)) {
            selected = bestUnlocked(unlockedIds,catalog);
            changedAt = now;
            changedDirty = true;
        } else if (!selected.equals(selectedTitleId)) {
            changedAt = stored.getUpdatedAt();
        }
        return new PlayerTitleState(playerId,playerName,unlockedIds,selected,changedAt,
                Math.max(persistedUpdatedAt,stored.getUpdatedAt()),changedDirty,true);
    }

    public PlayerTitleState withSelected(String titleId,long now) {
        return new PlayerTitleState(playerId,playerName,unlockedIds,titleId,now,
                persistedUpdatedAt,true,loadedFromDatabase);
    }

    public PlayerTitleState withPersisted(String expectedTitleId,long expectedUpdatedAt,long now) {
        if (!expectedTitleId.equals(selectedTitleId) || expectedUpdatedAt != selectionUpdatedAt) {
            return new PlayerTitleState(playerId,playerName,unlockedIds,selectedTitleId,selectionUpdatedAt,
                    Math.max(persistedUpdatedAt,now),true,loadedFromDatabase);
        }
        return new PlayerTitleState(playerId,playerName,unlockedIds,selectedTitleId,selectionUpdatedAt,
                Math.max(persistedUpdatedAt,now),false,loadedFromDatabase);
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getPlayerName() {
        return playerName;
    }

    public Set<String> getUnlockedIds() {
        return unlockedIds;
    }

    public String getSelectedTitleId() {
        return selectedTitleId;
    }

    public long getSelectionUpdatedAt() {
        return selectionUpdatedAt;
    }

    public long getPersistedUpdatedAt() {
        return persistedUpdatedAt;
    }

    public boolean isDirty() {
        return dirty;
    }

    public boolean isLoadedFromDatabase() {
        return loadedFromDatabase;
    }
}