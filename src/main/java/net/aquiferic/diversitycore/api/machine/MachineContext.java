package net.aquiferic.diversitycore.api.machine;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Access to one machine on the server. Mutations participate in the caller's NeoForge transaction. */
public interface MachineContext extends MachineContextView {
    /** Replaces a slot with a copy of the supplied stack, bypassing external slot roles. */
    void setItem(String slot, ItemStack stack, TransactionContext transaction);
    /** Stores the entire amount if there is enough room. */
    boolean generateEnergy(long amount, TransactionContext transaction);
    /** Spends the entire amount if enough energy is stored. */
    boolean consumeEnergy(long amount, TransactionContext transaction);
    LootContext lootContext(ItemStack queriedStack);
    void markChanged();
}
