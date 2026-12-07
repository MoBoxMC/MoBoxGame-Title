package org.moboxmc.MoBoxGame.Title.Integration;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.moboxmc.MoBoxGame.Title.API.TitleView;
import org.moboxmc.MoBoxGame.Title.MoBoxGameTitle;
import org.moboxmc.MoBoxGame.Title.Service.TitleServiceImpl;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.UUID;

/**
 * PlaceholderAPI 头衔占位符扩展。
 *
 * <p>提供 %moboxgame_title%、%moboxgame_title_colored%、%moboxgame_title_id%、
 * %moboxgame_title_source% 与 %moboxgame_title_priority%。为了与现有
 * MoBoxGame-Points 共用 moboxgame 标识符，同时转发它的 points 两个变量。</p>
 */
public final class PlaceholderApiHook extends PlaceholderExpansion {
    private static final String POINTS_API =
            "org.moboxmc.MoBoxGame.Points.API.PointsApi";
    private final MoBoxGameTitle plugin;

    public PlaceholderApiHook(MoBoxGameTitle plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("插件不能为空");
        }
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "moboxgame";
    }

    @Override
    public String getAuthor() {
        return "MoBoxMC";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player,String params) {
        TitleServiceImpl service = plugin.getTitleService();
        if (service == null) {
            return null;
        }
        UUID playerId = player == null ? null : player.getUniqueId();
        TitleView title = service.getCurrent(playerId);
        String key = params == null ? "" : params.toLowerCase(Locale.ROOT);
        if (key.isEmpty() || "title".equals(key)) {
            return title == null ? "" : title.getDisplayName();
        }
        if ("title_colored".equals(key) || "title_prefix".equals(key)) {
            return title == null ? "" : title.getColoredPrefix();
        }
        if ("title_id".equals(key)) {
            return title == null ? "" : title.getId();
        }
        if ("title_source".equals(key)) {
            return title == null ? "" : title.getSource();
        }
        if ("title_priority".equals(key)) {
            return title == null ? "" : String.valueOf(title.getPriority());
        }
        if ("points".equals(key) || "points_formatted".equals(key) || "formatted".equals(key)) {
            return resolvePoints(playerId,key);
        }
        return null;
    }

    private String resolvePoints(UUID playerId,String key) {
        if (playerId == null) {
            return "0";
        }
        Object api = findPointsApi();
        if (api == null) {
            return null;
        }
        try {
            if ("formatted".equals(key) || "points_formatted".equals(key)) {
                Method getBalance = api.getClass().getMethod("getBalance",UUID.class);
                Object balance = getBalance.invoke(api,playerId);
                Method format = api.getClass().getMethod("formatPoints",long.class);
                return String.valueOf(format.invoke(api,((Number)balance).longValue()));
            }
            Method getBalance = api.getClass().getMethod("getBalance",UUID.class);
            Object balance = getBalance.invoke(api,playerId);
            return String.valueOf(((Number)balance).longValue());
        } catch (Exception ignored) {
            return null;
        }
    }

    private Object findPointsApi() {
        for (Class<?> serviceClass : Bukkit.getServicesManager().getKnownServices()) {
            if (!POINTS_API.equals(serviceClass.getName())) {
                continue;
            }
            RegisteredServiceProvider<?> registration =
                    Bukkit.getServicesManager().getRegistration(serviceClass);
            return registration == null ? null : registration.getProvider();
        }
        return null;
    }

    public boolean unregisterHook() {
        return unregister();
    }
}