# MoBoxGame-Title

MoBoxGame 系列 Spigot 1.8.8 跨服头衔插件。玩家可以通过菜单选择 LuckPerms 已解锁的头衔，选择结果保存在共享 MySQL，并在玩家切服或重新连接后自动恢复。

## 功能概览

- 默认所有玩家拥有绿色“玩家”头衔。
- 内置 VIP、VIP+、SVIP、SVIP+、MVP、MVP+、管理员头衔，可自由增加、删除或重命名。
- 头衔通过 LuckPerms 组名或权限节点解锁，两者可以同时配置。
- `/titles` 与 `/title` 通过独立 `MoBoxGame-Menu` 打开图形化选择菜单。
- 选择结果写入共享 MySQL，支持多个 Spigot 实例。
- 数据库不可用时继续使用默认头衔和内存缓存，后台自动重试，不阻塞服务器主线程。
- 提供 PlaceholderAPI 变量、MoBoxGame-Tab 头衔来源和 Bukkit ServicesManager 稳定 API。
- 可配置是否把当前头衔写入聊天显示名；不会主动改写其他聊天插件的格式。
- 可选按头衔配置粒子表现和药水 Buff，由每个服务器自己的 `config.yml` 独立开关。
- 六个 VIP 等级头衔默认配置与称号颜色对应的少量头顶彩色尘埃粒子，开启粒子总开关后生效。
- 仅当前选中头衔的粒子/Buff 生效，换称号立即切换，关闭功能或下线时清理本插件施加的效果。
- 兼容 Spigot 1.8.8 与 Paper 26.3：粒子通过反射兼容新旧 API，菜单元数据材质自动映射为对应颜色物品。
- 菜单会话、点击/拖拽/数字键保护、关闭与分页由 `MoBoxGame-Menu` 统一处理，Title 只提供头衔业务图标与点击结果。

## 适用范围

- Spigot 1.8.8 与 Paper 26.3
- Java 8 字节码（Spigot 1.8.8 运行于 Java 8；Paper 26.3 按服务端要求运行于更高版本 Java）
- `MoBoxGame-Lib-Spigot`
- `MoBoxGame-Menu` 0.1.0
- MySQL 5.5 及以上版本

建议安装在大厅服和所有需要显示头衔的小游戏服。不需要安装到 Login 或 BungeeCord。

## 安装

1. 将 `MoBoxGame-Lib-Spigot-*.jar` 放入服务器 `plugins` 目录。
2. 将 `MoBoxGame-Menu.jar` 放入同一个 `plugins` 目录。
3. 将 `MoBoxGame-Title.jar` 放入同一个 `plugins` 目录。
4. 确保服务器已经安装 `LuckPerms`。
5. 启动一次服务器，插件会释放以下文件：
   - `plugins/MoBoxGame-Title/config.yml`
   - `plugins/MoBoxGame-Title/messages.yml`
   - `plugins/MoBoxGame-Title/mysql.yml`
   - `plugins/MoBoxGame-Title/schema.sql`
6. 编辑 `mysql.yml`，填写共享数据库连接信息。
7. 重启服务器。插件会异步检查数据库并按配置创建表。

`config.yml`、`messages.yml` 和 `schema.sql` 首次启动后不会覆盖已有文件，自定义注释和未知配置键会保留。修改普通配置后可执行 `/titleadmin reload`；MySQL 连接参数、数据库名和表前缀修改后需要重启服务器。

生产环境必须同时安装 `MoBoxGame-Lib` 与 `MoBoxGame-Menu`。缺少 Menu 时 Title 仍会启动并保留头衔 API、PlaceholderAPI/Tab 占位符和显示能力，但 `/titles` 会提示菜单不可用，控制台会记录明确警告；不会出现空菜单或假成功。

如果使用本插件替换旧 PlayerTitle，请先移除旧 PlayerTitle 插件，再启动装有 `MoBoxGame-Title` 的服务器，避免两套插件同时改写头衔和效果。只迁移头衔文字、解锁规则、粒子与 Buff 配置，不导入旧插件的玩家已选称号数据；玩家首次进入时会按本插件的默认/最高优先级规则重新选择。

