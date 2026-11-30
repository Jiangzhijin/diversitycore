package net.aquiferic.diversitycore.verification;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.aquiferic.diversitycore.api.registry.ContentRegistry;
import net.aquiferic.diversitycore.api.registry.HangingVineEntry;
import net.aquiferic.diversitycore.api.registry.VineEntry;
import net.aquiferic.diversitycore.api.registry.VineLightMode;
import net.aquiferic.diversitycore.content.block.HangingVineCanopy;
import net.aquiferic.diversitycore.util.QS;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

final class VineVerification {
    private static final String SUPPORTS = "diversitycore_verification:vine_supports";
    private static final String TRELLISES = "diversitycore_verification:vine_trellises";
    private static final String VINE_TEXTURE = "diversitycore_verification:block/test_vine";
    private static final BlockPos POS = new BlockPos(2, 4, 2);
    private static VineEntry surface, surfaceDefault;
    private static HangingVineEntry hanging, capped, dark, naturalOnly;

    private VineVerification() {}

    static void register(ContentRegistry registry, Map<String, Consumer<GameTestHelper>> tests) {
        registry.tags().block(SUPPORTS).add("minecraft:stone", "minecraft:glass_pane", "minecraft:oak_leaves", "minecraft:furnace");
        registry.tags().block(TRELLISES).add("minecraft:furnace");
        surface = registry.crops().createVine("fruiting_vine", "vine_berries")
                .plantableOn(SUPPORTS).displayName("Fruiting Vine").texture(VINE_TEXTURE)
                .berry(item -> item.displayName("Vine Berries").texture("minecraft:item/glow_berries")).register();
        surfaceDefault = registry.crops().createVine("default_vine", "default_vine_berries")
                .texture(VINE_TEXTURE)
                .berry(item -> item.texture("minecraft:item/glow_berries")).register();
        hanging = registry.crops().createHangingVine("hanging_vine", "hanging_berries")
                .plantableOn(SUPPORTS).allowNonSturdySupport(BlockTags.LEAVES).maxAge(2).lightMode(VineLightMode.ONLY_MATURE)
                .trellisCanopy(QS.blt(TRELLISES))
                .displayName("Hanging Vine").texture(VINE_TEXTURE)
                .berry(item -> item.texture("minecraft:item/glow_berries")).register();
        capped = registry.crops().createHangingVine("stopped_vine", "stopped_berries")
                .maxAge(0).lightMode(VineLightMode.ALWAYS).texture(VINE_TEXTURE)
                .berry(item -> item.texture("minecraft:item/glow_berries")).register();
        dark = registry.crops().createHangingVine("dark_vine", "dark_berries")
                .texture(VINE_TEXTURE)
                .berry(item -> item.texture("minecraft:item/glow_berries")).register();
        naturalOnly = registry.crops().createHangingVine("natural_only_vine", "natural_only_berries")
                .allowManualExtension(false).maxAge(2).texture(VINE_TEXTURE)
                .berry(item -> item.texture("minecraft:item/glow_berries")).register();
        tests.put("vine_surface_berries", VineVerification::surfaceBerries);
        tests.put("vine_surface_support_and_spread", VineVerification::surfaceSupportAndSpread);
        tests.put("vine_hanging_support", VineVerification::hangingSupport);
        tests.put("vine_hanging_age", VineVerification::hangingAge);
        tests.put("vine_hanging_no_manual_extension", VineVerification::hangingNoManualExtension);
        tests.put("vine_hanging_canopy", VineVerification::hangingCanopy);
        tests.put("vine_hanging_fruiting", VineVerification::hangingFruiting);
        tests.put("vine_hanging_light", VineVerification::hangingLight);
    }

