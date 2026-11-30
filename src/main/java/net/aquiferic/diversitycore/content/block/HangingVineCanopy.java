package net.aquiferic.diversitycore.content.block;

import net.aquiferic.diversitycore.DiversityCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.ticks.ScheduledTick;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.jspecify.annotations.Nullable;

/** The canopy attachment and its texture axis, stored on the vine below the trellis. */
@EventBusSubscriber(modid = DiversityCore.MODID)
public enum HangingVineCanopy implements StringRepresentable {
    NONE("none"),
    X("x"),
    Z("z");

    public static final EnumProperty<HangingVineCanopy> ATTACHED = EnumProperty.create("attached", HangingVineCanopy.class);
    private final String name;

    HangingVineCanopy(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    static BlockState update(BlockState state, @Nullable TagKey<Block> tag, BlockGetter level, BlockPos pos) {
        if (tag == null || !state.hasProperty(ATTACHED)) return state;
        var support = level.getBlockState(pos.above());
        if (!support.is(tag)) return state.setValue(ATTACHED, NONE);
        var facing = support.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(Direction.NORTH);
        return state.setValue(ATTACHED, facing.getAxis() == Direction.Axis.Z ? X : Z);
    }

    static void refresh(ServerLevel level, BlockPos pos, Block block, @Nullable TagKey<Block> tag) {
        if (tag == null) return;
        var current = level.getBlockState(pos);
        if (!current.is(block)) return;
        var updated = update(current, tag, level, pos);
        if (updated != current) {
            level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
        }
    }

    /** Reconciles existing vines whose saved states did not yet include a canopy. */
    @SubscribeEvent
    public static void refreshLoadedVines(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            var chunk = event.getChunk();
            chunk.findBlocks(state -> state.hasProperty(ATTACHED), (pos, state) -> {
                var tag = switch (state.getBlock()) {
                    case HangingVineHeadBlock head -> head.trellisSupports();
                    case HangingVineBodyBlock body -> body.getHeadBlock().trellisSupports();
                    default -> null;
                };
                if (update(state, tag, chunk, pos) != state) {
                    // Schedule on the still-loading chunk without requesting it from the level.
                    chunk.getBlockTicks().schedule(new ScheduledTick<>(state.getBlock(), pos, level.getGameTime() + 1,
                            level.nextSubTickCount()));
                }
            });
        }
    }
}
