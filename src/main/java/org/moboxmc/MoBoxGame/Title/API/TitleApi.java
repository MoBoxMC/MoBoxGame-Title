package org.moboxmc.MoBoxGame.Title.API;

import java.util.List;
import java.util.UUID;

/**
 * MoBoxGame-Title 稳定公共 API。
 *
 * <p>其他插件应通过 Bukkit ServicesManager 或 {@link TitleApiProvider#get()} 获取本接口。
 * 查询只读取内存缓存，不会在主线程访问 MySQL。切换操作立即更新缓存，并把持久化工作
 * 交给插件数据库线程。</p>
 */
public interface TitleApi {
    /** API 版本。公共方法发生不兼容变更时递增。 */
    String API_VERSION = "1";

    /** 按 ID 查找头衔定义，未知 ID 返回 null。 */
    TitleView getTitle(String titleId);

    /** 返回全部已配置头衔，按优先级从高到低排序。 */
    List<TitleView> getTitles();

    /** 返回玩家当前头衔；玩家尚未进入缓存时返回默认头衔。 */
    TitleView getCurrent(UUID playerId);

    /** 返回玩家当前已解锁头衔，按优先级从高到低排序。 */
    List<TitleView> getUnlocked(UUID playerId);

    /**
     * 切换玩家当前头衔。
     *
     * <p>只允许切换到已解锁头衔。成功结果只代表内存缓存已更新，
     * MySQL 写入在后台异步执行并在失败时重试。</p>
     */
    TitleOperationResult setTitle(UUID playerId, String titleId);

    /**
     * 异步刷新玩家的 LuckPerms 解锁状态和 MySQL 选择记录。
     *
     * @return true 表示刷新任务已排队；false 表示插件正在关闭
     */
    boolean refresh(UUID playerId);
}