## 命令

| 命令 | 说明 | 权限 |
| --- | --- | --- |
| `/titles` | 打开自己的头衔选择菜单 | `moboxgame.title.use` + `moboxgame.menu.use` |
| `/title` | `/titles` 的别名 | `moboxgame.title.use` + `moboxgame.menu.use` |
| `/titleadmin reload` | 重载头衔配置与消息 | `moboxgame.title.admin.reload` |
| `/titleadmin status` | 查看数据库、缓存、可选插件与粒子/Buff 开关状态 | `moboxgame.title.admin.status` |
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

头衔内的 `particles.permission` 与 `buffs[].permission` 可填写任意 LuckPerms 权限节点，用于额外限制粒子或单个 Buff；留空表示不额外判权。它们不是命令权限，默认不需要在 `plugin.yml` 中声明。

`moboxgame.menu.use` 由 `MoBoxGame-Menu` 提供，默认所有玩家拥有。只授予 `moboxgame.title.use` 而未授予 Menu 使用权限时，菜单会被 Menu 插件拒绝并给出权限提示。

## 菜单集成

- Title 的 `config.yml > menu` 继续管理菜单大小、关闭槽位、选中/锁定/未锁定物品及 data；不会把头衔业务定义迁移到 Menu 插件。
- 关闭按钮固定在 `menu.close-slot`，头衔按钮自动避开该槽位。
- 当前 8 个头衔会安全显示在 54 格菜单中；头衔数量超过可用内容槽位时自动分页，关闭按钮和翻页按钮不会互相覆盖。
- 顶层点击、拖拽、Shift 点击、数字键和玩家背包交互由 Menu 统一取消；Title 不再注册自己的 Holder/Listener。
- 点击已解锁头衔仍调用原有 `setTitle`，成功、已选、锁定提示以及菜单刷新行为保持不变。
- `/titleadmin reload` 会注销并重新注册 Title Provider，旧菜单会话被关闭，不残留旧配置槽位。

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

### 功能总开关

粒子与 Buff 总开关默认全部关闭。新配置模板已经为 `vip`、`vip_plus`、`svip`、`svip_plus`、`mvp`、`mvp_plus` 写入头顶彩色粒子定义，但 `features.particles.enabled` 默认仍为 `false`；把大厅服或生存服的该开关设为 `true` 即可直接生效，无需修改头衔定义。每台服务器读取自己的 `config.yml`，同一个 JAR 可以在不同服务器使用不同开关：

```yaml
features:
  particles:
    enabled: false
  buffs:
    enabled: false
```

| 配置键 | 默认 | 行为 |
| --- | --- | --- |
| `features.particles.enabled` | `false` | 关闭时不创建粒子任务，不刷新任何粒子 |
| `features.buffs.enabled` | `false` | 关闭时不创建 Buff 任务、不施加 Buff；热重载关闭时立即清理本插件施加的 Buff |

生产部署建议：

| 服务器类型 | `features.particles.enabled` | `features.buffs.enabled` |
| --- | --- | --- |
| Lobby 大厅服 | `true` | `false` |
| Hunter / DeathSwap 小游戏服 | `false` | `false` |
| Survival 生存大服 | `true` | `true` |

开关只在配置中设置，插件不会按服务器名或组名写死判断。

升级已有配置时，插件不会覆盖原来的 `config.yml`。如果服务器里仍是 0.2.0 或更早的模板，需要手动把 `particles` 段加入对应 VIP 头衔，或参考下面的示例配置。

### 粒子与 Buff 示例

下面的示例开启粒子总开关，并给 `vip_plus` 头衔配置头顶彩色尘埃粒子和一个 Buff（Buff 总开关在示例中保持关闭，需要时再设为 `true`）：

