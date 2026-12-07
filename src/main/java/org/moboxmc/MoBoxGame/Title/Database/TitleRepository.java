package org.moboxmc.MoBoxGame.Title.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 头衔选择持久化仓库。
 */
public final class TitleRepository {
    private final Database database;

    public TitleRepository(Database database) {
        if (database == null) {
            throw new IllegalArgumentException("数据库不能为空");
        }
        this.database = database;
    }

    public StoredSelection load(UUID playerId) throws SQLException {
        if (playerId == null) {
            throw new IllegalArgumentException("玩家 UUID 不能为空");
        }
        Connection connection = null;
        PreparedStatement statement = null;
        ResultSet result = null;
        try {
            connection = database.borrow();
            statement = connection.prepareStatement("SELECT `player_name`,`title_id`,`updated_at` FROM `"
                    + database.getSettings().getSelectionTable() + "` WHERE `player_uuid` = ? LIMIT 1");
            statement.setString(1,playerId.toString());
            result = statement.executeQuery();
            database.markSuccess();
            if (!result.next()) {
                return null;
            }
            return new StoredSelection(result.getString("player_name"),result.getString("title_id"),
                    result.getLong("updated_at"));
        } catch (SQLException e) {
            database.markFailure("读取玩家头衔选择失败：" + playerId,e);
            throw e;
        } finally {
            close(result);
            close(statement);
            database.release(connection);
        }
    }

    public Map<UUID,StoredSelection> load(Collection<UUID> playerIds) throws SQLException {
        Map<UUID,StoredSelection> result = new LinkedHashMap<UUID,StoredSelection>();
        if (playerIds == null || playerIds.isEmpty()) {
            return result;
        }
        Connection connection = null;
        PreparedStatement statement = null;
        ResultSet rows = null;
        try {
            connection = database.borrow();
            statement = connection.prepareStatement("SELECT `player_uuid`,`player_name`,`title_id`,`updated_at` FROM `"
                    + database.getSettings().getSelectionTable() + "` WHERE `player_uuid` = ? LIMIT 1");
            for (UUID playerId : playerIds) {
                if (playerId == null) {
                    continue;
                }
                statement.setString(1,playerId.toString());
                rows = statement.executeQuery();
                if (rows.next()) {
                    result.put(playerId,new StoredSelection(rows.getString("player_name"),
                            rows.getString("title_id"),rows.getLong("updated_at")));
                }
                rows.close();
                rows = null;
            }
            database.markSuccess();
            return result;
        } catch (SQLException e) {
            database.markFailure("批量读取在线玩家头衔选择失败",e);
            throw e;
        } finally {
            close(rows);
            close(statement);
            database.release(connection);
        }
    }

    /**
     * 写入选择。只有不小于数据库现有 updated_at 的记录才会覆盖选择，
     * 防止多个 Spigot 实例中较早的迟到写入覆盖较新的选择。
     */
    public void save(UUID playerId,String playerName,String titleId,long updatedAt) throws SQLException {
        if (playerId == null || titleId == null || titleId.trim().isEmpty()) {
            throw new IllegalArgumentException("玩家 UUID 和头衔 ID 不能为空");
        }
        Connection connection = null;
        PreparedStatement statement = null;
        try {
            connection = database.borrow();
            statement = connection.prepareStatement("INSERT INTO `"
                    + database.getSettings().getSelectionTable()
                    + "` (`player_uuid`,`player_name`,`title_id`,`updated_at`) VALUES (?,?,?,?)"
                    + " ON DUPLICATE KEY UPDATE"
                    + " `player_name` = VALUES(`player_name`),"
                    + " `title_id` = IF(`updated_at` <= VALUES(`updated_at`),VALUES(`title_id`),`title_id`),"
                    + " `updated_at` = GREATEST(`updated_at`,VALUES(`updated_at`))");
            statement.setString(1,playerId.toString());
            statement.setString(2,playerName == null ? "" : playerName);
            statement.setString(3,titleId);
            statement.setLong(4,updatedAt);
            statement.executeUpdate();
            database.markSuccess();
        } catch (SQLException e) {
            database.markFailure("写入玩家头衔选择失败：" + playerId,e);
            throw e;
        } finally {
            close(statement);
            database.release(connection);
        }
    }

    public boolean isAvailable() {
        return database.isAvailable();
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

    private static void close(PreparedStatement statement) {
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