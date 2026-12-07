package org.moboxmc.MoBoxGame.Title.API;

import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * 通过 Bukkit ServicesManager 获取 TitleApi。
 */
public final class TitleApiProvider {
    private TitleApiProvider() {
    }

    public static TitleApi get() {
        RegisteredServiceProvider<TitleApi> registration =
                Bukkit.getServicesManager().getRegistration(TitleApi.class);
        return registration == null ? null : registration.getProvider();
    }
}