package org.moboxmc.MoBoxGame.Title.API;

/**
 * 头衔切换同步返回结果。
 *
 * <p>SUCCESS 表示内存选择已更新，MySQL 写入由插件异步完成；
 * 写入失败时会保留缓存并自动重试。</p>
 */
public final class TitleOperationResult {
    private final TitleOperationCode code;
    private final TitleView title;

    public TitleOperationResult(TitleOperationCode code, TitleView title) {
        if (code == null) {
            throw new IllegalArgumentException("结果代码不能为空");
        }
        this.code = code;
        this.title = title;
    }

    public TitleOperationCode getCode() {
        return code;
    }

    public TitleView getTitle() {
        return title;
    }

    public boolean isSuccess() {
        return code == TitleOperationCode.SUCCESS;
    }
}