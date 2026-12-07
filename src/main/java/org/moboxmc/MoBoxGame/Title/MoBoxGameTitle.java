package org.moboxmc.MoBoxGame.Title;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.moboxmc.MoBoxGame.Lib.API.LibApi;
import org.moboxmc.MoBoxGame.Lib.Config.Config;
import org.moboxmc.MoBoxGame.Lib.Config.ConfigException;
import org.moboxmc.MoBoxGame.Lib.Config.ConfigTemplate;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfigService;
import org.moboxmc.MoBoxGame.Lib.Message.ColorCode;
import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Lib.Message.YamlMessageService;
import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Title.API.TitleApi;
import org.moboxmc.MoBoxGame.Title.Command.TitleAdminCommand;
import org.moboxmc.MoBoxGame.Title.Command.TitlesCommand;
import org.moboxmc.MoBoxGame.Title.Config.DatabaseSettings;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;
import org.moboxmc.MoBoxGame.Title.Database.Database;
import org.moboxmc.MoBoxGame.Title.Database.TitleRepository;
import org.moboxmc.MoBoxGame.Title.Integration.LuckPermsHook;
import org.moboxmc.MoBoxGame.Title.Integration.PlaceholderApiHook;
import org.moboxmc.MoBoxGame.Title.Integration.TabPlaceholderHook;
import org.moboxmc.MoBoxGame.Title.Listener.PlayerConnectionListener;
import org.moboxmc.MoBoxGame.Title.Listener.TitleMenuListener;
import org.moboxmc.MoBoxGame.Title.Menu.TitleMenuService;
import org.moboxmc.MoBoxGame.Title.Service.TitleServiceImpl;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/**
 * MoBoxGame-Title Spigot 插件入口。
 */
public final class MoBoxGameTitle extends JavaPlugin {
    private static final String CONFIG_RESOURCE = "moboxgame/title/config.yml";
    private static final String MESSAGES_RESOURCE = "moboxgame/title/messages.yml";
    private static final String MYSQL_RESOURCE = "moboxgame/title/mysql.yml";
    private static final String SCHEMA_RESOURCE = "moboxgame/title/schema.sql";

    private YamlConfigService configService;
    private LibApi lib;
    private LibLogger logger;
    private volatile TitleSettings settings;
    private volatile MessageService messages;
    private Database database;
    private TitleRepository repository;
    private TitleServiceImpl titleService;
    private TitleMenuService menuService;
    private Object placeholderApiHook;
    private TabPlaceholderHook tabPlaceholderHook;
    private volatile boolean shuttingDown;

