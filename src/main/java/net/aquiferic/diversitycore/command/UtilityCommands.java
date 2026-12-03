package net.aquiferic.diversitycore.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.aquiferic.diversitycore.DiversityCore;
import net.aquiferic.diversitycore.api.command.CommandRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.stats.Stats;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class UtilityCommands {
    private static final int HOME_LIMIT = 5;
    private static final int BACK_LIMIT = 20;
    private static final int RTP_RADIUS = 2048;
    private static final Set<Block> HAZARDS = Set.of(Blocks.MAGMA_BLOCK, Blocks.CACTUS,
        Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE, Blocks.FIRE, Blocks.SOUL_FIRE, Blocks.POWDER_SNOW, Blocks.SWEET_BERRY_BUSH);
    private static final DeferredRegister<TicketType> TICKETS =
        DeferredRegister.create(Registries.TICKET_TYPE, DiversityCore.MODID);
    private static final java.util.function.Supplier<TicketType> RANDOM_TELEPORT_TICKET =
        TICKETS.register("random_teleport", () -> new TicketType(0L, TicketType.FLAG_LOADING));
    private static final Map<MinecraftServer, UtilityCommands> SESSIONS = new IdentityHashMap<>();

    private UUID backInProgress;
    private final MinecraftServer server;
    private final UtilityData data;
    private final Map<UUID, Long> randomTeleportAfter = new HashMap<>();
    private final Set<UUID> randomTeleportPending = new HashSet<>();
    private final Set<UUID> godPlayers = new HashSet<>();
    private final Map<UUID, Request> requests = new HashMap<>();

    private record Request(UUID sender, boolean here, long expires) {}

    private UtilityCommands(MinecraftServer server) throws IOException {
        this.server = server;
        data = UtilityData.load(server);
    }

    public static void register(IEventBus modBus) {
        TICKETS.register(modBus);
        var bus = NeoForge.EVENT_BUS;
        var registry = new CommandRegistry();
        for (String name : List.of("back", "spawn", "rtp", "tpx", "jump", "teleport_last",
            "sethome", "home", "delhome", "listhomes", "warp", "listwarps", "setwarp", "delwarp",
            "tpa", "tpahere", "tpaccept", "trashcan", "hat", "nickname", "leaderboard",
            "recording", "streaming", "kickme", "near", "enderchest", "open", "heal", "feed",
            "extinguish", "fly", "god", "speed", "invsee", "nicknamefor", "mute", "unmute")) {
            registry.add(name, () -> tree(name), name.equals("nicknamefor") ? new String[]{"nickfor"} : new String[0]);
        }
        registry.add("tpadeny", () -> tree("tpadeny"), "tpdeny");
        registry.register(bus);
        bus.addListener(UtilityCommands::start);
        bus.addListener(UtilityCommands::stop);
        bus.addListener(UtilityCommands::login);
        bus.addListener(UtilityCommands::logout);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, UtilityCommands::death);
        bus.addListener(UtilityCommands::chat);
        bus.addListener(UtilityCommands::muteCommands);
        bus.addListener(UtilityCommands::preventDamage);
        bus.addListener(UtilityCommands::displayName);
        bus.addListener(UtilityCommands::tabName);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> tree(String name) {
        var root = literal(name);
        if (Set.of("tpx", "jump", "teleport_last", "setwarp", "delwarp", "near", "enderchest",
            "open", "heal", "feed", "extinguish", "fly", "god", "speed", "invsee", "nicknamefor",
            "mute", "unmute").contains(name)) root.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        Command<CommandSourceStack> run = c -> {
            var session = SESSIONS.get(c.getSource().getServer());
            if (session == null) throw error("指令数据不可用，请检查服务端日志。");
            return session.run(name, c);
        };
        var target = argument("target", EntityArgument.player()).executes(run);
        var word = argument("value", StringArgumentType.word()).executes(run);
        var known = argument("value", StringArgumentType.word()).suggests((c, b) -> {
            var session = SESSIONS.get(c.getSource().getServer());
            if (session == null) return b.buildFuture();
            return SharedSuggestionProvider.suggest(session.data.profiles.values().stream()
                .map(p -> p.name).filter(Objects::nonNull), b);
        }).executes(run);
        return switch (name) {
            case "tpx" -> root.then(argument("dimension", DimensionArgument.dimension()).executes(run));
            case "tpa", "tpahere", "invsee" -> root.then(target);
            case "enderchest", "heal", "feed", "extinguish", "fly", "god" -> root.executes(run).then(target);
            case "teleport_last", "unmute" -> root.then(known);
            case "listhomes" -> root.executes(run).then(known.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)));
            case "warp", "delwarp", "home", "delhome" -> {
                var locations = word.suggests((c, b) -> {
                    var session = SESSIONS.get(c.getSource().getServer());
                    if (session == null) return b.buildFuture();
                    if (name.endsWith("warp")) return SharedSuggestionProvider.suggest(session.data.warps.keySet(), b);
                    var player = c.getSource().getPlayer();
                    var profile = player == null ? null : session.data.profiles.get(player.getUUID());
                    return profile == null ? b.buildFuture() : SharedSuggestionProvider.suggest(profile.homes.keySet(), b);
                });
                yield name.endsWith("home") ? root.executes(run).then(locations) : root.then(locations);
            }
            case "setwarp" -> root.then(word);
            case "sethome" -> root.executes(run).then(word);
            case "leaderboard" -> root.executes(run).then(word.suggests((c, b) ->
                SharedSuggestionProvider.suggest(List.of("deaths", "kills", "playtime"), b)));
            case "nickname" -> root.executes(run).then(argument("text", StringArgumentType.greedyString()).executes(run));
            case "nicknamefor" -> root.then(target.then(argument("text", StringArgumentType.greedyString()).executes(run)));
            case "mute" -> root.then(known.then(argument("duration", StringArgumentType.word()).executes(run)));
            case "near" -> root.executes(run).then(argument("radius", IntegerArgumentType.integer(1, 512)).executes(run));
            case "speed" -> root.executes(run).then(argument("percent", IntegerArgumentType.integer(-100, 2000))
                .executes(run).then(target));
            case "open" -> {
                for (String menu : List.of("crafting", "anvil", "smithing", "stonecutter")) {
                    root.then(literal(menu).executes(c -> open(c.getSource().getPlayerOrException(), menu)));
                }
                yield root;
            }
            default -> root.executes(run);
        };
    }

    private int run(String command, CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        var source = c.getSource();
        var player = source.getPlayer();
        String value = string(c, "value", "default");
        switch (command) {
            case "listwarps" -> list(source, data.warps.keySet());
            case "heal" -> {
                var target = target(c);
                target.setHealth(target.getMaxHealth());
                feed(target);
                target.clearFire();
            }
            case "feed" -> feed(target(c));
            case "extinguish" -> target(c).clearFire();
            case "fly" -> fly(target(c));
            case "god" -> {
                var target = target(c);
                var id = target.getUUID();
                boolean enabled = godPlayers.add(id);
                if (!enabled) godPlayers.remove(id);
                tell(target, "无敌模式：" + enabled);
            }
            case "speed" -> {
                var target = target(c);
                int percentage = integer(c, "percent", 0);
                target.getAbilities().setWalkingSpeed(0.1F * (100 + percentage) / 100);
                tell(target, "步行速度调整：" + percentage + "%");
                target.onUpdateAbilities();
            }
            case "nicknamefor" -> nickname(target(c), string(c, "text", null));
            case "mute", "unmute" -> {
                var profile = known(value);
                profile.muteUntil = command.equals("unmute") ? 0 : muteUntil(string(c, "duration", null));
                save();
                source.sendSuccess(() -> Component.literal("已更新 " + value + " 的禁言状态"), true);
            }
            case "leaderboard" -> leaderboard(source, value);
            case "listhomes" -> list(source, (value.equals("default") && string(c, "value", null) == null
                ? data.profile(source.getPlayerOrException()) : known(value)).homes.keySet());
            default -> runPlayer(command, c, source.getPlayerOrException(), value);
        }
        return 1;
    }

    private void runPlayer(String command, CommandContext<CommandSourceStack> c, ServerPlayer player, String value)
        throws CommandSyntaxException {
        var profile = data.profile(player);
        switch (command) {
            case "back" -> {
                if (profile.back.isEmpty()) throw error("没有可回退的位置。");
                teleport(player, profile.back.getLast(), false);
                profile.back.removeLast();
                save();
            }
            case "spawn" -> {
                var spawn = server.overworld().getRespawnData();
                var pos = spawn.pos();
                teleport(player, new UtilityData.Position(spawn.globalPos().dimension().identifier().toString(),
                    pos.getX() + .5, pos.getY(), pos.getZ() + .5, spawn.yaw(), spawn.pitch()), true);
            }
            case "tpx" -> {
                var level = DimensionArgument.getDimension(c, "dimension");
                teleport(player, position(level, player.getX(), player.getY(), player.getZ(), player), true);
            }
            case "jump" -> {
                if (!(player.pick(128, 0, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
                    throw error("准星范围内没有方块。");
                }
                var pos = hit.getBlockPos();
                var level = player.level();
                var shape = level.getBlockState(pos).getCollisionShape(level, pos);
                if (shape.isEmpty() || hazardous(level, pos)) throw error("方块顶部没有安全落脚空间。");
                double x = pos.getX() + .5;
                double y = pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                double z = pos.getZ() + .5;
                var feet = BlockPos.containing(x, y, z);
                if (!clear(level, feet, player, x, y, z)) throw error("方块顶部没有安全落脚空间。");
                teleport(player, position(level, x, y, z, player), true);
            }
            case "rtp" -> randomTeleport(player);
            case "teleport_last" -> {
                var online = server.getPlayerList().getPlayerByName(value);
                teleport(player, online == null ? lastPosition(value) : UtilityData.Position.of(online), true);
            }
            case "sethome" -> {
                value = locationName(value);
                if (!profile.homes.containsKey(value) && profile.homes.size() >= HOME_LIMIT) throw error("家园数量已达上限。");
                profile.homes.put(value, UtilityData.Position.of(player));
                save();
                tell(player, "已设置家园 " + value);
            }
            case "delhome" -> remove(player, profile.homes, value);
            case "home" -> teleport(player, profile.homes.get(locationName(value)), true);
            case "setwarp" -> {
                value = locationName(value);
                data.warps.put(value, UtilityData.Position.of(player));
                save();
                tell(player, "已设置地标 " + value);
            }
            case "delwarp" -> remove(player, data.warps, value);
            case "warp" -> teleport(player, data.warps.get(locationName(value)), true);
            case "tpa", "tpahere" -> request(player, EntityArgument.getPlayer(c, "target"), command.equals("tpahere"));
            case "tpaccept", "tpadeny" -> answer(player, command.equals("tpaccept"));
            case "trashcan" -> player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> ChestMenu.threeRows(id, inventory, new SimpleContainer(27)),
                Component.literal("垃圾桶 · 关闭后清空")));
            case "hat" -> {
                var hand = player.getMainHandItem();
                if (hand.isEmpty()) throw error("请在主手拿起物品。");
                var helmet = player.getItemBySlot(EquipmentSlot.HEAD);
                if (net.minecraft.world.item.enchantment.EnchantmentHelper.has(
                    helmet, net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)
                    && !player.isCreative()) throw error("绑定诅咒阻止摘下头盔。");
                player.setItemSlot(EquipmentSlot.MAINHAND, helmet);
                player.setItemSlot(EquipmentSlot.HEAD, hand);
            }
            case "nickname" -> nickname(player, string(c, "text", null));
            case "recording", "streaming" -> {
                profile.indicator = command.equals(profile.indicator) ? null : command;
                refresh(player);
                save();
                tell(player, profile.indicator == null ? "已清除状态。" : "已设置状态。");
            }
            case "kickme" -> player.connection.disconnect(Component.literal("你已主动断开连接。"));
            case "near" -> near(player, integer(c, "radius", 64));
            case "enderchest" -> UtilityMenus.enderChest(player, target(c));
            case "invsee" -> {
                var owner = EntityArgument.getPlayer(c, "target");
                if (owner == player) throw error("请直接打开自己的背包。");
                UtilityMenus.inventory(player, owner);
            }
            default -> throw new IllegalArgumentException(command);
        }
    }

    private void teleport(ServerPlayer player, UtilityData.Position position, boolean remember) throws CommandSyntaxException {
        if (position == null) throw error("没有找到目标位置。");
        var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(position.dimension())));
        if (level == null) throw error("目标维度不可用。");
        var block = BlockPos.containing(position.x(), position.y(), position.z());
        if (!Level.isInSpawnableBounds(block) || !level.getWorldBorder().isWithinBounds(block)) throw error("目标坐标超出世界边界。");
        var previousBack = backInProgress;
        if (!remember) backInProgress = player.getUUID();
        try {
            if (!player.teleportTo(level, position.x(), position.y(), position.z(), Set.of(), position.yaw(), position.pitch(), true)) {
                throw error("传送失败。");
            }
        } finally {
            backInProgress = previousBack;
        }
    }

    /** 由服务端玩家传送入口调用，记录成功的跨维度和同维度传送。 */
    public static void recordTeleport(ServerPlayer player, Identifier dimension, net.minecraft.world.phys.Vec3 pos,
                                      float yaw, float pitch) {
        var commands = session(player);
        if (commands == null || player.getUUID().equals(commands.backInProgress)) return;
        if (dimension.equals(player.level().dimension().identifier()) && pos.equals(player.position())) return;
        commands.pushBack(player, new UtilityData.Position(dimension.toString(), pos.x, pos.y, pos.z, yaw, pitch));
        commands.saveQuietly();
    }

    private void pushBack(ServerPlayer player, UtilityData.Position position) {
        var history = data.profile(player).back;
        if (history.size() >= BACK_LIMIT) history.removeFirst();
        history.add(position);
    }

    private void randomTeleport(ServerPlayer player) throws CommandSyntaxException {
        var level = player.level();
        long now = System.currentTimeMillis();
        var id = player.getUUID();
        if (randomTeleportPending.contains(id) || randomTeleportAfter.getOrDefault(id, 0L) > now) {
            throw error("随机传送冷却中，请稍后重试。");
        }
        if (randomTeleportPending.size() >= 2) throw error("随机传送正在处理其他请求，请稍后重试。");
        randomTeleportAfter.entrySet().removeIf(entry -> entry.getValue() <= now);
        randomTeleportAfter.put(id, now + 30_000);
        randomTeleportPending.add(id);
        tell(player, "正在寻找随机传送落点。");
        findRandomLanding(player, level, player.blockPosition(), 8);
    }

    private void findRandomLanding(ServerPlayer player, ServerLevel level, BlockPos origin, int remaining) {
        var id = player.getUUID();
        if (server.getPlayerList().getPlayer(id) != player || player.level() != level || !player.isAlive()) {
            randomTeleportPending.remove(id);
            return;
        }
        if (remaining == 0) {
            randomTeleportPending.remove(id);
            tell(player, "没有找到安全陆地，请稍后重试。");
            return;
        }
        int x = origin.getX() + player.getRandom().nextInt(RTP_RADIUS * 2 + 1) - RTP_RADIUS;
        int z = origin.getZ() + player.getRandom().nextInt(RTP_RADIUS * 2 + 1) - RTP_RADIUS;
        var column = new BlockPos(x, 0, z);
        if (!Level.isInSpawnableBounds(column) || !level.getWorldBorder().isWithinBounds(column)) {
            findRandomLanding(player, level, origin, remaining - 1);
            return;
        }

        var chunks = level.getChunkSource();
        var target = new ChunkPos(x >> 4, z >> 4);
        var ticket = RANDOM_TELEPORT_TICKET.get();
        chunks.addTicketAndLoadWithRadius(ticket, target, 0).whenCompleteAsync((result, failure) -> {
            DiversityCore.LOGGER.debug("RTP chunk {} result {}", target, failure == null ? result : failure);
            try {
                if (server.getPlayerList().getPlayer(id) != player || player.level() != level || !player.isAlive()) {
                    randomTeleportPending.remove(id);
                    return;
                }
                var chunk = failure == null ? chunks.getChunkNow(target.x(), target.z()) : null;
                if (chunk != null) {
                    int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
                    BlockPos landing = new BlockPos(x, top, z);
                    if (level.dimensionType().hasCeiling()) {
                        int ceiling = level.getMinY() + level.dimensionType().logicalHeight() - 2;
                        var test = new BlockPos.MutableBlockPos(x, Math.min(top, ceiling), z);
                        while (test.getY() > level.getMinY() && !safe(level, test, player)) test.move(0, -1, 0);
                        landing = test.immutable();
                    }
                    DiversityCore.LOGGER.debug("RTP candidate {} ({})", landing, level.getBlockState(landing.below()));
                    if (safe(level, landing, player)) {
                        randomTeleportPending.remove(id);
                        try {
                            teleport(player, centered(level, landing, player), true);
                            tell(player, "已随机传送到安全落点。");
                        } catch (CommandSyntaxException e) {
                            tell(player, e.getRawMessage().getString());
                        }
                        return;
                    }
                }
            } finally {
                chunks.removeTicketWithRadius(ticket, target, 0);
            }
            findRandomLanding(player, level, origin, remaining - 1);
        }, server);
    }

    private static boolean safe(ServerLevel level, BlockPos pos, ServerPlayer player) {
        var floor = pos.below();
        return !level.isOutsideBuildHeight(floor) && !hazardous(level, floor)
            && level.getBlockState(floor).isFaceSturdy(level, floor, net.minecraft.core.Direction.UP)
            && level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
            && clear(level, pos, player, pos.getX() + .5, pos.getY(), pos.getZ() + .5);
    }

    private static boolean clear(ServerLevel level, BlockPos feet, ServerPlayer player, double x, double y, double z) {
        return !level.isOutsideBuildHeight(feet) && !level.isOutsideBuildHeight(feet.above())
            && level.getWorldBorder().isWithinBounds(feet) && !hazardous(level, feet) && !hazardous(level, feet.above())
            && level.noCollision(player, player.getBoundingBox().move(x - player.getX(), y - player.getY(), z - player.getZ()));
    }

    private static boolean hazardous(ServerLevel level, BlockPos pos) {
        return !level.getFluidState(pos).isEmpty() || HAZARDS.contains(level.getBlockState(pos).getBlock());
    }

    private static UtilityData.Position centered(ServerLevel level, BlockPos pos, ServerPlayer player) {
        return position(level, pos.getX() + .5, pos.getY(), pos.getZ() + .5, player);
    }

    private static UtilityData.Position position(ServerLevel level, double x, double y, double z, ServerPlayer player) {
        return new UtilityData.Position(level.dimension().identifier().toString(), x, y, z, player.getYRot(), player.getXRot());
    }

    private void request(ServerPlayer sender, ServerPlayer target, boolean here) throws CommandSyntaxException {
        if (sender == target) throw error("不能向自己发送传送请求。");
        long now = System.currentTimeMillis();
        var current = requests.get(target.getUUID());
        if (current != null && current.expires() > now) throw error("对方已有待处理的请求。");
        requests.put(target.getUUID(), new Request(sender.getUUID(), here, now + 60_000));
        tell(target, sender.getScoreboardName() + (here ? " 请求你传送过去。" : " 请求传送到你身边。")
            + " 使用 /tpaccept 或 /tpadeny，60 秒内有效。");
        tell(sender, "已发送传送请求。");
    }

    private void answer(ServerPlayer target, boolean accept) throws CommandSyntaxException {
        var request = requests.remove(target.getUUID());
        if (request == null || request.expires() <= System.currentTimeMillis()) throw error("没有有效的传送请求。");
        var sender = server.getPlayerList().getPlayer(request.sender());
        if (sender == null) throw error("请求方已下线。");
        if (accept) {
            if (request.here()) teleport(target, UtilityData.Position.of(sender), true);
            else teleport(sender, UtilityData.Position.of(target), true);
        }
        tell(sender, accept ? "传送请求已接受。" : "传送请求已拒绝。");
        tell(target, accept ? "已接受传送请求。" : "已拒绝传送请求。");
    }

    private static void near(ServerPlayer player, int radius) {
        var entries = player.level().players().stream().filter(other -> other != player && player.distanceTo(other) <= radius)
            .sorted(Comparator.comparingDouble(player::distanceTo))
            .map(other -> other.getScoreboardName() + " " + Math.round(player.distanceTo(other)) + "m").toList();
        tell(player, entries.isEmpty() ? "附近没有其他玩家。" : String.join("，", entries));
    }

    private void leaderboard(CommandSourceStack source, String name) throws CommandSyntaxException {
        var stat = switch (name) {
            case "default", "deaths" -> Stats.DEATHS;
            case "playtime" -> Stats.PLAY_TIME;
            case "kills" -> Stats.PLAYER_KILLS;
            default -> throw error("可选榜单：deaths、playtime、kills。");
        };
        record Score(String name, int value) {}
        var scores = new ArrayList<Score>();
        for (var entry : data.profiles.entrySet()) {
            var player = server.getPlayerList().getPlayer(entry.getKey());
            int value = player == null ? UtilityMenus.offlineStat(server, entry.getKey(), stat)
                : player.getStats().getValue(Stats.CUSTOM.get(stat));
            scores.add(new Score(entry.getValue().name, value));
        }
        scores.sort(Comparator.comparingInt(Score::value).reversed().thenComparing(Score::name));
        var lines = scores.stream().limit(10).map(s -> s.name() + " " + Stats.CUSTOM.get(stat).format(s.value())).toList();
        list(source, lines);
    }

    private static int open(ServerPlayer player, String menu) {
        player.openMenu(new SimpleMenuProvider(UtilityMenus.virtual(player, menu), Component.literal(menu)));
        return 1;
    }

    private static void feed(ServerPlayer player) {
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(20);
    }

    private static void fly(ServerPlayer player) throws CommandSyntaxException {
        if (player.isCreative() || player.isSpectator()) throw error("当前游戏模式已经提供飞行能力。");
        var a = player.getAbilities();
        a.mayfly = !a.mayfly;
        if (!a.mayfly) a.flying = false;
        player.onUpdateAbilities();
        tell(player, "飞行能力：" + a.mayfly);
    }

    private void nickname(ServerPlayer player, String nickname) throws CommandSyntaxException {
        if (nickname != null && (nickname.isBlank() || nickname.codePointCount(0, nickname.length()) > 24
            || nickname.codePoints().anyMatch(Character::isISOControl))) throw error("请输入 1 至 24 个可显示字符。");
        data.profile(player).nickname = nickname;
        refresh(player);
        save();
    }

    private static long muteUntil(String duration) throws CommandSyntaxException {
        if (duration == null) return Long.MAX_VALUE;
        if (!duration.matches("[1-9][0-9]{0,5}[smhd]")) throw error("时长格式示例：30m、2h、1d。");
        long unit = switch (duration.charAt(duration.length() - 1)) {
            case 's' -> 1_000L;
            case 'm' -> 60_000L;
            case 'h' -> 3_600_000L;
            default -> 86_400_000L;
        };
        return System.currentTimeMillis() + Long.parseLong(duration.substring(0, duration.length() - 1)) * unit;
    }

    private static void start(ServerStartedEvent event) {
        try {
            SESSIONS.put(event.getServer(), new UtilityCommands(event.getServer()));
        } catch (IOException | RuntimeException ex) {
            DiversityCore.LOGGER.error("Could not load utility command data", ex);
        }
    }

    private static void stop(ServerStoppedEvent event) {
        SESSIONS.remove(event.getServer());
    }

    private static UtilityCommands session(ServerPlayer player) {
        return SESSIONS.get(player.level().getServer());
    }

    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var commands = session(player);
            if (commands == null) return;
            commands.data.profile(player);
            refresh(player);
            commands.saveQuietly();
        }
    }

    private static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var commands = session(player);
            if (commands == null) return;
            var id = player.getUUID();
            commands.requests.remove(id);
            commands.godPlayers.remove(id);
            commands.requests.values().removeIf(request -> request.sender().equals(id));
            commands.data.profile(player).last = UtilityData.Position.of(player);
            commands.saveQuietly();
        }
    }

    private static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var commands = session(player);
            if (commands == null) return;
            commands.pushBack(player, UtilityData.Position.of(player));
            commands.saveQuietly();
        }
    }

    private static void chat(ServerChatEvent event) {
        var commands = session(event.getPlayer());
        if (commands != null && commands.data.profile(event.getPlayer()).muteUntil > System.currentTimeMillis()) {
            event.setCanceled(true);
            tell(event.getPlayer(), "你目前处于禁言状态。");
        }
    }

    private static void muteCommands(net.neoforged.neoforge.event.CommandEvent event) {
        var parse = event.getParseResults();
        var player = parse.getContext().getSource().getPlayer();
        if (player == null) return;
        var commands = session(player);
        if (commands == null || commands.data.profile(player).muteUntil <= System.currentTimeMillis()) return;
        boolean sendsChat = parse.getContext().getNodes().stream().anyMatch(parsed -> {
            var name = parsed.getNode().getName();
            if (name.startsWith("minecraft:")) name = name.substring("minecraft:".length());
            return Set.of("msg", "tell", "w", "me", "teammsg", "tm", "say").contains(name);
        });
        if (sendsChat) {
            event.setCanceled(true);
            tell(player, "你目前处于禁言状态。");
        }
    }

    private static void preventDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var commands = session(player);
            if (commands != null && commands.godPlayers.contains(player.getUUID())) event.setCanceled(true);
        }
    }

    private static Component formatted(ServerPlayer player) {
        var commands = session(player);
        if (commands == null) return null;
        var profile = commands.data.profiles.get(player.getUUID());
        if (profile == null || (profile.nickname == null && profile.indicator == null)) return null;
        String prefix = "recording".equals(profile.indicator) ? "[录制中] " : "streaming".equals(profile.indicator) ? "[直播中] " : "";
        return Component.literal(prefix + Objects.requireNonNullElse(profile.nickname, player.getScoreboardName()));
    }

    private static void displayName(PlayerEvent.NameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var name = formatted(player);
            if (name != null) event.setDisplayname(name);
        }
    }

    private static void tabName(PlayerEvent.TabListNameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var name = formatted(player);
            if (name != null) event.setDisplayName(name);
        }
    }

    private static void refresh(ServerPlayer player) {
        player.refreshDisplayName();
        player.refreshTabListName();
    }

    private UtilityData.Position lastPosition(String name) throws CommandSyntaxException {
        var profile = data.named(name);
        if (profile != null && profile.last != null) return profile.last;
        if (!name.matches("[a-zA-Z0-9_]{1,16}")) throw error("玩家名无效。");
        var identity = server.services().nameToIdCache().get(name);
        var saved = identity.flatMap(server.getPlayerList()::loadPlayerData)
            .flatMap(tag -> ServerPlayer.SavedPosition.MAP_CODEC.codec().parse(NbtOps.INSTANCE, tag).result());
        if (saved.isEmpty() || saved.get().position().isEmpty() || saved.get().dimension().isEmpty()) {
            throw error("没有找到玩家 " + name + " 的离线坐标。");
        }
        var destination = saved.get();
        var pos = destination.position().orElseThrow();
        var rot = destination.rotation().orElse(net.minecraft.world.phys.Vec2.ZERO);
        return new UtilityData.Position(destination.dimension().orElseThrow().identifier().toString(), pos.x, pos.y, pos.z, rot.x, rot.y);
    }

    private UtilityData.Profile known(String name) throws CommandSyntaxException {
        var online = server.getPlayerList().getPlayerByName(name);
        var profile = online == null ? data.named(name) : data.profile(online);
        if (profile == null) throw error("找不到玩家 " + name + "。");
        return profile;
    }

    private void remove(ServerPlayer player, Map<String, UtilityData.Position> locations, String name) throws CommandSyntaxException {
        if (locations.remove(locationName(name)) == null) throw error("找不到位置 " + name + "。");
        save();
        tell(player, "已删除 " + name);
    }

    private static String locationName(String value) throws CommandSyntaxException {
        if (!value.matches("[a-zA-Z0-9_-]{1,32}")) throw error("位置名称只允许 1 至 32 个字母、数字、下划线或连字符。");
        return value.toLowerCase(Locale.ROOT);
    }

    private void save() throws CommandSyntaxException {
        try {
            data.save(server);
        } catch (IOException ex) {
            DiversityCore.LOGGER.error("Could not save utility command data", ex);
            throw error("无法保存指令数据，请检查服务端日志。");
        }
    }

    private void saveQuietly() {
        try { save(); } catch (CommandSyntaxException ignored) { /* save 已记录详细错误 */ }
    }

    private static ServerPlayer target(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        try { return EntityArgument.getPlayer(c, "target"); }
        catch (IllegalArgumentException absent) { return c.getSource().getPlayerOrException(); }
    }

    private static String string(CommandContext<CommandSourceStack> c, String key, String fallback) {
        try { return StringArgumentType.getString(c, key); }
        catch (IllegalArgumentException absent) { return fallback; }
    }

    private static int integer(CommandContext<CommandSourceStack> c, String key, int fallback) {
        try { return IntegerArgumentType.getInteger(c, key); }
        catch (IllegalArgumentException absent) { return fallback; }
    }

    private static CommandSyntaxException error(String message) {
        return new SimpleCommandExceptionType(Component.literal(message)).create();
    }

    private static void list(CommandSourceStack source, Collection<String> values) {
        source.sendSuccess(() -> Component.literal(values.isEmpty() ? "暂无记录。" : String.join("，", values)), false);
    }

    private static void tell(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message));
    }
}
