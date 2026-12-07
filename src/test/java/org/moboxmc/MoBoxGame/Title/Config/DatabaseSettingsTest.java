package org.moboxmc.MoBoxGame.Title.Config;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.MapConfig;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;

import java.net.URL;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * MySQL 配置与敏感信息输出测试。
 */
public class DatabaseSettingsTest {
    @Test
    public void defaultMysqlSettingsAreValid() throws Exception {
        URL url = getClass().getClassLoader().getResource("moboxgame/title/mysql.yml");
        assertNotNull(url);
        DatabaseSettings settings = DatabaseSettings.load(new YamlConfig(Paths.get(url.toURI())));

        assertEquals("moboxgame_title_",settings.getTablePrefix());
        assertEquals("moboxgame_title_selections",settings.getSelectionTable());
        assertEquals(4,settings.getPoolMaxSize());
        assertTrue(settings.isAutoCreateTables());
        assertTrue(settings.getJdbcUrl().startsWith("jdbc:mysql://127.0.0.1:3306/moboxgame"));
    }

    @Test
    public void safeDescriptionNeverContainsPassword() {
        Map<String,Object> values = new LinkedHashMap<String,Object>();
        values.put("config-version",1);
        values.put("host","127.0.0.1");
        values.put("port",3306);
        values.put("database","moboxgame");
        values.put("username","title_user");
        values.put("password","secret-password");
        values.put("table-prefix","mg_title_");
        DatabaseSettings settings = DatabaseSettings.load(new MapConfig(values));

        String description = settings.safeDescription();
        assertFalse(description.contains("secret-password"));
        assertFalse(description.contains("title_user"));
        assertTrue(description.contains("mg_title_selections"));
    }
}