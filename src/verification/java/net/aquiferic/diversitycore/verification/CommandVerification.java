package net.aquiferic.diversitycore.verification;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.Files;
import java.util.List;
import java.util.function.Consumer;
import net.aquiferic.diversitycore.api.command.CommandRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

final class CommandVerification {
    private static final String MOD_ID = "diversitycore_verification";
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
        DeferredRegister.create(Registries.TEST_FUNCTION, MOD_ID);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TEST =
        FUNCTIONS.register("utility_commands", () -> CommandVerification::verify);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RANDOM_TELEPORT =
        FUNCTIONS.register("random_teleport", () -> CommandVerification::verifyRandomTeleport);

    private CommandVerification() {}

    static void register(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(CommandVerification::tests);
        new CommandRegistry().add("testutilityapi", () -> Commands.literal("testutilityapi")
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .executes(context -> 17)
            .then(Commands.literal("child").executes(context -> 23)), "testutilityalias")
            .register(NeoForge.EVENT_BUS);
    }

    private static void tests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(Identifier.fromNamespaceAndPath(MOD_ID, "commands"));
        var data = new TestData<>(environment, Identifier.fromNamespaceAndPath(MOD_ID, "empty"), 2400, 0, true);
        event.registerTest(TEST.getId(), new FunctionGameTestInstance(TEST.key(), data));
        event.registerTest(RANDOM_TELEPORT.getId(), new FunctionGameTestInstance(RANDOM_TELEPORT.key(), data));
    }

    private static void verify(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var dispatcher = server.getCommands().getDispatcher();
        var console = server.createCommandSourceStack().withPermission(PermissionSet.ALL_PERMISSIONS);
        for (String command : List.of("back", "spawn", "rtp", "tpx", "jump", "teleport_last", "sethome", "home",
            "delhome", "listhomes", "warp", "listwarps", "setwarp", "delwarp", "tpa", "tpahere", "tpaccept",
            "tpadeny", "tpdeny", "trashcan", "hat", "nickname", "leaderboard", "recording", "streaming", "kickme",
            "near", "enderchest", "open", "heal", "feed", "extinguish", "fly", "god", "speed", "invsee",
            "nicknamefor", "nickfor", "mute", "unmute")) {
            helper.assertTrue(dispatcher.getRoot().getChild(command) != null, "Missing command " + command);
        }
        var player = connect(helper, "CommandTester", PermissionSet.ALL_PERMISSIONS);
        var peer = connect(helper, "CommandPeer", PermissionSet.NO_PERMISSIONS);
        CommandSourceStack normal = player.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS);
        CommandSourceStack admin = normal.withPermission(PermissionSet.ALL_PERMISSIONS);
        try {
            helper.assertValueEqual(dispatcher.execute("testutilityalias", console), 17, "Alias root");
            helper.assertValueEqual(dispatcher.execute("testutilityalias child", console), 23, "Alias child");
            helper.assertTrue(dispatcher.parse("testutilityalias child", normal).getReader().canRead(), "Alias preserves permission");
            helper.assertTrue(dispatcher.parse("setwarp hidden", normal).getReader().canRead(), "Public warp writes require OP");

            var pos = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
            player.snapTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0, 0);
            dispatcher.execute("sethome base", normal);
            dispatcher.execute("setwarp testwarp", admin);
            dispatcher.execute("teleport " + (pos.getX() + 2) + " " + pos.getY() + " " + pos.getZ(), admin);
            var intermediate = player.position();
            dispatcher.execute("warp testwarp", normal);
            helper.assertValueEqual(player.blockPosition(), pos, "Teleport to warp");
            dispatcher.execute("back", normal);
            helper.assertValueEqual(player.position(), intermediate, "First back reaches previous teleport origin");
            dispatcher.execute("back", normal);
            helper.assertValueEqual(player.blockPosition(), pos, "Second back reaches original position");
            dispatcher.execute("home base", normal);
            helper.assertValueEqual(player.blockPosition(), pos, "Teleport home");
            dispatcher.execute("nickname Demo", normal);
            helper.assertValueEqual(player.getTabListDisplayName().getString(), "Demo", "Nickname changes tab list");
            dispatcher.execute("recording", normal);
            helper.assertTrue(player.getDisplayName().getString().contains("[录制中] Demo"), "Recording changes display name");
            dispatcher.execute("mute CommandTester 30m", admin);
            var file = server.getWorldPath(LevelResource.ROOT).resolve("diversitycore-commands.json");
            var json = com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            var profile = json.getAsJsonObject("profiles").getAsJsonObject(player.getUUID().toString());
            helper.assertTrue(profile.getAsJsonObject("homes").has("base"), "Home persisted");
            helper.assertTrue(profile.get("muteUntil").getAsLong() > System.currentTimeMillis(), "Mute expiry persisted");
            dispatcher.execute("unmute CommandTester", admin);

            peer.snapTo(pos.getX() + 3.5, pos.getY(), pos.getZ() + .5, 0, 0);
            var recipient = peer.createCommandSourceStack();
            dispatcher.execute("tpa CommandPeer", normal);
            dispatcher.execute("tpdeny", recipient);
            helper.assertValueEqual(player.blockPosition(), pos, "Deny leaves player in place");
            dispatcher.execute("tpa CommandPeer", normal);
            dispatcher.execute("tpaccept", recipient);
            helper.assertValueEqual(player.position(), peer.position(), "Accept teleports requester");
            dispatcher.execute("back", normal);
            dispatcher.execute("tpahere CommandPeer", normal);
            dispatcher.execute("tpaccept", recipient);
            helper.assertValueEqual(peer.position(), player.position(), "Accept here teleports recipient");

            dispatcher.execute("invsee CommandPeer", admin);
            var remote = (ChestMenu) player.containerMenu;
            helper.assertTrue(remote.stillValid(player), "OP can edit an online player");
            remote.getSlot(0).setByPlayer(new ItemStack(Items.DIAMOND));
            helper.assertTrue(peer.getInventory().getItem(0).is(Items.DIAMOND), "Inventory edits reach target");
            helper.assertFalse(remote.getSlot(53).mayPlace(new ItemStack(Items.STONE)), "Padding cannot consume items");
            player.closeContainer();

            dispatcher.execute("enderchest CommandPeer", admin);
            ((ChestMenu) player.containerMenu).getSlot(0).setByPlayer(new ItemStack(Items.GOLD_INGOT));
            helper.assertTrue(peer.getEnderChestInventory().getItem(0).is(Items.GOLD_INGOT), "Ender chest edits reach target");
            player.closeContainer();

            dispatcher.execute("open crafting", admin);
            var crafting = (net.minecraft.world.inventory.CraftingMenu) player.containerMenu;
            crafting.getSlot(1).setByPlayer(new ItemStack(Items.OAK_LOG));
            helper.assertTrue(crafting.getSlot(0).getItem().is(Items.OAK_PLANKS), "Virtual crafting uses vanilla recipes");
            player.closeContainer();

            player.getInventory().setSelectedItem(new ItemStack(Items.STONE));
            dispatcher.execute("hat", normal);
            helper.assertTrue(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.STONE), "Hat moves item");
            dispatcher.execute("trashcan", normal);
            helper.assertTrue(player.containerMenu instanceof ChestMenu, "Trash menu opened");
            var trash = ((ChestMenu) player.containerMenu).getContainer();
            trash.setItem(0, new ItemStack(Items.DIAMOND));
            player.closeContainer();
            dispatcher.execute("trashcan", normal);
            helper.assertTrue(((ChestMenu) player.containerMenu).getContainer().isEmpty(), "Trash is fresh on reopen");
            helper.assertFalse(player.getInventory().hasAnyMatching(stack -> stack.is(Items.DIAMOND)), "Trash did not return items");
            player.closeContainer();
            dispatcher.execute("delhome base", normal);
            dispatcher.execute("delwarp testwarp", admin);
            helper.succeed();
        } catch (CommandSyntaxException | java.io.IOException error) {
            helper.fail("Command verification failed: " + error);
        } finally {
            server.getPlayerList().remove(peer);
            server.getPlayerList().remove(player);
        }
    }
    private static void verifyRandomTeleport(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var player = connect(helper, "RandomTeleporter", PermissionSet.NO_PERMISSIONS);
        player.setNoGravity(true);
        var start = player.blockPosition();
        try {
            server.getCommands().getDispatcher().execute("rtp", player.createCommandSourceStack());
        } catch (CommandSyntaxException error) {
            server.getPlayerList().remove(player);
            helper.fail("Random teleport command failed: " + error);
        }
        helper.succeedWhen(() -> {
            var end = player.blockPosition();
            helper.assertTrue(end.getX() != start.getX() || end.getZ() != start.getZ(), "Random teleport arrived");
            helper.assertTrue(level.getFluidState(end).isEmpty(), "Random teleport avoids fluid");
            helper.assertTrue(level.getBlockState(end.below()).isFaceSturdy(level, end.below(), net.minecraft.core.Direction.UP),
                "Random teleport has solid ground");
            server.getPlayerList().remove(player);
        });
    }

    private static ServerPlayer connect(GameTestHelper helper, String name, PermissionSet permissions) {
        var level = helper.getLevel();
        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(java.util.UUID.randomUUID(), name), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public PermissionSet permissions() {
                return permissions;
            }
        };
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }
}
