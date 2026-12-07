package org.moboxmc.MoBoxGame.Title.Config;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 使用本插件自身 ClassLoader 释放内置资源。
 *
 * <p>生产环境固定通过 {@link JavaPlugin#getResource(String)} 读取资源，
 * 不依赖 MoBoxGame-Lib 的资源释放实现。只在目标文件不存在时写入，
 * 已有文件绝不覆盖。</p>
 */
public final class PluginResourceService {
    /**
     * 测试可注入资源读取器，生产实现直接代理 JavaPlugin#getResource。
     */
    public interface ResourceProvider {
        InputStream open(String resourcePath) throws IOException;
    }

    private final Path dataDirectory;
    private final ResourceProvider provider;

    public PluginResourceService(JavaPlugin plugin) {
        this(plugin.getDataFolder().toPath(),new ResourceProvider() {
            private final JavaPlugin source = plugin;

            @Override
            public InputStream open(String resourcePath) {
                return source.getResource(resourcePath);
            }
        });
    }

    public PluginResourceService(Path dataDirectory,ResourceProvider provider) {
        if (dataDirectory == null) {
            throw new IllegalArgumentException("插件数据目录不能为空");
        }
        if (provider == null) {
            throw new IllegalArgumentException("资源读取器不能为空");
        }
        this.dataDirectory = dataDirectory.toAbsolutePath().normalize();
        this.provider = provider;
    }

    /**
     * 目标不存在时从本插件 JAR 复制资源。
     *
     * @return true 表示本次成功释放；false 表示目标已经存在
     */
    public boolean copyIfMissing(String resourcePath,Path target) throws IOException {
        if (resourcePath == null || resourcePath.trim().isEmpty()) {
            throw new IllegalArgumentException("资源路径不能为空");
        }
        Path resolved = resolveTarget(target);
        if (Files.exists(resolved)) {
            return false;
        }
        Path parent = resolved.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        InputStream input = provider.open(resourcePath);
        if (input == null) {
            throw new IOException("找不到插件内置资源：" + resourcePath);
        }
        try {
            Files.copy(input,resolved);
            return true;
        } catch (FileAlreadyExistsException ignored) {
            //并发启动或外部预置已创建目标文件时保持原文件不变
            return false;
        } finally {
            try {
                input.close();
            } catch (IOException ignored) {
                //关闭失败不覆盖调用方异常
            }
        }
    }

    public Path resolveTarget(Path target) {
        if (target == null) {
            throw new IllegalArgumentException("资源目标路径不能为空");
        }
        Path resolved = target.isAbsolute()
                ? target.toAbsolutePath().normalize() : dataDirectory.resolve(target).normalize();
        if (!resolved.startsWith(dataDirectory)) {
            throw new IllegalArgumentException("资源目标必须位于插件数据目录内：" + target);
        }
        return resolved;
    }

    public Path resolveDataFile(String fileName,String fallback) {
        String value = fileName == null || fileName.trim().isEmpty() ? fallback : fileName.trim();
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("数据文件名不能为空");
        }
        return resolveTarget(dataDirectory.resolve(value));
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }
}