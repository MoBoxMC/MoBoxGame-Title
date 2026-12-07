# MoBoxGame-Title

MoBoxGame 系列 Spigot 1.8.8 跨服头衔插件。玩家可以通过菜单选择 LuckPerms 已解锁的头衔，选择结果保存在共享 MySQL，并在玩家切服或重新连接后自动恢复。

## 功能概览

- 默认所有玩家拥有绿色“玩家”头衔。
- 内置 VIP、VIP+、SVIP、SVIP+、MVP、MVP+、管理员头衔，可自由增加、删除或重命名。
- 头衔通过 LuckPerms 组名或权限节点解锁，两者可以同时配置。
- `/titles` 与 `/title` 打开图形化选择菜单。
- 选择结果写入共享 MySQL，支持多个 Spigot 实例。
- 数据库不可用时继续使用默认头衔和内存缓存，后台自动重试，不阻塞服务器主线程。
- 提供 PlaceholderAPI 变量、MoBoxGame-Tab 头衔来源和 Bukkit ServicesManager 稳定 API。
- 可配置是否把当前头衔写入聊天显示名；不会主动改写其他聊天插件的格式。

## 适用范围

- Spigot 1.8.8
- Java 8
- `MoBoxGame-Lib-Spigot`
- MySQL 5.5 及以上版本

建议安装在大厅服和所有需要显示头衔的小游戏服。不需要安装到 Login 或 BungeeCord。

## 安装

1. 将 `MoBoxGame-Lib-Spigot-*.jar` 放入服务器 `plugins` 目录。
2. 将 `MoBoxGame-Title.jar` 放入同一个 `plugins` 目录。
3. 确保服务器已经安装 `LuckPerms`。
4. 启动一次服务器，插件会释放以下文件：
   - `plugins/MoBoxGame-Title/config.yml`
   - `plugins/MoBoxGame-Title/messages.yml`
   - `plugins/MoBoxGame-Title/mysql.yml`
   - `plugins/MoBoxGame-Title/schema.sql`
5. 编辑 `mysql.yml`，填写共享数据库连接信息。
6. 重启服务器。插件会异步检查数据库并按配置创建表。

`config.yml`、`messages.yml` 和 `schema.sql` 首次启动后不会覆盖已有文件，自定义注释和未知配置键会保留。修改普通配置后可执行 `/titleadmin reload`；MySQL 连接参数、数据库名和表前缀修改后需要重启服务器。

## 命令

| 命令 | 说明 | 权限 |
| --- | --- | --- |
| `/titles` | 打开自己的头衔选择菜单 | `moboxgame.title.use` |
| `/title` | `/titles` 的别名 | `moboxgame.title.use` |
| `/titleadmin reload` | 重载头衔配置与消息 | `moboxgame.title.admin.reload` |
| `/titleadmin status` | 查看数据库、缓存和可选插件状态 | `moboxgame.title.admin.status` |
| `/titleadmin clear <玩家>` | 清除玩家选择并恢复默认头衔 | `moboxgame.title.admin.clear` |

`/titleadmin clear` 会把玩家的共享选择重置为默认头衔。离线玩家也可以按名称清除，前提是服务器能够解析该玩家名称。

## 权限

| 权限节点 | 默认 | 说明 |
| --- | --- | --- |
| `moboxgame.title.use` | 所有玩家 | 打开头衔菜单并切换头衔 |
| `moboxgame.title.admin` | OP | 全部管理命令 |
| `moboxgame.title.admin.reload` | OP | 重载配置 |
| `moboxgame.title.admin.status` | OP | 查看状态 |
| `moboxgame.title.admin.clear` | OP | 清除玩家选择 |
| `moboxgame.title.rank.admin` | 无 | 推荐的管理员头衔解锁节点 |
| `moboxgame.title.vip` | 无 | 推荐的 VIP 头衔解锁节点 |
| `moboxgame.title.vip_plus` | 无 | 推荐的 VIP+ 头衔解锁节点 |
| `moboxgame.title.svip` | 无 | 推荐的 SVIP 头衔解锁节点 |
| `moboxgame.title.svip_plus` | 无 | 推荐的 SVIP+ 头衔解锁节点 |
| `moboxgame.title.mvp` | 无 | 推荐的 MVP 头衔解锁节点 |
| `moboxgame.title.mvp_plus` | 无 | 推荐的 MVP+ 头衔解锁节点 |

