package org.moboxmc.MoBoxGame.Title;

import org.junit.Test;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;
import org.moboxmc.MoBoxGame.Title.Config.PluginConfigService;
import org.moboxmc.MoBoxGame.Title.Config.PluginResourceService;

import java.io.InputStream;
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
 * 插件描述、内置资源与插件自身资源释放测试。
 */
public class TitleResourceTest {
    private static final String CONFIG_RESOURCE = "moboxgame/title/config.yml";
    private static final String MESSAGES_RESOURCE = "moboxgame/title/messages.yml";
    private static final String MYSQL_RESOURCE = "moboxgame/title/mysql.yml";
    private static final String SCHEMA_RESOURCE = "moboxgame/title/schema.sql";

    @Test
    public void pluginDescriptorDeclaresCommandsAndPermissions() throws Exception {
        YamlConfig plugin = new YamlConfig(resourcePath("plugin.yml"));

        assertEquals("MoBoxGame-Title",plugin.getString("name",""));
        assertEquals("org.moboxmc.MoBoxGame.Title.MoBoxGameTitle",plugin.getString("main",""));
        assertEquals("0.4.0",plugin.getString("version",""));
        assertTrue(plugin.getStringList("depend").contains("MoBoxGame-Lib"));
        assertTrue(plugin.getStringList("softdepend").contains("LuckPerms"));
        assertTrue(plugin.getStringList("softdepend").contains("PlaceholderAPI"));
        assertTrue(plugin.getStringList("softdepend").contains("MoBoxGame-Menu"));
        assertTrue(plugin.getStringList("softdepend").contains("MoBoxGame-Tab"));
        assertTrue(plugin.getStringList("commands.titles.aliases").contains("title"));
        assertTrue(plugin.getStringList("commands.titleadmin.aliases").contains("titlesadmin"));
        assertTrue(plugin.getSection("permissions").asMap().containsKey("moboxgame.title.use"));
        assertTrue(plugin.getSection("permissions").asMap().containsKey("moboxgame.title.admin.reload"));
        assertTrue(plugin.getSection("permissions").asMap().containsKey("moboxgame.title.rank.admin"));
    }

    @Test
    public void allReleaseResourcesExist() throws Exception {
        assertNotNull(getClass().getClassLoader().getResource(CONFIG_RESOURCE));
        assertNotNull(getClass().getClassLoader().getResource(MESSAGES_RESOURCE));
        assertNotNull(getClass().getClassLoader().getResource(MYSQL_RESOURCE));
        assertNotNull(getClass().getClassLoader().getResource(SCHEMA_RESOURCE));
        YamlConfig config = new YamlConfig(resourcePath(CONFIG_RESOURCE));
        assertFalse(config.getBoolean("features.particles.enabled",true));
        assertFalse(config.getBoolean("features.buffs.enabled",true));
        assertTrue(config.contains("titles.player"));
        String[] vipTitles = {"vip","vip_plus","svip","svip_plus","mvp","mvp_plus"};
        for (String title : vipTitles) {
            assertTrue("缺少默认 VIP 粒子配置：" + title,
                    config.contains("titles." + title + ".particles"));
            assertEquals("DUST",config.getString("titles." + title + ".particles.type",""));
            assertEquals("head",config.getString("titles." + title + ".particles.location",""));
        }
        YamlConfig messages = new YamlConfig(resourcePath(MESSAGES_RESOURCE));
        assertTrue(messages.contains("admin.status"));
        assertTrue(messages.contains("admin.feature-enabled"));
        assertTrue(messages.contains("admin.reload-warnings"));
        assertTrue(messages.contains("menu.unavailable"));
        assertTrue(messages.contains("menu.page-lore"));
    }

    @Test
    public void firstStartReleasesAllResourcesWithoutExistingDataDirectory() throws Exception {
        Path parent = Files.createTempDirectory("moboxgame-title-first-start-");
        Path dataDirectory = parent.resolve("plugins").resolve("MoBoxGame-Title");
        try {
            assertFalse(Files.exists(dataDirectory));
            PluginResourceService resources = resources(dataDirectory);
            PluginConfigService configService = new PluginConfigService(resources,
                    CONFIG_RESOURCE,MESSAGES_RESOURCE);
            resources.copyIfMissing(MYSQL_RESOURCE,dataDirectory.resolve("mysql.yml"));
            resources.copyIfMissing(SCHEMA_RESOURCE,dataDirectory.resolve("schema.sql"));

            assertTrue(Files.isRegularFile(dataDirectory.resolve("config.yml")));
            assertTrue(Files.isRegularFile(dataDirectory.resolve("messages.yml")));
            assertTrue(Files.isRegularFile(dataDirectory.resolve("mysql.yml")));
            assertTrue(Files.isRegularFile(dataDirectory.resolve("schema.sql")));
            assertEquals(1,configService.getConfig().getInt("config-version",-1));
            assertTrue(configService.getMessages().contains("menu.title"));
            assertTrue(Files.size(dataDirectory.resolve("schema.sql")) > 0L);
        } finally {
            deleteTree(parent);
        }
    }

