package org.moboxmc.MoBoxGame.Title.Command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Title.API.TitleApi;
import org.moboxmc.MoBoxGame.Title.Config.TitlePermissions;
import org.moboxmc.MoBoxGame.Title.MoBoxGameTitle;
import org.moboxmc.MoBoxGame.Title.Model.PlayerTitleState;
import org.moboxmc.MoBoxGame.Title.Service.TitleServiceImpl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * /titleadmin 管理命令。
 */
public final class TitleAdminCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBCOMMANDS = Arrays.asList("reload","status","clear");
    private final MoBoxGameTitle plugin;

    public TitleAdminCommand(MoBoxGameTitle plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender,Command command,String commandLabel,String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if ("reload".equals(sub)) {
            if (!sender.hasPermission(TitlePermissions.ADMIN_RELOAD)) {
                plugin.send(sender,"general.no-permission");
                return true;
            }
            return reload(sender);
        }
        if ("status".equals(sub)) {
            if (!sender.hasPermission(TitlePermissions.ADMIN_STATUS)) {
                plugin.send(sender,"general.no-permission");
                return true;
            }
            return status(sender);
        }
        if ("clear".equals(sub)) {
            if (!sender.hasPermission(TitlePermissions.ADMIN_CLEAR)) {
                plugin.send(sender,"general.no-permission");
                return true;
            }
            return clear(sender,args);
        }
        sendUsage(sender);
        return true;
    }

    private boolean reload(CommandSender sender) {
        try {
            plugin.reloadRuntimeConfig();
            plugin.send(sender,"admin.reload-success");
            int warningCount = plugin.getTitleService().getSettings().getWarnings().size();
            if (warningCount > 0) {
                plugin.send(sender,"admin.reload-warnings",
                        Collections.<String,Object>singletonMap("count",Integer.valueOf(warningCount)));
            }
        } catch (Exception e) {
            plugin.logError("头衔配置重载失败",e);
            plugin.send(sender,"admin.reload-failed");
        }
        return true;
    }

    private boolean status(CommandSender sender) {
        TitleServiceImpl service = plugin.getTitleService();
        MessageService messages = plugin.getMessages();
        Map<String,Object> values = new LinkedHashMap<String,Object>();
        values.put("api_version",TitleApi.API_VERSION);
        values.put("database",service.isDatabaseAvailable()
                ? messages.get("admin.integration-connected") + " " + service.getDatabase().getSettings().safeDescription()
                : messages.get("admin.integration-unavailable") + " " + service.getDatabase().getLastError());
        values.put("cache",service.getCacheSize());
        values.put("dirty",service.getDirtyCount());
        values.put("luckperms",integrationStatus(service.getSettings().isLuckPermsEnabled(),
                service.isLuckPermsAvailable(),messages));
        values.put("papi",integrationStatus(plugin.isPlaceholderApiEnabled(),
                plugin.isPlaceholderApiRegistered(),messages));
        values.put("tab",integrationStatus(service.getSettings().isTabEnabled(),
                plugin.isTabRegistered(),messages));
        values.put("menu",plugin.isMenuAvailable()
                ? messages.get("admin.integration-connected")
                : messages.get(Bukkit.getPluginManager().getPlugin("MoBoxGame-Menu") == null
                        ? "admin.integration-missing" : "admin.integration-unavailable"));
        values.put("particles",featureStatus(service.getSettings().isParticlesEnabled(),messages));
        values.put("buffs",featureStatus(service.getSettings().isBuffsEnabled(),messages));
        values.put("default_title",service.getSettings().getCatalog().getDefaultTitle().getDisplayName());
        values.put("title_count",service.getSettings().getCatalog().asList().size());
        for (String line : plugin.messageLines("admin.status",values)) {
            sender.sendMessage(line);
        }
        return true;
    }

    private String integrationStatus(boolean enabled,boolean available,MessageService messages) {
        if (!enabled) {
            return messages.get("admin.integration-disabled");
        }
        return messages.get(available ? "admin.integration-connected" : "admin.integration-unavailable");
    }

    private String featureStatus(boolean enabled,MessageService messages) {
        return messages.get(enabled ? "admin.feature-enabled" : "admin.feature-disabled");
    }

    private boolean clear(final CommandSender sender,String[] args) {
        if (args.length < 2) {
            plugin.send(sender,"general.invalid-argument");
            return true;
        }
        String playerName = args[1];
        UUID playerId = null;
        Player online = Bukkit.getPlayerExact(playerName);
        if (online != null) {
            playerId = online.getUniqueId();
            playerName = online.getName();
        } else {
            playerId = plugin.getTitleService().findPlayerIdByName(playerName);
            if (playerId == null) {
                OfflinePlayer offline = Bukkit.getOfflinePlayer(args[1]);
                if (offline != null && offline.getUniqueId() != null) {
                    playerId = offline.getUniqueId();
                    if (offline.getName() != null) {
                        playerName = offline.getName();
                    }
                }
            }
        }
        if (playerId == null) {
            Map<String,Object> values = new LinkedHashMap<String,Object>();
            values.put("player",args[1]);
            plugin.send(sender,"general.player-not-found",values);
            return true;
        }
        final Map<String,Object> values = new LinkedHashMap<String,Object>();
        values.put("player",playerName);
        plugin.send(sender,"admin.clear-started",values);
        final String resolvedName = playerName;
        plugin.getTitleService().clearPlayer(playerId,resolvedName,new TitleServiceImpl.ClearCallback() {
            @Override
            public void onComplete(final boolean persisted) {
                plugin.runSync(new Runnable() {
                    @Override
                    public void run() {
                        plugin.send(sender,persisted ? "admin.clear-success" : "admin.clear-failed",values);
                    }
                });
            }
        });
        return true;
    }

    private void sendUsage(CommandSender sender) {
        for (String line : plugin.messageLines("admin.usage",new LinkedHashMap<String,Object>())) {
            sender.sendMessage(line);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args) {
        List<String> result = new ArrayList<String>();
        if (args.length == 1) {
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    result.add(sub);
                }
            }
            return result;
        }
        if (args.length == 2 && "clear".equalsIgnoreCase(args[0])) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT)
                        .startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    result.add(player.getName());
                }
            }
        }
        return result;
    }
}
