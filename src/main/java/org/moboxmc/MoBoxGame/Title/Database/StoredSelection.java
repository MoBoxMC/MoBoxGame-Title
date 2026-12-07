package org.moboxmc.MoBoxGame.Title.Database;

/**
 * MySQL 中的头衔选择记录。
 */
public final class StoredSelection {
    private final String playerName;
    private final String titleId;
    private final long updatedAt;

    public StoredSelection(String playerName,String titleId,long updatedAt) {
        this.playerName = playerName == null ? "" : playerName;
        this.titleId = titleId == null ? "" : titleId;
        this.updatedAt = updatedAt;
    }

    public String getPlayerName() {
        return playerName;
    }

    public String getTitleId() {
        return titleId;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }
}