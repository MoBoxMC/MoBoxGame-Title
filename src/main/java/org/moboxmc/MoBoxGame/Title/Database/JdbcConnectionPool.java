package org.moboxmc.MoBoxGame.Title.Database;

import org.moboxmc.MoBoxGame.Title.Config.DatabaseSettings;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 轻量固定上限 JDBC 连接池。
 *
 * <p>所有连接只允许在插件数据库线程使用，避免主线程访问 MySQL。</p>
 */
public final class JdbcConnectionPool {
    private final DatabaseSettings settings;
    private final BlockingQueue<Connection> idle;
    private final AtomicInteger total;
    private volatile boolean closed;

    public JdbcConnectionPool(DatabaseSettings settings) {
        if (settings == null) {
            throw new IllegalArgumentException("数据库配置不能为空");
        }
        this.settings = settings;
        this.idle = new LinkedBlockingQueue<Connection>();
        this.total = new AtomicInteger();
        this.closed = false;
    }

    public void loadDriver() throws ClassNotFoundException {
        Class.forName("com.mysql.jdbc.Driver");
    }

    public Connection borrow() throws SQLException {
        long deadline = System.currentTimeMillis() + settings.getBorrowTimeoutMillis();
        while (true) {
            if (closed) {
                throw new SQLException("数据库连接池已关闭");
            }
            Connection idleConnection = idle.poll();
            if (idleConnection != null) {
                if (isUsable(idleConnection)) {
                    return idleConnection;
                }
                total.decrementAndGet();
                closeQuietly(idleConnection);
                continue;
            }

            if (total.incrementAndGet() <= settings.getPoolMaxSize()) {
                try {
                    return DriverManager.getConnection(settings.getJdbcUrl(),buildProperties());
                } catch (SQLException e) {
                    total.decrementAndGet();
                    throw e;
                }
            }
            total.decrementAndGet();

            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0L) {
                throw new SQLException("等待 MySQL 连接超时，连接池上限 " + settings.getPoolMaxSize());
            }
            try {
                Connection waited = idle.poll(remaining,TimeUnit.MILLISECONDS);
                if (waited != null) {
                    if (isUsable(waited)) {
                        return waited;
                    }
                    total.decrementAndGet();
                    closeQuietly(waited);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new SQLException("等待 MySQL 连接被中断",e);
            }
        }
    }

    private boolean isUsable(Connection connection) {
        try {
            if (connection.isClosed()) {
                return false;
            }
            try {
                return connection.isValid(2);
            } catch (SQLFeatureNotSupportedException ignored) {
                return true;
            }
        } catch (SQLException e) {
            return false;
        }
    }

    public void release(Connection connection) {
        if (connection == null) {
            return;
        }
        boolean reusable = !closed;
        if (reusable) {
            try {
                reusable = !connection.isClosed() && connection.getAutoCommit();
            } catch (SQLException e) {
                reusable = false;
            }
        }
        if (reusable && idle.offer(connection)) {
            return;
        }
        closeQuietly(connection);
        total.decrementAndGet();
    }

    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        List<Connection> pending = new ArrayList<Connection>();
        idle.drainTo(pending);
        for (Connection connection : pending) {
            closeQuietly(connection);
            total.decrementAndGet();
        }
    }

    private Properties buildProperties() {
        Properties properties = new Properties();
        properties.setProperty("user",settings.getUsername());
        properties.setProperty("password",settings.getPassword());
        return properties;
    }

    private void closeQuietly(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException ignored) {
            //关闭失败不覆盖调用方异常
        }
    }
}