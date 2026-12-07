package org.moboxmc.MoBoxGame.Title;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.Config;
import org.moboxmc.MoBoxGame.Lib.Config.ConfigTemplate;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfigService;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 插件描述、内置资源和首次释放测试。
 */
public class TitleResourceTest {
    @Test
    public void pluginDescriptorDeclaresCommandsAndPermissions() throws Exception {
        YamlConfig plugin = new YamlConfig(resourcePath("plugin.yml"));

        assertEquals("MoBoxGame-Title",plugin.getString("name",""));
        assertEquals("org.moboxmc.MoBoxGame.Title.MoBoxGameTitle",plugin.getString("main",""));
        assertTrue(plugin.getStringList("depend").contains("MoBoxGame-Lib"));
        assertTrue(plugin.getStringList("softdepend").contains("LuckPerms"));
        assertTrue(plugin.getStringList("softdepend").contains("PlaceholderAPI"));
        assertTrue(plugin.getStringList("softdepend").contains("MoBoxGame-Tab"));
        assertTrue(plugin.getStringList("commands.titles.aliases").contains("title"));
        assertTrue(plugin.getStringList("commands.titleadmin.aliases").contains("titlesadmin"));
        assertTrue(plugin.getSection("permissions").asMap().containsKey("moboxgame.title.use"));
        assertTrue(plugin.getSection("permissions").asMap().containsKey("moboxgame.title.admin.reload"));
        assertTrue(plugin.getSection("permissions").asMap().containsKey("moboxgame.title.rank.admin"));
    }

    @Test
    public void allReleaseResourcesExist() throws Exception {
        assertNotNull(getClass().getClassLoader().getResource("moboxgame/title/config.yml"));
        assertNotNull(getClass().getClassLoader().getResource("moboxgame/title/messages.yml"));
        assertNotNull(getClass().getClassLoader().getResource("moboxgame/title/mysql.yml"));
        assertNotNull(getClass().getClassLoader().getResource("moboxgame/title/schema.sql"));
    }

    @Test
    public void firstReleaseDoesNotOverwriteExistingFile() throws Exception {
        Path directory = Files.createTempDirectory("moboxgame-title-resource-");
        Path config = directory.resolve("config.yml");
        try {
            Files.write(config,"custom-key: true\n".getBytes(StandardCharsets.UTF_8));
            boolean copied = ConfigTemplate.copyIfMissing(config,"moboxgame/title/config.yml");
            assertFalse(copied);
            String text = new String(Files.readAllBytes(config),StandardCharsets.UTF_8);
            assertTrue(text.contains("custom-key"));
            assertFalse(text.contains("config-version"));
        } finally {
            Files.deleteIfExists(config);
            Files.deleteIfExists(directory);
        }
    }

    @Test
    public void unknownKeysRemainAfterConfigReload() throws Exception {
        Path directory = Files.createTempDirectory("moboxgame-title-reload-");
        try {
            YamlConfigService service = new YamlConfigService(directory,
                    "moboxgame/title/config.yml","moboxgame/title/messages.yml");
            Config config = service.getConfig();
            assertTrue(config.contains("titles.admin"));
            Path configPath = directory.resolve("config.yml");
            String original = new String(Files.readAllBytes(configPath),StandardCharsets.UTF_8);
            Files.write(configPath,(original + "\nunknown-custom-key: \"keep-me\"\n")
                    .getBytes(StandardCharsets.UTF_8));
            service.reload();
            assertEquals("keep-me",service.getConfig().getString("unknown-custom-key",""));
            assertTrue(new String(Files.readAllBytes(configPath),StandardCharsets.UTF_8)
                    .contains("unknown-custom-key"));
        } finally {
            delete(directory.resolve("config.yml"));
            delete(directory.resolve("messages.yml"));
            delete(directory);
        }
    }

    private Path resourcePath(String resource) throws Exception {
        URL url = getClass().getClassLoader().getResource(resource);
        assertNotNull("缺少资源：" + resource,url);
        return Paths.get(url.toURI());
    }

    private void delete(Path path) throws Exception {
        Files.deleteIfExists(path);
    }
}