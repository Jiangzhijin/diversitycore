package net.aquiferic.diversitycore.command;

import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

final class UtilityMenus {
    private UtilityMenus() {}

    static void inventory(ServerPlayer viewer, ServerPlayer owner) {
        var view = new RemoteContainer(owner, owner.getInventory(), 54);
        viewer.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new ChestMenu(MenuType.GENERIC_9x6, id, inventory, view, 6) {
            @Override
            protected Slot addSlot(Slot slot) {
                if (slot.container instanceof RemoteContainer remote && !remote.real(slot.getContainerSlot())) {
                    return super.addSlot(new Slot(slot.container, slot.getContainerSlot(), slot.x, slot.y) {
                        @Override public boolean mayPlace(ItemStack stack) { return false; }
                        @Override public boolean mayPickup(Player user) { return false; }
                    });
                }
                return super.addSlot(slot);
            }
        },
            Component.literal(owner.getScoreboardName() + " 的背包")));
    }

    static void enderChest(ServerPlayer viewer, ServerPlayer owner) {
        var view = new RemoteContainer(owner, owner.getEnderChestInventory(), 27);
        viewer.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> ChestMenu.threeRows(id, inventory, view),
            Component.literal(owner.getScoreboardName() + " 的末影箱")));
    }

    static MenuConstructor virtual(ServerPlayer player, String menu) {
        var access = ContainerLevelAccess.create(player.level(), player.blockPosition());
        return (id, inventory, ignored) -> switch (menu) {
            case "crafting" -> new CraftingMenu(id, inventory, access) {
                @Override public boolean stillValid(Player user) { return allowed(user); }
            };
            case "anvil" -> new AnvilMenu(id, inventory, access) {
                @Override public boolean stillValid(Player user) { return allowed(user); }
            };
            case "smithing" -> new SmithingMenu(id, inventory, access) {
                @Override public boolean stillValid(Player user) { return allowed(user); }
            };
            case "stonecutter" -> new StonecutterMenu(id, inventory, access) {
                @Override public boolean stillValid(Player user) { return allowed(user); }
            };
            default -> throw new IllegalArgumentException(menu);
        };
    }

    private static boolean allowed(Player user) {
        return user instanceof ServerPlayer player && player.isAlive()
            && Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(player.createCommandSourceStack());
    }

    static int offlineStat(MinecraftServer server, UUID player, Identifier stat) {
        var path = server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(player + ".json");
        return new ServerStatsCounter(server, path).getValue(Stats.CUSTOM.get(stat));
    }

    private record RemoteContainer(ServerPlayer owner, Container contents, int size) implements Container {
        @Override public int getContainerSize() { return size; }
        @Override public boolean isEmpty() { return contents.isEmpty(); }
        @Override public ItemStack getItem(int slot) { return real(slot) ? contents.getItem(slot) : ItemStack.EMPTY; }
        @Override public ItemStack removeItem(int slot, int count) {
            return real(slot) ? contents.removeItem(slot, count) : ItemStack.EMPTY;
        }
        @Override public ItemStack removeItemNoUpdate(int slot) {
            return real(slot) ? contents.removeItemNoUpdate(slot) : ItemStack.EMPTY;
        }
        @Override public void setItem(int slot, ItemStack stack) {
            if (real(slot)) contents.setItem(slot, stack);
        }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            return real(slot) && contents.canPlaceItem(slot, stack);
        }
        @Override public void setChanged() { contents.setChanged(); }
        @Override public void clearContent() { contents.clearContent(); }

        @Override public boolean stillValid(Player user) {
            return allowed(user) && owner.isAlive()
                && owner.level().getServer().getPlayerList().getPlayer(owner.getUUID()) == owner;
        }

        private boolean real(int slot) {
            return slot >= 0 && slot < contents.getContainerSize();
        }
    }
}
