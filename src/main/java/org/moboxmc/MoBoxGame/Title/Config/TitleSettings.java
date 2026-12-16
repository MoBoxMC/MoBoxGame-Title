package org.moboxmc.MoBoxGame.Title.Config;

import org.moboxmc.MoBoxGame.Lib.Config.Config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 主配置快照。
 */
public final class TitleSettings {
    private final int configVersion;
    private final String messagesFile;
    private final String storageFile;
    private final boolean applyDisplayName;
    private final boolean applyPlayerListName;
    private final int onlineCacheSeconds;
    private final int databaseRetrySeconds;
    private final int dirtyFlushSeconds;
    private final int cacheRetentionSeconds;
    private final boolean luckPermsEnabled;
    private final boolean placeholderApiEnabled;
    private final boolean tabEnabled;
    private final boolean tabPlaceholderKeys;
    private final boolean particlesEnabled;
    private final boolean buffsEnabled;
    private final TitleCatalog catalog;
    private final TitleMenuSettings menuSettings;
    private final List<String> warnings;

    private TitleSettings(int configVersion,String messagesFile,String storageFile,
                          boolean applyDisplayName,boolean applyPlayerListName,
                          int onlineCacheSeconds,int databaseRetrySeconds,int dirtyFlushSeconds,
                          int cacheRetentionSeconds,boolean luckPermsEnabled,
                          boolean placeholderApiEnabled,boolean tabEnabled,boolean tabPlaceholderKeys,
                          boolean particlesEnabled,boolean buffsEnabled,
                          TitleCatalog catalog,TitleMenuSettings menuSettings,List<String> warnings) {
        this.configVersion = configVersion;
        this.messagesFile = messagesFile;
        this.storageFile = storageFile;
        this.applyDisplayName = applyDisplayName;
        this.applyPlayerListName = applyPlayerListName;
        this.onlineCacheSeconds = onlineCacheSeconds;
        this.databaseRetrySeconds = databaseRetrySeconds;
        this.dirtyFlushSeconds = dirtyFlushSeconds;
        this.cacheRetentionSeconds = cacheRetentionSeconds;
        this.luckPermsEnabled = luckPermsEnabled;
        this.placeholderApiEnabled = placeholderApiEnabled;
        this.tabEnabled = tabEnabled;
        this.tabPlaceholderKeys = tabPlaceholderKeys;
        this.particlesEnabled = particlesEnabled;
        this.buffsEnabled = buffsEnabled;
        this.catalog = catalog;
        this.menuSettings = menuSettings;
        this.warnings = warnings == null || warnings.isEmpty()
                ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(warnings));
    }

    public static TitleSettings load(Config config) {
        int version = config.getInt("config-version",-1);
        if (version != 1) {
            throw new IllegalArgumentException("config.yml 的 config-version 必须为 1，当前为 " + version);
        }
        int onlineCache = config.getInt("refresh.online-cache-seconds",30);
        int databaseRetry = config.getInt("refresh.database-retry-seconds",30);
        int dirtyFlush = config.getInt("refresh.dirty-flush-seconds",15);
        int cacheRetention = config.getInt("refresh.cache-retention-seconds",300);
        if (onlineCache < 0 || onlineCache > 3600) {
            throw new IllegalArgumentException("refresh.online-cache-seconds 必须位于 0-3600");
        }
        if (databaseRetry < 5 || databaseRetry > 3600) {
            throw new IllegalArgumentException("refresh.database-retry-seconds 必须位于 5-3600");
        }
        if (dirtyFlush < 5 || dirtyFlush > 3600) {
            throw new IllegalArgumentException("refresh.dirty-flush-seconds 必须位于 5-3600");
        }
        if (cacheRetention < 30 || cacheRetention > 86400) {
            throw new IllegalArgumentException("refresh.cache-retention-seconds 必须位于 30-86400");
        }
        List<String> warnings = new ArrayList<String>();
        TitleCatalog catalog = TitleCatalog.fromConfig(config,warnings);
        return new TitleSettings(
                version,
                config.getString("messages.file","messages.yml"),
                config.getString("storage.file","mysql.yml"),
                config.getBoolean("display.apply-display-name",true),
                config.getBoolean("display.apply-player-list-name",false),
                onlineCache,databaseRetry,dirtyFlush,cacheRetention,
                config.getBoolean("integrations.luckperms.enabled",true),
                config.getBoolean("integrations.placeholder-api.enabled",true),
                config.getBoolean("integrations.tab.enabled",true),
                config.getBoolean("integrations.tab.placeholder-keys",true),
                config.getBoolean("features.particles.enabled",false),
                config.getBoolean("features.buffs.enabled",false),
                catalog,
                TitleMenuSettings.load(config),
                warnings
        );
    }

    public int getConfigVersion() {
        return configVersion;
    }

    public String getMessagesFile() {
        return messagesFile;
    }

    public String getStorageFile() {
        return storageFile;
    }

    public boolean isApplyDisplayName() {
        return applyDisplayName;
    }

    public boolean isApplyPlayerListName() {
        return applyPlayerListName;
    }

    public int getOnlineCacheSeconds() {
        return onlineCacheSeconds;
    }

    public int getDatabaseRetrySeconds() {
        return databaseRetrySeconds;
    }

    public int getDirtyFlushSeconds() {
        return dirtyFlushSeconds;
    }

    public int getCacheRetentionSeconds() {
        return cacheRetentionSeconds;
    }

    public boolean isLuckPermsEnabled() {
        return luckPermsEnabled;
    }

    public boolean isPlaceholderApiEnabled() {
        return placeholderApiEnabled;
    }

    public boolean isTabEnabled() {
        return tabEnabled;
    }

    public boolean isTabPlaceholderKeys() {
        return tabPlaceholderKeys;
    }

    public boolean isParticlesEnabled() {
        return particlesEnabled;
    }

    public boolean isBuffsEnabled() {
        return buffsEnabled;
    }

    public TitleCatalog getCatalog() {
        return catalog;
    }

    public TitleMenuSettings getMenuSettings() {
        return menuSettings;
    }

    public List<String> getWarnings() {
        return warnings;
    }
}