    @Test
    public void prepopulatedResourcesAreNeverOverwritten() throws Exception {
        Path dataDirectory = Files.createTempDirectory("moboxgame-title-prepopulated-");
        try {
            Files.createDirectories(dataDirectory);
            String configText = "config-version: 1\nmessages:\n  file: \"messages.yml\"\n";
            String messagesText = "prefix: \"custom\"\n";
            String mysqlText = "custom-mysql: true\n";
            String schemaText = "-- custom schema\n";
            Files.write(dataDirectory.resolve("config.yml"),configText.getBytes(StandardCharsets.UTF_8));
            Files.write(dataDirectory.resolve("messages.yml"),messagesText.getBytes(StandardCharsets.UTF_8));
            Files.write(dataDirectory.resolve("mysql.yml"),mysqlText.getBytes(StandardCharsets.UTF_8));
            Files.write(dataDirectory.resolve("schema.sql"),schemaText.getBytes(StandardCharsets.UTF_8));

            PluginResourceService resources = resources(dataDirectory);
            boolean configCopied = resources.copyIfMissing(CONFIG_RESOURCE,
                    dataDirectory.resolve("config.yml"));
            boolean messagesCopied = resources.copyIfMissing(MESSAGES_RESOURCE,
                    dataDirectory.resolve("messages.yml"));
            boolean mysqlCopied = resources.copyIfMissing(MYSQL_RESOURCE,
                    dataDirectory.resolve("mysql.yml"));
            boolean schemaCopied = resources.copyIfMissing(SCHEMA_RESOURCE,
                    dataDirectory.resolve("schema.sql"));
            PluginConfigService configService = new PluginConfigService(resources,
                    CONFIG_RESOURCE,MESSAGES_RESOURCE);

            assertFalse(configCopied);
            assertFalse(messagesCopied);
            assertFalse(mysqlCopied);
            assertFalse(schemaCopied);
            assertEquals(configText,read(dataDirectory.resolve("config.yml")));
            assertEquals(messagesText,read(dataDirectory.resolve("messages.yml")));
            assertEquals(mysqlText,read(dataDirectory.resolve("mysql.yml")));
            assertEquals(schemaText,read(dataDirectory.resolve("schema.sql")));
            assertEquals("custom",configService.getMessages().getString("prefix",""));
        } finally {
            deleteTree(dataDirectory);
        }
    }

    @Test
    public void unknownKeysRemainAfterConfigReload() throws Exception {
        Path directory = Files.createTempDirectory("moboxgame-title-reload-");
        try {
            PluginResourceService resources = resources(directory);
            PluginConfigService service = new PluginConfigService(resources,
                    CONFIG_RESOURCE,MESSAGES_RESOURCE);
            assertTrue(service.getConfig().contains("titles.admin"));
            Path configPath = directory.resolve("config.yml");
            String original = read(configPath);
            Files.write(configPath,(original + "\nunknown-custom-key: \"keep-me\"\n")
                    .getBytes(StandardCharsets.UTF_8));
            service.reload();
            assertEquals("keep-me",service.getConfig().getString("unknown-custom-key",""));
            assertTrue(read(configPath).contains("unknown-custom-key"));
        } finally {
            deleteTree(directory);
        }
    }

    private PluginResourceService resources(Path dataDirectory) {
        return new PluginResourceService(dataDirectory,new PluginResourceService.ResourceProvider() {
            @Override
            public InputStream open(String resourcePath) {
                return getClass().getClassLoader().getResourceAsStream(resourcePath);
            }
        });
    }

    private Path resourcePath(String resource) throws Exception {
        URL url = getClass().getClassLoader().getResource(resource);
        assertNotNull("缺少资源：" + resource,url);
        return Paths.get(url.toURI());
    }

    private String read(Path path) throws Exception {
        return new String(Files.readAllBytes(path),StandardCharsets.UTF_8);
    }

    private void deleteTree(Path root) throws Exception {
        if (root == null || !Files.exists(root)) {
            return;
        }
        if (Files.isDirectory(root)) {
            java.io.File[] files = root.toFile().listFiles();
            if (files != null) {
                for (java.io.File file : files) {
                    deleteTree(file.toPath());
                }
            }
        }
        Files.deleteIfExists(root);
    }
}