```yaml
features:
  particles:
    enabled: true
  buffs:
    enabled: false

titles:
  player:
    display-name: "玩家"
    prefix: "&a[玩家] "
    color: "&a"
    group: ""
    permission: ""
    priority: 0
    always-unlocked: true
    source: "默认头衔"
    material: "WOOL"
    data: 5

  vip_plus:
    display-name: "VIP+"
    prefix: "&6[VIP+] "
    color: "&6"
    group: "vip+"
    permission: "moboxgame.title.vip_plus"
    priority: 200
    always-unlocked: false
    source: "VIP+ 权限组"
    material: "WOOL"
    data: 4
    particles:
      enabled: true
      type: "DUST"
      color: "#F59E0B"
      location: "head"
      count: 3
      spread: 0.2
      speed: 0.0
      y-offset: 2.1
      refresh-interval-seconds: 1
      self-only: false
      permission: ""
    buffs:
      - enabled: true
        type: "SPEED"
        amplifier: 0
        ambient: false
        particles: false
        refresh-interval-seconds: 5
        permission: ""
```

`particles` 是可选映射，字段如下：

| 字段 | 默认 | 说明 |
| --- | --- | --- |
| `enabled` | `true`（配置了粒子段时） | 是否启用该头衔粒子 |
| `type` | 无，必填 | 粒子类型。`DUST` 与 `REDSTONE` 为彩色尘埃别名；普通粒子可用 `FLAME`、`HEART`、`CRIT`、`SMOKE`、`PORTAL` 等 |
| `color` | `auto` | 彩色尘埃颜色：`#RRGGBB`、`RRGGBB`、`&9`/`§9` 传统颜色码或 `auto`；省略/auto 时从当前头衔的 `color` 字段推导 |
| `location` | `feet` | `head` 会把粒子固定在玩家眼睛/头顶上方；`feet` 保持旧的脚部基准行为 |
| `count` | `8` | 每次粒子数量，范围 1-100 |
| `spread` | `0.25` | 扩散范围，范围 0-8 |
| `speed` | `0.01` | 粒子速度，范围 0-4 |
| `y-offset` | `1.0` | 相对玩家脚部的高度偏移，范围 -4 到 8；`location: head` 时会保证不低于眼睛上方 0.15 格，头顶特效建议 2.1-2.2 |
| `refresh-interval-seconds` | `1` | 刷新间隔，范围 1-60 秒 |
| `self-only` | `false` | `true` 只让本人看到；`false` 让附近玩家看到 |
| `permission` | 空 | 可选额外权限节点，留空表示不额外判权 |

`DUST`/`REDSTONE` 颜色在 Paper 26.3 通过 `Particle.DustOptions` 渲染，在 Spigot 1.8.8 通过红石尘埃颜色编码渲染。`color: auto` 支持头衔 `color` 字段中的 `&a`、`§a` 和十六进制颜色；显式填写无法识别的颜色会禁用该头衔粒子并在控制台提示一次，`auto` 无法从头衔颜色推导时会回退白色并提示。`self-only: true` 的 1.8.8 彩色尘埃需要 v1_8 的 NMS 数据包反射支持，无法使用时只跳过该效果，不影响服务器主线程。

### 默认 VIP 头顶粒子

新配置模板中的六个 VIP 等级默认使用 `type: DUST`、`location: head`、`count: 3`、`spread: 0.2`、`speed: 0.0`、`y-offset: 2.1`、`refresh-interval-seconds: 1`、`self-only: false`：

| 头衔 | 默认粒子颜色 | 说明 |
| --- | --- | --- |
| `vip` | `#3B82F6` | 蓝色 |
| `vip_plus` | `#F59E0B` | 金色 |
| `svip` | `#EF4444` | 橙红 |
| `svip_plus` | `#60A5FA` | 浅蓝 |
| `mvp` | `#FBBF24` | 金色 |
| `mvp_plus` | `#FB923C` | 橙色 |

这些定义不改变原有头衔权限、解锁条件、选择记录和前缀；模板没有给任何头衔添加 Buff。默认 `features.buffs.enabled` 仍为 `false`。

`buffs` 是可选列表（也可以写成单个映射），字段如下：