## LuckPerms 配置

默认头衔定义位于 `config.yml > titles`。每个头衔有独立的 `group` 和 `permission`，任一条件命中即可解锁。

示例：给组授予 VIP+ 头衔。

```text
lp group vip+ permission set moboxgame.title.vip_plus true
```

也可以只按组名解锁。默认配置中的组名如下：

| 头衔 | LuckPerms 组 | 颜色 | 推荐权限节点 |
| --- | --- | --- | --- |
| 玩家 | 无，所有玩家默认拥有 | 绿色 | 无 |
| VIP | `vip` | 蓝色 | `moboxgame.title.vip` |
| VIP+ | `vip+` | 金色 | `moboxgame.title.vip_plus` |
| SVIP | `svip` | 橙色 | `moboxgame.title.svip` |
| SVIP+ | `svip+` | 蓝色 | `moboxgame.title.svip_plus` |
| MVP | `mvp` | 金色 | `moboxgame.title.mvp` |
| MVP+ | `mvp+` | 橙色 | `moboxgame.title.mvp_plus` |
| 管理员 | `admin` | 红色 | `moboxgame.title.rank.admin` |

组名匹配不区分大小写。管理员默认优先级为 `1000`，高于所有 VIP 和 MVP 头衔。玩家首次进入且没有共享记录时，会自动使用当前优先级最高的已解锁头衔；管理员会优先显示管理员头衔。玩家主动选择某个已解锁头衔后，切服和重连会恢复该选择；如果原头衔不再解锁，则回退到当前优先级最高的已解锁头衔。

修改 LuckPerms 后不需要重启服务器，在线同步周期默认最长约 30 秒。玩家也可以重新连接服务器立即刷新。

## 配置说明

主要配置位于 `plugins/MoBoxGame-Title/config.yml`。

```yaml
default-title: "player"
display:
  apply-display-name: true
  apply-player-list-name: false
titles:
  vip:
    display-name: "VIP"
    prefix: "&9[VIP] "
    color: "&9"
    group: "vip"
    permission: "moboxgame.title.vip"
    priority: 100
    always-unlocked: false
    source: "VIP 权限组"
    material: "WOOL"
    data: 3
```

字段说明：

| 字段 | 说明 |
| --- | --- |
| `display-name` | 无颜色名称，用于 `%moboxgame_title%` 与 API |
| `prefix` | 带颜色前缀，用于 `%moboxgame_title_colored%` 和显示名 |
| `color` | 菜单和回退显示使用的颜色代码 |
| `group` | LuckPerms 组名，留空表示不按组解锁 |
| `permission` | LuckPerms 权限节点，留空表示不按节点解锁 |
| `priority` | 数值越大越靠前；选择失效时回退到最高可用头衔 |
| `always-unlocked` | 是否所有玩家始终解锁 |
| `source` | 菜单显示的来源说明 |
| `material` / `data` | Spigot 1.8.8 菜单物品和 durability |

`default-title` 必须指向一个存在的头衔，并且该头衔必须设置 `always-unlocked: true`。

`display.apply-display-name: true` 会把头衔写入 Bukkit 的玩家显示名，从而影响使用显示名的聊天插件。插件不会修改聊天格式。安装会重写玩家列表名的 Tab 插件时，建议保持 `apply-player-list-name: false`，并在 Tab 配置中使用头衔占位符。

## MySQL

默认共享表：

```text
moboxgame_title_selections
```

字段：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `player_uuid` | `CHAR(36)` | 玩家 UUID，主键 |
| `player_name` | `VARCHAR(32)` | 最近一次写入时的玩家名称 |
| `title_id` | `VARCHAR(32)` | 当前选中的头衔 ID |
| `updated_at` | `BIGINT` | Unix 毫秒时间戳 |

默认表前缀为 `moboxgame_title_`。可以在 `mysql.yml` 中修改，但修改后需要同步修改 `schema.sql` 或让 DBA 创建对应表，并重启服务器。

