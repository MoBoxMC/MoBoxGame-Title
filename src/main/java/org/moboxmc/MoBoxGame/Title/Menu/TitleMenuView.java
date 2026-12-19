package org.moboxmc.MoBoxGame.Title.Menu;

import org.moboxmc.MoBoxGame.Lib.Message.MessageService;
import org.moboxmc.MoBoxGame.Title.API.TitleOperationResult;
import org.moboxmc.MoBoxGame.Title.Config.TitleSettings;
import org.moboxmc.MoBoxGame.Title.Model.PlayerTitleState;

import java.util.UUID;

/**
 * 头衔菜单读取和切换业务数据的窄接口。
 */
public interface TitleMenuView {
    TitleSettings getSettings();

    MessageService getMessages();

    PlayerTitleState getState(UUID playerId);

    TitleOperationResult setTitle(UUID playerId, String titleId);

    boolean isDatabaseAvailable();
}
