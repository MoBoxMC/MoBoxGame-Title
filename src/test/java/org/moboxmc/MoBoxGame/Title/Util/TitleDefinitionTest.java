package org.moboxmc.MoBoxGame.Title.Util;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Message.ColorCode;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;
import org.moboxmc.MoBoxGame.Title.Config.TitleCatalog;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;

import java.net.URL;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 头衔展示文本测试。
 */
public class TitleDefinitionTest {
    @Test
    public void coloredPrefixAndPlainNameAreSeparated() throws Exception {
        TitleCatalog catalog = catalog();
        assertEquals("VIP+",catalog.getDefinition("vip_plus").getDisplayName());
        assertEquals("\u00a76[VIP+]" + " ",catalog.getDefinition("vip_plus").getColoredPrefix());
        assertEquals("\u00a76",catalog.getDefinition("vip_plus").getColoredColor());
    }

    @Test
    public void colorCodeSupportsSectionAndAmpersand() {
        assertEquals("\u00a7c管理员",ColorCode.translate("&c管理员"));
        assertEquals("VIP",ColorCode.strip("\u00a76VIP"));
    }

    private TitleCatalog catalog() throws Exception {
        URL url = getClass().getClassLoader().getResource("moboxgame/title/config.yml");
        assertTrue(url != null);
        return TitleSettings.load(new YamlConfig(Paths.get(url.toURI()))).getCatalog();
    }
}