插件使用固定上限 JDBC 连接池，只允许后台线程访问数据库。数据库断开时：

- 在线玩家继续使用内存缓存。
- 新玩家使用默认头衔。
- 失败的选择保持待写入状态，连接恢复后自动重试。
- 在线玩家周期同步共享选择，多个 Spigot 实例最终一致。

## PlaceholderAPI

安装 PlaceholderAPI 后可使用：

| 变量 | 说明 |
| --- | --- |
| `%moboxgame_title%` | 当前头衔无颜色名称，例如 `VIP+` |
| `%moboxgame_title_colored%` | 当前头衔带颜色前缀，例如金色 `[VIP+] ` |
| `%moboxgame_title_id%` | 当前头衔 ID |
| `%moboxgame_title_source%` | 当前头衔来源说明 |
| `%moboxgame_title_priority%` | 当前头衔优先级 |

为了与 MoBoxGame-Points 共用 `moboxgame` 标识符，本插件会同时转发 `%moboxgame_points%` 和 `%moboxgame_points_formatted%`。建议确保 MoBoxGame-Points 与本插件同时升级到支持该约定的版本。

## MoBoxGame-Tab

安装 MoBoxGame-Tab 时，本插件会通过 Bukkit ServicesManager 注册头衔来源。Tab 配置中可使用：

```text
{title}
{title_colored}
{title_id}
{title_source}
{title_priority}
```

示例：

```yaml
player-list:
  name-format: "{title_colored}&f{player}"
tab:
  header-lines:
    - "&b当前头衔：{title_colored}"
```

未安装 MoBoxGame-Tab 时不会影响本插件启动。

## 公共 API

其他插件通过 Bukkit ServicesManager 获取 `TitleApi`：

```java
import org.moboxmc.MoBoxGame.Title.API.TitleApi;
import org.moboxmc.MoBoxGame.Title.API.TitleOperationResult;
import org.moboxmc.MoBoxGame.Title.API.TitleView;

TitleApi api = Bukkit.getServicesManager().load(TitleApi.class);
if (api != null) {
    TitleView current = api.getCurrent(player.getUniqueId());
    List<TitleView> unlocked = api.getUnlocked(player.getUniqueId());
    TitleOperationResult result = api.setTitle(player.getUniqueId(), "vip");
    api.refresh(player.getUniqueId());
}
```

API 特性：

- 查询方法只读取内存缓存，不会在主线程访问 MySQL。
- `setTitle` 立即更新内存缓存并返回结果，MySQL 写入在后台完成。
- `setTitle` 只接受玩家当前已解锁的头衔。
- `refresh` 异步重新读取 LuckPerms 和 MySQL。
- `TitleApi.API_VERSION` 当前为 `1`。

也可以使用 `TitleApiProvider.get()` 获取同一接口。

## 常见问题

### 玩家只看到绿色“玩家”

确认 LuckPerms 已授予对应组或权限节点，并确认 `config.yml` 中的 `group`、`permission` 与 LuckPerms 一致。执行 `/titleadmin status` 检查 LuckPerms 是否连接。

### 切换后其他服务器没有立即变化

在线同步默认每 30 秒执行一次。玩家切服或重连会立即读取共享 MySQL。可以在 `config.yml` 中调整 `refresh.online-cache-seconds`，不建议设置得过低。

### 数据库状态显示不可用

检查 `mysql.yml` 中的地址、端口、数据库名、账号和密码。插件不会把密码写入日志。修改连接参数后需要重启服务器。

### 头衔没有出现在聊天中

检查 `display.apply-display-name` 是否为 `true`，并确认聊天插件使用 Bukkit 玩家显示名或 `%moboxgame_title_colored%` 占位符。部分聊天插件使用自己的格式配置，需要在其配置中加入占位符。

### 头衔没有出现在 Tab 中

确认 MoBoxGame-Tab 已安装并启用，再执行 `/titleadmin status` 查看 Tab 状态。Tab 配置中需要使用 `{title}` 或 `{title_colored}`。

### 玩家列表名称被其他插件覆盖

多个 Tab 插件同时写入玩家列表名会互相覆盖。建议只保留一个 Tab 插件，并把它配置为使用本插件提供的占位符。