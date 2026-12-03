# 指令注册与服务器工具

DiversityCore 在服务端及单人存档的集成服务端注册指令。权限使用 Minecraft 的命令权限系统。标为 OP 的功能需要游戏管理员权限（通常为权限等级 2）。普通玩家可以查看自己的家园，查看其他玩家的家园需要 OP。

## 指令注册 API

在模组构造期间声明指令，把注册表绑定到 NeoForge 游戏事件总线。参数类型、补全和权限使用 Brigadier 与 Minecraft 原生接口。

```java
import com.mojang.brigadier.arguments.StringArgumentType;
import net.aquiferic.diversitycore.api.command.CommandRegistry;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;

new CommandRegistry()
    .add("greet", () -> Commands.literal("greet")
        .then(Commands.argument("name", StringArgumentType.word())
            .executes(context -> {
                var name = StringArgumentType.getString(context, "name");
                context.getSource().sendSuccess(() -> Component.literal("你好，" + name), false);
                return 1;
            })), "greeting")
    .register(NeoForge.EVENT_BUS);
```

每次创建服务端 dispatcher 都会重新调用工厂。别名继承根节点权限，支持执行根节点及其子命令。单个注册表会拒绝重复名称。若 dispatcher 中已有同名根节点，则保留现有指令。

## 内置指令

| 指令 | 行为 |
|---|---|
| `/back` | 逐条回退至成功传送前的位置或死亡地点。每人保留最近 20 条，回退本身不新增记录。覆盖从服务端玩家传送入口执行的传送，包括原版 `/tp`。 |
| `/spawn` | 使用主世界的服务器出生点。管理员可通过原版 `/setworldspawn` 设置主城位置。 |
| `/rtp` | 在同维度、当前位置水平前后 2048 格范围内寻找安全落点。异步加载候选区块，最多尝试 8 次，同一玩家冷却 30 秒。 |
| `/tpx <维度>`、`/jump`、`/teleport_last <玩家>` | OP。分别按当前坐标跨维度、跳到准星命中方块顶上、传送到目标玩家的在线位置或最后记录的位置。离线位置可回退读取服务端已有玩家存档。 |
| `/sethome [名称]`、`/home [名称]`、`/delhome [名称]`、`/listhomes [玩家]` | 每人最多 5 个家园，省略名称时使用 `default`。 |
| `/warp <名称>`、`/listwarps`、`/setwarp <名称>`、`/delwarp <名称>` | 世界内公共地标，新增和删除需要 OP。家园与地标名支持字母、数字、下划线和连字符，忽略大小写。 |
| `/tpa <玩家>`、`/tpahere <玩家>`、`/tpaccept`、`/tpadeny`、`/tpdeny` | 请求传送到对方或邀请对方过来。每位接收者最多一个待处理请求，60 秒过期。 |
| `/trashcan`、`/hat` | 打开关闭后清空的虚拟垃圾桶，或交换主手物品和头盔。 |
| `/nickname [新昵称]`、`/recording`、`/streaming`、`/kickme` | 管理聊天和列表显示。省略昵称会重置。录制和直播标识互斥。最后一条指令断开自己的连接。 |
| `/leaderboard [榜单]` | 支持 `deaths`、`playtime`、`kills`，默认死亡次数，使用原版统计显示前十名。会纳入启用此功能后已记录的离线玩家。 |
| `/near [半径]`、`/enderchest [玩家]`、`/open <crafting\|anvil\|smithing\|stonecutter>` | OP。查询同维度玩家距离、打开末影箱、打开原版菜单。附近查询默认 64 格，最大 512 格。 |
| `/heal [玩家]`、`/feed [玩家]`、`/extinguish [玩家]`、`/fly [玩家]`、`/god [玩家]` | OP。治疗、补食、灭火、切换飞行或切换伤害免疫。省略目标时对自己执行。无敌状态在离线时清除。 |
| `/speed [百分比] [玩家]` | OP。百分比是相对原版步行速度的调整量，范围 -100 至 2000。0 恢复原速，-100 停止，100 为两倍速度。省略百分比会重置自己的速度。 |
| `/invsee <玩家>`、`/nicknamefor <玩家> [新昵称]`、`/nickfor <玩家> [新昵称]` | OP。实时查看和编辑在线玩家的背包，或设置、重置其昵称。 |
| `/mute <玩家> [时长]`、`/unmute <玩家>` | OP。支持永久禁言或 `30m`、`2h` 等相对时长。拦截普通聊天和原版私聊、团队聊天、动作与广播指令。 |

家园、地标、回退历史、昵称、显示状态、离线位置和禁言写入存档目录中的 `diversitycore-commands.json`。TPA 请求保存在本次服务端会话中。可以运行 `./gradlew runGameTestServer` 执行验证模组中的指令测试。
