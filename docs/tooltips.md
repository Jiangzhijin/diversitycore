# Item tooltip API

Use `ItemTooltips` to append lines to an item's hover tooltip by registry ID. You can target a vanilla item, an item from your mod, or an item from an optional mod. An item ID can have multiple lines, which are appended in declaration order.

## Register on the client

Register in an enqueued `FMLClientSetupEvent` task or on the client main thread during play. The example shows a listener method for a client-only NeoForge subscriber. Use your language files for the keys passed to `Component.translatable`.

```java
import com.mojang.blaze3d.platform.InputConstants;
import net.aquiferic.diversitycore.api.tooltip.ItemTooltips;
import net.aquiferic.diversitycore.api.tooltip.TooltipKey;
import net.aquiferic.diversitycore.api.tooltip.TooltipVisibility;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@SubscribeEvent
public static void onClientSetup(FMLClientSetupEvent event) {
    event.enqueueWork(() -> {
        var pickaxe = Identifier.parse("minecraft:diamond_pickaxe");
        var detailsKey = TooltipKey.key(InputConstants.KEY_K);

        ItemTooltips.add(pickaxe, Component.translatable("example.tooltip.pickaxe"));
        ItemTooltips.add(pickaxe, TooltipVisibility.unlessHeld(TooltipKey.SHIFT),
                Component.translatable("example.tooltip.hold_shift"));
        ItemTooltips.addComponent(pickaxe, TooltipVisibility.whileHeld(TooltipKey.SHIFT),
                DataComponents.DAMAGE, damage -> Component.translatable("example.tooltip.damage", damage));
        ItemTooltips.add(pickaxe, TooltipVisibility.toggle(false, TooltipKey.CTRL, detailsKey),
                stack -> Component.translatable("example.tooltip.remaining_durability",
                        stack.getMaxDamage() - stack.getDamageValue()));
    });
}
```

`addComponent` reads the current stack and calls the formatter when the line is visible and the component is present and allowed by vanilla's tooltip settings. It accepts both built-in and custom `DataComponentType<T>` values. Use the stack callback when a line needs multiple values or other stack properties. Treat the stack as read-only and return `null` from either formatter to omit a line.

## Keyboard controls

| Mode | When the line appears |
| --- | --- |
| `always()` | Whenever the item tooltip is shown |
| `whileHeld(keys...)` | While every specified key is held |
| `unlessHeld(keys...)` | While at least one specified key is released |
| `toggle(initiallyVisible, keys...)` | According to the initial setting, inverted each time the combination goes from released to held in a container screen |

`SHIFT`, `CTRL` and `ALT` accept either side of the keyboard. Use `TooltipKey.key(InputConstants.KEY_*)` for a physical key, including a specific side of a modifier. A combination accepts extra keys and its keys can be pressed in any order.

Toggle combinations are sampled each rendered frame in focused container screens such as inventories and chests. All lines bound to the same combination switch together. If the combination is already held when opening a container or regaining focus, release it before pressing it again. The state persists across containers until you leave the world.