| 字段 | 默认 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 是否启用该条 Buff |
| `type` | 无，必填 | 药水类型，例如 `SPEED`、`REGENERATION`、`DAMAGE_RESISTANCE`、`HASTE`、`STRENGTH`；自动兼容 1.8.8 与新版别名 |
| `amplifier` | `0` | 效果等级，范围 0-255（0 为 I 级） |
| `ambient` | `false` | 是否使用环境效果样式 |
| `particles` | `false` | 是否显示药水粒子 |
| `refresh-interval-seconds` | `5` | 刷新周期，范围 1-60 秒；插件使用短暂的周期效果并在过期前续期 |
| `permission` | 空 | 可选额外权限节点 |

粒子与 Buff 只对玩家当前选中的头衔生效。切换头衔、数据库恢复后刷新、当前头衔失效回退到 `default-title` 时，会自动切换到对应规则。Buff 清理会比对效果类型、等级、ambient、粒子开关和剩余持续时间；如果同类 Buff 已被其他插件写入或覆盖，本插件不会抢占，也不会在换称号或下线时误删其他插件的效果。配置错误会记录中文警告并跳过对应效果，不会阻止基础头衔加载。

### 头衔基础字段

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

### `/titles` 提示菜单不可用

确认 `plugins/` 中同时安装了 `MoBoxGame-Menu.jar`，并且 Menu 已成功启用。执行 `/titleadmin status` 查看 `MoBoxGame-Menu` 状态；缺少 Menu 时 Title 仍可使用头衔 API 和占位符，但菜单功能会按依赖状态禁用。

### 点击菜单时提示没有权限

`/titles` 同时需要 `moboxgame.title.use` 和 Menu 的 `moboxgame.menu.use`。后者默认授予所有玩家；如果服务器限制了默认权限，需要给对应玩家或组补上。

### 粒子没有出现

依次检查 `features.particles.enabled` 是否为 `true`、当前选中头衔是否配置了 `particles` 段、`enabled` 和 `permission` 是否满足条件。1.8.8 只能使用该版本的 `Effect` 粒子名，Paper 26.3 使用新版 `Particle` 名称；插件已内置常见新旧名称别名。彩色尘埃请使用 `DUST` 或 `REDSTONE`，并填写合法 `color`（`#RRGGBB`、`RRGGBB`、`&9`/`§9` 或 `auto`）；无法识别或服务端不支持时会在控制台提示并跳过该头衔粒子。

### VIP 头顶彩色粒子没有出现

确认使用的新版 `config.yml` 中对应 VIP 头衔包含 `particles` 段，并且 `features.particles.enabled` 已设为 `true`。旧版本升级时 `config.yml` 不会被覆盖，需要手动补上粒子配置。还要确认玩家当前选择的是对应 VIP 头衔；如果配置了 `color: auto`，头衔本身的 `color` 字段也必须是可识别的 `&a`/`§a` 或十六进制颜色。

### Buff 没有生效

确认 `features.buffs.enabled` 为 `true`，且 `type` 和 `permission` 配置正确。如果玩家身上已有其他插件施加的同类型药水效果，本插件不会覆盖或抢占；其他效果消失后会按刷新周期恢复。执行 `/titleadmin status` 可以查看两个功能开关状态，并查看控制台中的配置警告。

### 关闭 Buff 或换称号后还有药水效果

本插件只会清理自己记录并施加的 Buff：换称号、下线、关闭 Buff 功能、重载关闭开关和停用插件时都会清理。若当前效果的类型、等级、ambient、粒子开关或剩余时间已被其他插件改写，本插件会放弃归属并保留对方效果，避免误删其他插件的 Buff。

### 从旧 PlayerTitle 替换后玩家选择变化

MoBoxGame-Title 使用自己的共享 MySQL 头衔选择表，不导入旧 PlayerTitle 的玩家已选称号记录。迁移时只把旧插件的头衔文字、解锁条件、粒子和 Buff 玩法配置转换到本插件配置中；玩家进入服务器后会按当前 LuckPerms 解锁结果重新确定默认或最高优先级头衔。
