package org.moboxmc.MoBoxGame.Title.Config;

import org.moboxmc.MoBoxGame.Lib.Config.Config;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;

import java.io.IOException;
import java.nio.file.Path;

/**
 * 本插件自管 config.yml 与 messages.yml 的首次释放和重载。
 *
 * <p>资源读取统一交给 {@link PluginResourceService}，避免通过共享 Lib
 * 类加载器读取资源时受到插件隔离限制。</p>
 */
public final class PluginConfigService {
    private final PluginResourceService resources;
    private final String messagesResource;
    private YamlConfig config;
    private YamlConfig messages;
    private Path messagesPath;

    public PluginConfigService(PluginResourceService resources,String configResource,
                               String messagesResource) throws IOException {
        if (resources == null) {
            throw new IllegalArgumentException("插件资源服务不能为空");
        }
        this.resources = resources;
        this.messagesResource = messagesResource;
        Path configPath = resources.getDataDirectory().resolve("config.yml");
        resources.copyIfMissing(configResource,configPath);
        this.config = new YamlConfig(configPath);
        this.messagesPath = resolveMessagesPath(config.getString("messages.file","messages.yml"));
        resources.copyIfMissing(messagesResource,this.messagesPath);
        this.messages = new YamlConfig(this.messagesPath);
    }

    private Path resolveMessagesPath(String fileName) {
        return resources.resolveDataFile(fileName,"messages.yml");
    }

    public Config getConfig() {
        return config;
    }

    public Config getMessages() {
        return messages;
    }

    public Path getDataDirectory() {
        return resources.getDataDirectory();
    }

    public void reload() throws IOException {
        this.config.reload();
        Path newMessagesPath = resolveMessagesPath(config.getString("messages.file","messages.yml"));
        this.resources.copyIfMissing(messagesResource,newMessagesPath);
        if (!newMessagesPath.equals(messagesPath)) {
            this.messagesPath = newMessagesPath;
            this.messages = new YamlConfig(newMessagesPath);
        } else {
            this.messages.reload();
        }
    }
}