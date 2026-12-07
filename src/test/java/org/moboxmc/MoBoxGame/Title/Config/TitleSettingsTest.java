package org.moboxmc.MoBoxGame.Title.Config;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;

import java.net.URL;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 默认配置和头衔排序测试。
 */
public class TitleSettingsTest {
    @Test
    public void defaultConfigLoadsAllRequiredTitles() throws Exception {
        TitleSettings settings = TitleSettings.load(config("moboxgame/title/config.yml"));
        TitleCatalog catalog = settings.getCatalog();

        assertEquals(1,settings.getConfigVersion());
        assertEquals("player",catalog.getDefaultTitleId());
        assertEquals(8,catalog.asList().size());
        assertEquals("玩家",catalog.getDefinition("player").getDisplayName());
        assertEquals("vip",catalog.getDefinition("vip").getGroup());
        assertEquals("vip+",catalog.getDefinition("vip_plus").getGroup());
        assertEquals("svip+",catalog.getDefinition("svip_plus").getGroup());
        assertEquals("mvp+",catalog.getDefinition("mvp_plus").getGroup());
        assertTrue(catalog.getDefinition("player").isAlwaysUnlocked());
    }

    @Test
    public void requiredColorsAndPriorityAreConfigured() throws Exception {
        TitleCatalog catalog = TitleSettings.load(config("moboxgame/title/config.yml")).getCatalog();

        assertEquals("&a",catalog.getDefinition("player").getColor());
        assertEquals("&9",catalog.getDefinition("vip").getColor());
        assertEquals("&6",catalog.getDefinition("vip_plus").getColor());
        assertEquals("&c",catalog.getDefinition("svip").getColor());
        assertEquals("&9",catalog.getDefinition("svip_plus").getColor());
        assertEquals("&6",catalog.getDefinition("mvp").getColor());
        assertEquals("&6",catalog.getDefinition("mvp_plus").getColor());
        assertEquals("&c",catalog.getDefinition("admin").getColor());
        assertTrue(catalog.getDefinition("admin").getPriority()
                > catalog.getDefinition("mvp_plus").getPriority());
        assertEquals("admin",catalog.asList().get(0).getId());
    }

    @Test
    public void menuAndIntegrationSettingsAreReadable() throws Exception {
        TitleSettings settings = TitleSettings.load(config("moboxgame/title/config.yml"));

        assertTrue(settings.isApplyDisplayName());
        assertFalse(settings.isApplyPlayerListName());
        assertTrue(settings.isLuckPermsEnabled());
        assertEquals(54,settings.getMenuSettings().getSize());
        assertEquals(49,settings.getMenuSettings().getCloseSlot());
        assertEquals("BARRIER",settings.getMenuSettings().getCloseMaterial());
    }

    private YamlConfig config(String resource) throws Exception {
        URL url = getClass().getClassLoader().getResource(resource);
        assertNotNull("缺少资源：" + resource,url);
        return new YamlConfig(Paths.get(url.toURI()));
    }
}