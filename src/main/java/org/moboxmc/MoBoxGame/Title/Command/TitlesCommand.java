package org.moboxmc.MoBoxGame.Title.Command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.moboxmc.MoBoxGame.Title.Config.TitlePermissions;
import org.moboxmc.MoBoxGame.Title.MoBoxGameTitle;

import java.util.Collections;
import java.util.List;

/**
 * /titles 与 /title 菜单命令。
 */
public final class TitlesCommand implements CommandExecutor, TabCompleter {
    private final MoBoxGameTitle plugin;

    public TitlesCommand(MoBoxGameTitle plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender,Command command,String commandLabel,String[] args) {
        if (!(sender instanceof Player)) {
            plugin.send(sender,"general.player-only");
            return true;
        }
        Player player = (Player) sender;
        if (!player.hasPermission(TitlePermissions.USE)) {
            plugin.send(player,"general.no-permission");
            return true;
        }
        plugin.getMenuService().open(player);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args) {
        return Collections.emptyList();
    }
}