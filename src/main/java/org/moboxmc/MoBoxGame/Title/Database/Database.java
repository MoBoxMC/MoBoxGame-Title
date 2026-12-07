package org.moboxmc.MoBoxGame.Title.Database;

import org.moboxmc.MoBoxGame.Lib.Platform.LibLogger;
import org.moboxmc.MoBoxGame.Title.Config.DatabaseSettings;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * MySQL 生命周期与连接池持有者。
 */
public final class Database {
    private final DatabaseSettings settings;
    private final LibLogger logger;
    private final JdbcConnectionPool pool;
    private final AtomicBoolean available;
    private final AtomicLong lastFailureAt;
    private volatile String lastError;

    public Database(DatabaseSettings settings, LibLogger logger) {
        if (settings == null || logger == null) {
            throw new IllegalArgumentException("数据库配置和日志接口不能为空");
        }
        this.settings = settings;
        this.logger = logger;
        this.pool = new JdbcConnectionPool(settings);
        this.available = new AtomicBoolean(false);
        this.lastFailureAt = new AtomicLong(0L);
        this.lastError = "";
    }

    /**
     * 在插件数据库线程执行初始化，不占用服务器主线程。
     */
    public void initialize() {
        Connection connection = null;
        Statement statement = null;
        try {
            pool.loadDriver();
            connection = pool.borrow();
            if (settings.isAutoCreateTables()) {
                createTables(connection);
            }
            verifyTable(connection);
            if (available.compareAndSet(false,true)) {
                logger.info("MoBoxGame-Title MySQL 已连接，目标 " + settings.safeDescription());
            }
            lastError = "";
        } catch (Exception e) {
            markFailure("MySQL 初始化失败：" + e.getMessage(),e);
        } finally {
            close(statement);
            pool.release(connection);
        }
    }

    private void createTables(Connection connection) throws SQLException {
        Statement statement = null;
        try {
            statement = connection.createStatement();
            String table = settings.getSelectionTable();
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + table + "` ("
                    + "`player_uuid` CHAR(36) NOT NULL,"
                    + "`player_name` VARCHAR(32) NOT NULL DEFAULT '',"
                    + "`title_id` VARCHAR(32) NOT NULL,"
                    + "`updated_at` BIGINT NOT NULL,"
                    + "PRIMARY KEY (`player_uuid`),"
                    + "KEY `idx_title_id` (`title_id`),"
                    + "KEY `idx_updated_at` (`updated_at`)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8");
        } finally {
            close(statement);
        }
    }

    private void verifyTable(Connection connection) throws SQLException {
        Statement statement = null;
        ResultSet result = null;
        try {
            statement = connection.createStatement();
            result = statement.executeQuery("SELECT `title_id` FROM `"
                    + settings.getSelectionTable() + "` LIMIT 1");
        } finally {
            close(result);
            close(statement);
        }
    }

    public Connection borrow() throws SQLException {
        return pool.borrow();
    }

    public void release(Connection connection) {
        pool.release(connection);
    }

    public boolean isAvailable() {
        return available.get();
    }

    public void markSuccess() {
        if (available.compareAndSet(false,true)) {
            logger.info("MoBoxGame-Title MySQL 已恢复连接");
        }
    }

    public void markFailure(String message,Throwable throwable) {
        available.set(false);
        lastFailureAt.set(System.currentTimeMillis());
        lastError = message == null ? "" : message;
        logger.warn(message == null ? "MoBoxGame-Title MySQL 操作失败" : message);
        if (throwable != null && logger.isDebug()) {
            logger.error("MoBoxGame-Title MySQL 详细错误",throwable);
        }
    }

    public long getLastFailureAt() {
        return lastFailureAt.get();
    }

    public String getLastError() {
        return lastError;
    }

    public DatabaseSettings getSettings() {
        return settings;
    }

    public void close() {
        pool.close();
        available.set(false);
    }

    private static void close(ResultSet result) {
        if (result == null) {
            return;
        }
        try {
            result.close();
        } catch (SQLException ignored) {
            //关闭失败不影响主流程
        }
    }

    private static void close(Statement statement) {
        if (statement == null) {
            return;
        }
        try {
            statement.close();
        } catch (SQLException ignored) {
            //关闭失败不影响主流程
        }
    }
}