    @Override
    public void onEnable() {
        try {
            lib = Bukkit.getServicesManager().load(LibApi.class);
            if (lib == null || !lib.isStarted()) {
                throw new IllegalStateException("MoBoxGame-Lib 共享插件未提供已启动的 LibApi");
            }
            logger = lib.getPlatform().getLogger();
            prepareTemplates();
            configService = new YamlConfigService(getDataFolder().toPath(),CONFIG_RESOURCE,MESSAGES_RESOURCE);
            settings = TitleSettings.load(configService.getConfig());
            messages = new YamlMessageService(configService.getMessages());
            Path mysqlPath = resolveDataFile(settings.getStorageFile(),"mysql.yml");
            ConfigTemplate.copyIfMissing(mysqlPath,MYSQL_RESOURCE);
            ConfigTemplate.copyIfMissing(getDataFolder().toPath().resolve("schema.sql"),SCHEMA_RESOURCE);
            DatabaseSettings databaseSettings = DatabaseSettings.load(new YamlConfig(mysqlPath));
            database = new Database(databaseSettings,logger);
            repository = new TitleRepository(database);

            LuckPermsHook luckPerms = null;
            if (settings.isLuckPermsEnabled() && getServer().getPluginManager().getPlugin("LuckPerms") != null) {
                luckPerms = LuckPermsHook.create(getServer().getPluginManager().getPlugin("LuckPerms"),logger);
            }

            titleService = new TitleServiceImpl(this,settings,messages,database,repository,luckPerms);
            menuService = new TitleMenuService(titleService);
            registerCommand("titles",new TitlesCommand(this),new TitlesCommand(this));
            TitleAdminCommand adminCommand = new TitleAdminCommand(this);
            registerCommand("titleadmin",adminCommand,adminCommand);
            getServer().getPluginManager().registerEvents(new PlayerConnectionListener(this),this);
            getServer().getPluginManager().registerEvents(new TitleMenuListener(titleService,menuService),this);
            getServer().getServicesManager().register(TitleApi.class,titleService,this,ServicePriority.Normal);
            registerPlaceholderApi();
            registerTabPlaceholder();
            titleService.start();

            logger.info("MoBoxGame-Title 已启用，API " + TitleApi.API_VERSION
                    + "，头衔=" + settings.getCatalog().asList().size()
                    + "，默认=" + settings.getCatalog().getDefaultTitleId()
                    + "，server-id=" + lib.getServerId());
        } catch (Exception e) {
            getLogger().log(Level.SEVERE,"MoBoxGame-Title 初始化失败",e);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        shuttingDown = true;
        stopTabPlaceholder();
        stopPlaceholderApi();
        if (titleService != null) {
            getServer().getServicesManager().unregister(TitleApi.class,titleService);
            titleService.shutdown();
            titleService = null;
        }
        if (database != null) {
            database.close();
            database = null;
        }
        repository = null;
        menuService = null;
        configService = null;
        lib = null;
        messages = null;
        logger = null;
    }

    /**
     * 热重载普通配置与消息。MySQL 连接参数仍需要重启服务器。
     */
    public synchronized void reloadRuntimeConfig() throws Exception {
        configService.reload();
        TitleSettings newSettings = TitleSettings.load(configService.getConfig());
        MessageService newMessages = new YamlMessageService(configService.getMessages());
        Path mysqlPath = resolveDataFile(newSettings.getStorageFile(),"mysql.yml");
        ConfigTemplate.copyIfMissing(mysqlPath,MYSQL_RESOURCE);
        ConfigTemplate.copyIfMissing(getDataFolder().toPath().resolve("schema.sql"),SCHEMA_RESOURCE);
        if (!database.getSettings().getJdbcUrl().equals(
                DatabaseSettings.load(new YamlConfig(mysqlPath)).getJdbcUrl())) {
            logger.warn("mysql.yml 连接参数已变化，本次热重载不会切换连接，请重启服务器生效");
        }
        this.settings = newSettings;
        this.messages = newMessages;
        titleService.reload(newSettings,newMessages);
        reconcileOptionalIntegrations();
        logger.info("MoBoxGame-Title 配置与消息已重新加载");
    }

    private void reconcileOptionalIntegrations() {
        if (settings.isPlaceholderApiEnabled() && placeholderApiHook == null) {
            registerPlaceholderApi();
        } else if (!settings.isPlaceholderApiEnabled() && placeholderApiHook != null) {
            stopPlaceholderApi();
        }
        if (settings.isTabEnabled() && (tabPlaceholderHook == null || !tabPlaceholderHook.isRegistered())) {
            registerTabPlaceholder();
        } else if (!settings.isTabEnabled() && tabPlaceholderHook != null) {
            stopTabPlaceholder();
        }
    }

    private void prepareTemplates() throws Exception {
        Path dataDirectory = getDataFolder().toPath().toAbsolutePath().normalize();
        Files.createDirectories(dataDirectory);
        ConfigTemplate.copyIfMissing(dataDirectory.resolve("config.yml"),CONFIG_RESOURCE);
        YamlConfig localConfig = new YamlConfig(dataDirectory.resolve("config.yml"));
        String messagesFile = localConfig.getString("messages.file","messages.yml");
        String storageFile = localConfig.getString("storage.file","mysql.yml");
        ConfigTemplate.copyIfMissing(resolveDataFile(messagesFile,"messages.yml"),MESSAGES_RESOURCE);
        ConfigTemplate.copyIfMissing(resolveDataFile(storageFile,"mysql.yml"),MYSQL_RESOURCE);
        ConfigTemplate.copyIfMissing(dataDirectory.resolve("schema.sql"),SCHEMA_RESOURCE);
    }

    private Path resolveDataFile(String fileName,String fallback) {
        String value = fileName == null || fileName.trim().isEmpty() ? fallback : fileName.trim();
        Path dataDirectory = getDataFolder().toPath().toAbsolutePath().normalize();
        Path resolved = dataDirectory.resolve(value).normalize();
        if (!resolved.startsWith(dataDirectory)) {
            throw new ConfigException("文件必须位于插件数据目录内：" + value);
        }
        return resolved;
    }

    private void registerCommand(String name,CommandExecutor executor,TabCompleter completer) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            throw new IllegalStateException("plugin.yml 缺少命令：" + name);
        }
        command.setExecutor(executor);
        command.setTabCompleter(completer);
    }

    private void registerPlaceholderApi() {
        if (!settings.isPlaceholderApiEnabled()) {
            logger.info("PlaceholderAPI 头衔扩展已在配置中关闭");
            return;
        }
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") == null) {
            logger.info("PlaceholderAPI 未安装，头衔占位符扩展已跳过");
            return;
        }
        try {
            Class<?> hookClass = Class.forName(
                    "org.moboxmc.MoBoxGame.Title.Integration.PlaceholderApiHook");
            Constructor<?> constructor = hookClass.getConstructor(MoBoxGameTitle.class);
            Object hook = constructor.newInstance(this);
            Method register = hookClass.getMethod("register");
            Object registered = register.invoke(hook);
            if (Boolean.TRUE.equals(registered)) {
                placeholderApiHook = hook;
                logger.info("PlaceholderAPI 头衔占位符已注册");
            }
        } catch (Exception e) {
            logger.warn("PlaceholderAPI 头衔占位符注册失败：" + e.getMessage());
        }
    }

    private void stopPlaceholderApi() {
        Object hook = placeholderApiHook;
        placeholderApiHook = null;
        if (hook == null) {
            return;
        }
        try {
            Method unregister = hook.getClass().getMethod("unregisterHook");
            unregister.invoke(hook);
        } catch (Exception e) {
            logger.warn("PlaceholderAPI 头衔占位符注销失败：" + e.getMessage());
        }
    }

    private void registerTabPlaceholder() {
        if (!settings.isTabEnabled()) {
            return;
        }
        tabPlaceholderHook = new TabPlaceholderHook(this,logger);
        if (!tabPlaceholderHook.register()) {
            tabPlaceholderHook = null;
        }
    }

    private void stopTabPlaceholder() {
        TabPlaceholderHook hook = tabPlaceholderHook;
        tabPlaceholderHook = null;
        if (hook != null) {
            hook.stop();
        }
    }

    public void runSync(Runnable runnable) {
        if (!shuttingDown && isEnabled()) {
            Bukkit.getScheduler().runTask(this,runnable);
        }
    }

    public void send(CommandSender sender,String key) {
        send(sender,key,new LinkedHashMap<String,Object>());
    }

    public void send(CommandSender sender,String key,Object... args) {
        MessageService current = messages;
        if (current == null) {
            sender.sendMessage("MoBoxGame-Title 尚未完成初始化");
            return;
        }
        sender.sendMessage(current.prefix() + current.get(key,args));
    }

    public void send(CommandSender sender,String key,Map<String,?> placeholders) {
        MessageService current = messages;
        if (current == null) {
            sender.sendMessage("MoBoxGame-Title 尚未完成初始化");
            return;
        }
        sender.sendMessage(current.prefix() + current.get(key,placeholders));
    }

    public List<String> messageLines(String key,Map<String,?> placeholders) {
        List<String> templates = messages.getList(key);
        for (int i = 0; i < templates.size(); i++) {
            String line = templates.get(i);
            for (Map.Entry<String,?> entry : placeholders.entrySet()) {
                line = line.replace("{" + entry.getKey() + "}",
                        entry.getValue() == null ? "" : String.valueOf(entry.getValue()));
            }
            templates.set(i,ColorCode.translate(line));
        }
        return templates;
    }

    public void logError(String message,Throwable throwable) {
        if (logger != null) {
            logger.error(message,throwable);
        } else {
            getLogger().log(Level.SEVERE,message,throwable);
        }
    }

    public TitleServiceImpl getTitleService() {
        return titleService;
    }

    public TitleMenuService getMenuService() {
        return menuService;
    }

    public MessageService getMessages() {
        return messages;
    }

    public LibApi getLib() {
        return lib;
    }

    public LibLogger getLibLogger() {
        return logger;
    }

    public boolean isPlaceholderApiEnabled() {
        return settings != null && settings.isPlaceholderApiEnabled();
    }

    public boolean isPlaceholderApiRegistered() {
        return placeholderApiHook != null;
    }

    public boolean isTabRegistered() {
        return tabPlaceholderHook != null && tabPlaceholderHook.isRegistered();
    }

    public boolean isShuttingDown() {
        return shuttingDown;
    }
}