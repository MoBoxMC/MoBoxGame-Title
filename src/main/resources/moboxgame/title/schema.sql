-- MoBoxGame-Title MySQL 表结构
-- 默认表名为 moboxgame_title_selections。
-- 若修改 mysql.yml 的 table-prefix，请同步替换以下表名。
-- 所有时间戳均为 Unix 毫秒。

CREATE TABLE IF NOT EXISTS `moboxgame_title_selections` (
  `player_uuid` CHAR(36) NOT NULL,
  `player_name` VARCHAR(32) NOT NULL DEFAULT '',
  `title_id` VARCHAR(32) NOT NULL,
  `updated_at` BIGINT NOT NULL,
  PRIMARY KEY (`player_uuid`),
  KEY `idx_title_id` (`title_id`),
  KEY `idx_updated_at` (`updated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;