    private static void surfaceBerries(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(POS);
        var player = h.makeMockServerPlayer(GameType.SURVIVAL);
        var vineItem = surface.item().get();
        var berry = surface.berry().get();
        var block = surface.block().get();
        level.setBlockAndUpdate(pos.north(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.east().north(), Blocks.STONE.defaultBlockState());
        use(player, vineItem, pos.north(), Direction.SOUTH);
        use(player, berry, pos.east().north(), Direction.SOUTH);
        h.assertTrue(level.getBlockState(pos).is(block) && level.getBlockState(pos.east()).is(block),
                "Both planting items place the surface vine");
        var state = level.getBlockState(pos);
        h.assertTrue(state.is(BlockTags.CLIMBABLE) && state.getValue(VineBlock.NORTH) && !state.getValue(CaveVines.BERRIES),
                "A planted vine is attached, climbable and starts unripe");
        h.assertTrue(block.getCloneItemStack(level, pos, state, false, player).is(vineItem),
                "Picking the vine returns the vine item");
        h.assertTrue(Block.getDrops(state, level, pos, null).isEmpty(), "Breaking an unripe vine by hand drops nothing");

        fertilize(h, pos);
        var ripe = level.getBlockState(pos);
        h.assertTrue(ripe.getValue(CaveVines.BERRIES) && !level.getBlockState(pos.east()).getValue(CaveVines.BERRIES),
                "Each vine segment fruits independently");
        var byHand = Block.getDrops(ripe, level, pos, null);
        var withShears = Block.getDrops(ripe, level, pos, null, player, new ItemStack(Items.SHEARS));
        h.assertTrue(byHand.size() == 1 && byHand.getFirst().is(berry), "Breaking a ripe vine drops a berry");
        h.assertTrue(withShears.size() == 2 && withShears.stream().anyMatch(stack -> stack.is(vineItem))
                && withShears.stream().anyMatch(stack -> stack.is(berry)), "Shears also drop the vine item");
        harvest(h, player, pos, berry);

        var spreadRule = GameRules.SPREAD_VINES;
        boolean spread = level.getGameRules().get(spreadRule);
        level.getGameRules().set(spreadRule, false, level.getServer());
        try {
            withForcedGrowth(pos, () -> level.getBlockState(pos).randomTick(level, pos, RandomSource.create(0)));
        } finally {
            level.getGameRules().set(spreadRule, spread, level.getServer());
        }
        h.assertTrue(level.getBlockState(pos).getValue(CaveVines.BERRIES), "Vines can fruit again while spreading is disabled");
        h.succeed();
    }

    private static void surfaceSupportAndSpread(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(POS.below());
        var player = h.makeMockServerPlayer(GameType.SURVIVAL);
        var vine = surface.block().get();
        var northFace = vine.defaultBlockState().setValue(VineBlock.NORTH, true);
        level.setBlockAndUpdate(pos.north(), Blocks.OAK_PLANKS.defaultBlockState());
        use(player, surface.item().get(), pos.north(), Direction.SOUTH);
        h.assertTrue(level.getBlockState(pos).isAir(), "Excluded sturdy faces reject planting");
        use(player, surfaceDefault.item().get(), pos.north(), Direction.SOUTH);
        h.assertTrue(level.getBlockState(pos).is(surfaceDefault.block().get()), "Unrestricted vines use vanilla support");
        level.removeBlock(pos, false);
        level.setBlockAndUpdate(pos.north(), Blocks.GLASS_PANE.defaultBlockState());
        h.assertTrue(!northFace.canSurvive(level, pos), "Tagged panes still require a valid face");

        level.setBlockAndUpdate(pos.north(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.east().north(), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(pos, northFace.setValue(CaveVines.BERRIES, true));
        tickSpread(h, pos, Direction.EAST, pos.east());
        h.assertTrue(level.getBlockState(pos.east()).isAir(), "Spread cannot use an excluded face");
        level.setBlockAndUpdate(pos.east().north(), Blocks.STONE.defaultBlockState());
        tickSpread(h, pos, Direction.EAST, pos.east());
        h.assertTrue(level.getBlockState(pos.east()).is(vine), "Spread uses a permitted sturdy face");
        level.setBlockAndUpdate(pos.above().north(), Blocks.STONE.defaultBlockState());
        tickSpread(h, pos, Direction.UP, pos.above());
        h.assertTrue(level.getBlockState(pos.above()).is(vine), "Vine spreads upward against a permitted face: "
                + level.getBlockState(pos.above()));
        h.assertTrue(!level.getBlockState(pos.above()).getValue(CaveVines.BERRIES), "New segments start unripe");
        h.assertTrue(level.getBlockState(pos).getValue(CaveVines.BERRIES), "The original segment stays ripe");
        level.removeBlock(pos.above(), false);
        level.removeBlock(pos.north(), false);
        h.assertTrue(level.getBlockState(pos).isAir(), "Surface vine loses its last attachment when the support is removed");
        h.succeed();
    }

    private static void tickSpread(GameTestHelper h, BlockPos source, Direction direction, BlockPos target) {
        var level = h.getLevel();
        // The direction and the face coin flips come from the argument. The vanilla spread gate uses the level RNG.
        int seed = IntStream.range(0, 100).filter(i -> {
            var random = RandomSource.create(i);
            return Direction.getRandom(random) == direction && (direction != Direction.UP || !random.nextBoolean());
        }).findFirst().orElseThrow();
        for (int attempt = 0; attempt < 100 && level.getBlockState(target).isAir(); attempt++) {
            level.getBlockState(source).randomTick(level, source, RandomSource.create(seed));
        }
    }

    private static void hangingSupport(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(POS);
        var player = h.makeMockServerPlayer(GameType.SURVIVAL);
        level.setBlockAndUpdate(pos.above(), Blocks.OAK_PLANKS.defaultBlockState());
        use(player, hanging.berry().get(), pos.above(), Direction.DOWN);
        h.assertTrue(level.getBlockState(pos).isAir(), "Excluded ceilings reject planting");
        use(player, capped.berry().get(), pos.above(), Direction.DOWN);
        h.assertTrue(level.getBlockState(pos).is(capped.head().get()), "Unrestricted hanging vines use vanilla support");
        level.removeBlock(pos, false);
        level.setBlockAndUpdate(pos.above(), Blocks.GLASS_PANE.defaultBlockState());
        h.assertTrue(!hanging.head().get().defaultBlockState().canSurvive(level, pos), "Hanging vines still require a sturdy face");
        level.setBlockAndUpdate(pos.above(), Blocks.SPRUCE_LEAVES.defaultBlockState());
        h.assertTrue(!hanging.head().get().defaultBlockState().canSurvive(level, pos), "The planting tag still filters leaves");
        level.setBlockAndUpdate(pos.above(), Blocks.OAK_LEAVES.defaultBlockState());
        h.assertTrue(!capped.head().get().defaultBlockState().canSurvive(level, pos), "Unrestricted vines retain vanilla support rules");
        use(player, hanging.berry().get(), pos.above(), Direction.DOWN);
        use(player, hanging.berry().get(), pos, Direction.DOWN);
        h.assertTrue(level.getBlockState(pos).is(hanging.body().get())
                && level.getBlockState(pos.below()).is(hanging.head().get()), "Opted-in leaves support both vine parts");
        level.removeBlock(pos.above(), false);
        h.runAfterDelay(5, () -> {
            h.assertTrue(level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).isAir(),
                    "Removing the ceiling drops both vine segments");
            h.succeed();
        });
    }

    private static void hangingAge(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(POS);
        var player = h.makeMockServerPlayer(GameType.SURVIVAL);
        var berry = hanging.berry().get();
        var age = GrowingPlantHeadBlock.AGE;
        level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        use(player, berry, pos.above(), Direction.DOWN);
        h.assertValueEqual(level.getBlockState(pos).getValue(age), 0, "Planted tip starts at zero");
        for (int i = 0; i < 2; i++) {
            var headPos = pos.below(i);
            withForcedGrowth(headPos.below(),
                    () -> level.getBlockState(headPos).randomTick(level, headPos, RandomSource.create(0)));
            h.assertTrue(level.getBlockState(headPos).is(hanging.body().get()), "Old tip becomes a body");
            h.assertValueEqual(level.getBlockState(headPos).getValue(age), i, "Body retains the original age");
            var newTip = level.getBlockState(headPos.below());
            h.assertValueEqual(newTip.getValue(age), i + 1, "Natural growth adds one age");
            h.assertTrue(!newTip.getValue(CaveVines.BERRIES), "New segments start unripe");
        }
        var tip = pos.below(2);
        withForcedGrowth(tip.below(), () -> level.getBlockState(tip).randomTick(level, tip, RandomSource.create(0)));
        h.assertTrue(level.getBlockState(tip).isRandomlyTicking() && level.getBlockState(tip.below()).isAir(),
                "The tip does not extend beyond maxAge even with forced crop growth");
        fertilize(h, tip);
        h.assertTrue(level.getBlockState(tip).getValue(CaveVines.BERRIES), "A capped tip can still fruit");
        use(player, berry, tip, Direction.DOWN);
        h.assertValueEqual(level.getBlockState(tip.below()).getValue(age), 0, "Manual extension starts from zero");
        h.assertTrue(level.getBlockState(tip).getValue(CaveVines.BERRIES), "Conversion to a body preserves berries");
        level.removeBlock(tip.below(), false);
        h.assertTrue(level.getBlockState(tip).is(hanging.head().get()) && level.getBlockState(tip).getValue(CaveVines.BERRIES),
                "Shortening restores a fruiting tip");
        h.assertValueEqual(level.getBlockState(tip).getValue(age), 2, "Shortening restores the previous age");
        h.succeed();
    }

    private static void hangingFruiting(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(POS);
        var tipPos = pos.below();
        var age = GrowingPlantHeadBlock.AGE;
        var random = RandomSource.create(0);
        level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, hanging.head().get().defaultBlockState().setValue(age, 2));
        withForcedGrowth(pos, () -> level.getBlockState(pos).randomTick(level, pos, random));
        var ripeCappedTip = level.getBlockState(pos);
        h.assertTrue(ripeCappedTip.getValue(CaveVines.BERRIES) && !ripeCappedTip.isRandomlyTicking()
                && level.getBlockState(tipPos).isAir(), "An unripe capped tip fruits without growing");

        level.setBlockAndUpdate(tipPos, hanging.head().get().defaultBlockState());
        level.setBlockAndUpdate(tipPos.below(), Blocks.STONE.defaultBlockState());
        withForcedGrowth(tipPos, () -> level.getBlockState(tipPos).randomTick(level, tipPos, random));
        h.assertTrue(level.getBlockState(tipPos).getValue(CaveVines.BERRIES)
                && level.getBlockState(tipPos).getValue(age) == 0, "An obstructed tip fruits without advancing age");

        var player = h.makeMockServerPlayer(GameType.SURVIVAL);
        harvest(h, player, pos, hanging.berry().get());
        var unripeBody = level.getBlockState(pos);
        h.assertTrue(unripeBody.is(hanging.body().get()) && unripeBody.isRandomlyTicking(),
                "A harvested body can receive random ticks");
        withForcedGrowth(pos, () -> unripeBody.randomTick(level, pos, random));
        var ripeBody = level.getBlockState(pos);
        h.assertTrue(ripeBody.getValue(CaveVines.BERRIES) && !ripeBody.isRandomlyTicking()
                && ripeBody.getValue(age) == 2, "The body fruits again independently and keeps its age");
        h.succeed();
    }

    private static void hangingNoManualExtension(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(POS);
        var below = pos.below();
        var player = h.makeMockServerPlayer(GameType.SURVIVAL);
        var berry = naturalOnly.berry().get();
        var head = naturalOnly.head().get();
        var body = naturalOnly.body().get();
        level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        use(player, berry, pos.above(), Direction.DOWN);
        h.assertTrue(level.getBlockState(pos).is(head) && player.getMainHandItem().getCount() == 1,
                "First planting succeeds with manual extension disabled");

        use(player, berry, pos, Direction.DOWN);
        h.assertTrue(level.getBlockState(below).isAir() && player.getMainHandItem().getCount() == 2,
                "Planting below a tip is rejected without consuming a berry");
        withForcedGrowth(below, () -> level.getBlockState(pos).randomTick(level, pos, RandomSource.create(0)));
        h.assertTrue(level.getBlockState(pos).is(body) && level.getBlockState(below).is(head),
                "Natural growth still extends the vine");

        level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        h.assertTrue(level.getBlockState(pos).is(body), "The shortened body is kept for the placement check");
        use(player, berry, pos, Direction.DOWN);
        h.assertTrue(level.getBlockState(below).isAir() && player.getMainHandItem().getCount() == 2,
                "Planting below an existing body is also rejected");

        level.setBlockAndUpdate(below, head.defaultBlockState());
        level.removeBlock(pos, false);
        use(player, berry, pos.above(), Direction.DOWN);
        h.assertTrue(level.getBlockState(pos).isAir() && level.getBlockState(below).is(head)
                && player.getMainHandItem().getCount() == 2, "Planting above an existing vine is rejected");

        level.setBlockAndUpdate(below, hanging.head().get().defaultBlockState());
        use(player, berry, pos.above(), Direction.DOWN);
        h.assertTrue(level.getBlockState(pos).is(head) && player.getMainHandItem().getCount() == 1,
                "A different vine below does not prevent planting");
        h.succeed();
    }

    private static void hangingCanopy(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(POS);
        var support = pos.above();
        var attached = HangingVineCanopy.ATTACHED;
        var facing = BlockStateProperties.HORIZONTAL_FACING;
        var furnace = Blocks.FURNACE.defaultBlockState();
        var player = h.makeMockServerPlayer(GameType.SURVIVAL);
        level.setBlockAndUpdate(support, furnace.setValue(facing, Direction.NORTH));
        use(player, hanging.berry().get(), support, Direction.DOWN);
        h.assertValueEqual(level.getBlockState(pos).getValue(attached), HangingVineCanopy.X, "North-facing trellis uses the X axis");
        level.setBlockAndUpdate(support, furnace.setValue(facing, Direction.EAST));
        h.assertValueEqual(level.getBlockState(pos).getValue(attached), HangingVineCanopy.Z, "Rotating the support updates the canopy");

        withForcedGrowth(pos.below(), () -> level.getBlockState(pos).randomTick(level, pos, RandomSource.create(0)));
        h.assertTrue(level.getBlockState(pos).is(hanging.body().get())
                && level.getBlockState(pos).getValue(attached) == HangingVineCanopy.Z, "The body directly beneath the trellis keeps the canopy");
        h.assertValueEqual(level.getBlockState(pos.below()).getValue(attached), HangingVineCanopy.NONE, "The lower tip has no canopy");
        level.removeBlock(pos.below(), false);
        h.assertTrue(level.getBlockState(pos).is(hanging.head().get())
                && level.getBlockState(pos).getValue(attached) == HangingVineCanopy.Z, "Restoring the tip keeps the canopy");

        level.setBlockAndUpdate(support, Blocks.STONE.defaultBlockState());
        h.assertValueEqual(level.getBlockState(pos).getValue(attached), HangingVineCanopy.NONE, "Ordinary supports have no canopy");
        level.setBlockAndUpdate(support, furnace.setValue(facing, Direction.SOUTH));
        level.setBlock(pos, level.getBlockState(pos).setValue(attached, HangingVineCanopy.NONE),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        NeoForge.EVENT_BUS.post(new ChunkEvent.Load(level.getChunkAt(pos), false));
        h.runAfterDelay(3, () -> {
            h.assertValueEqual(level.getBlockState(pos).getValue(attached), HangingVineCanopy.X, "Chunk load refreshes saved vines");
            h.succeed();
        });
    }

    @SuppressWarnings("deprecation")
    private static void hangingLight(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockServerPlayer(GameType.SURVIVAL);
        for (var entry : List.of(hanging, capped, dark)) {
            var pos = h.absolutePos(POS);
            level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
            use(player, entry.berry().get(), pos.above(), Direction.DOWN);
            if (entry == capped) {
                withForcedGrowth(pos.below(), () -> level.getBlockState(pos).randomTick(level, pos, RandomSource.create(0)));
                h.assertTrue(level.getBlockState(pos.below()).isAir(),
                        "maxAge(0) disables natural extension");
            }
            use(player, entry.berry().get(), pos, Direction.DOWN);
            for (var segment : List.of(pos, pos.below())) {
                int unripe = entry == capped ? 14 : 0;
                int ripe = entry == dark ? 0 : 14;
                h.assertTrue(level.getBlockState(segment).is(BlockTags.CLIMBABLE), "Both vine parts are climbable");
                h.assertValueEqual(level.getBlockState(segment).getLightEmission(), unripe, "Unripe light output");
                fertilize(h, segment);
                h.assertValueEqual(level.getBlockState(segment).getLightEmission(), ripe, "Ripe light output");
                harvest(h, player, segment, entry.berry().get());
                h.assertValueEqual(level.getBlockState(segment).getLightEmission(), unripe, "Light output after picking");
            }
            level.removeBlock(pos.below(), false);
            level.removeBlock(pos, false);
        }
        h.succeed();
    }

    private static void withForcedGrowth(BlockPos pos, Runnable tick) {
        Consumer<CropGrowEvent.Pre> force = event -> {
            if (event.getPos().equals(pos)) event.setResult(CropGrowEvent.Pre.Result.GROW);
        };
        NeoForge.EVENT_BUS.addListener(force);
        try {
            tick.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(force);
        }
    }

    private static void fertilize(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        var state = level.getBlockState(pos);
        var plant = (BonemealableBlock) state.getBlock();
        h.assertTrue(plant.isValidBonemealTarget(level, pos, state, BonemealSource.INTERACTION), "Unripe segment accepts bonemeal");
        plant.performBonemeal(level, level.getRandom(), pos, state, BonemealSource.INTERACTION);
    }

    private static void harvest(GameTestHelper h, Player player, BlockPos pos, Item berry) {
        var level = h.getLevel();
        var box = new AABB(pos).inflate(1);
        var state = level.getBlockState(pos);
        var oldDrops = level.getEntitiesOfClass(ItemEntity.class, box);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.assertTrue(state.useWithoutItem(level, player, hit(pos, Direction.UP)).consumesAction(), "Ripe segment is harvestable");
        h.assertTrue(!level.getBlockState(pos).getValue(CaveVines.BERRIES), "Harvest clears ripeness");
        var newDrops = level.getEntitiesOfClass(ItemEntity.class, box).stream().filter(item -> !oldDrops.contains(item)).toList();
        h.assertTrue(newDrops.size() == 1 && newDrops.getFirst().getItem().is(berry)
                && newDrops.getFirst().getItem().getCount() == 1, "Harvest drops exactly one registered berry");
    }

    private static void use(Player player, Item item, BlockPos pos, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, 2));
        item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(pos, face)));
    }

    private static BlockHitResult hit(BlockPos pos, Direction face) {
        return new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
    }
}
