package net.aquiferic.diversitycore.verification;

import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.aquiferic.diversitycore.api.recipe.viewer.RecipeDisplay;
import net.aquiferic.diversitycore.content.machine.FuelGenerator;
import net.aquiferic.diversitycore.registry.ModBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;

@JeiPlugin
public final class MachineJeiVerification implements IModPlugin {
    private static IJeiRuntime runtime;

    @Override public Identifier getPluginUid() { return Identifier.parse("diversitycore_verification:viewer"); }
    @Override public void onRuntimeAvailable(IJeiRuntime value) { runtime = value; }
    @Override public void onRuntimeUnavailable() { runtime = null; }
    static boolean ready() { return runtime != null; }

    static void verify(boolean reloaded) {
        var manager = runtime.getRecipeManager();
        var fuelType = IRecipeType.create(FuelGenerator.CATEGORY, RecipeDisplay.class);
        var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(
            RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, Items.COAL.getDefaultInstance());
        var coalUses = manager.createRecipeLookup(fuelType).limitFocus(List.of(focus)).get().toList();
        require(coalUses.size() == 1, "JEI coal uses should contain exactly one generator entry");
        require(coalUses.getFirst().lines().size() == 3 && manager.getRecipeCategory(fuelType).getHeight() == 58,
            "JEI generator layout fits three lines in 58 pixels");
        require(manager.createCraftingStationLookup(fuelType).getItemStack().anyMatch(stack -> stack.is(ModBlocks.GENERATOR.item().get())),
            "JEI registers the generator as the station for its fuel recipes");
        var fixtureType = IRecipeType.create(MachineVerification.CATEGORY, RecipeDisplay.class);
        var recipes = manager.createRecipeLookup(fixtureType).get().toList();
        require(recipes.size() == 1 && recipes.getFirst().lines().contains(Component.literal("Revision " + (reloaded ? 1 : 0))),
            "JEI must replace native displays after reload");
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
