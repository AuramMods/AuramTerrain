package art.arcane.auramterrain.redwood;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;

/** Paints a surviving BOP child. Only a completely untouched site may return to native placement. */
public final class RedwoodPlacement {
    private static final ResourceLocation FOREST = ResourceLocation.tryParse("biomesoplenty:redwood_forest");
    private static final ResourceLocation SAPLING = ResourceLocation.tryParse("biomesoplenty:redwood_sapling");
    private static final ResourceLocation LOG = ResourceLocation.tryParse("biomesoplenty:redwood_log");
    private static final ResourceLocation WOOD = ResourceLocation.tryParse("biomesoplenty:redwood_wood");
    private static final ResourceLocation LEAVES = ResourceLocation.tryParse("biomesoplenty:redwood_leaves");
    private static final int VERTICAL = 8;

    private RedwoodPlacement() {}

    public static boolean tryPlace(WorldGenRegion region, BlockPos origin, int trunkWidth) {
        if (trunkWidth < 1 || trunkWidth > 3) return false;
        var blocks = region.registryAccess().registryOrThrow(Registries.BLOCK);
        var sapling = blocks.get(SAPLING);
        var timber = blocks.get(trunkWidth == 1 ? LOG : WOOD);
        var leaves = blocks.get(LEAVES);
        if (!(sapling instanceof SaplingBlock) || !(timber instanceof RotatedPillarBlock)
                || !(leaves instanceof LeavesBlock) || !timber.defaultBlockState().is(BlockTags.LOGS)
                || !leaves.defaultBlockState().is(BlockTags.LEAVES)) return false;

        var shape = RedwoodShapes.select(region.getSeed(), origin.getX(), origin.getZ(), trunkWidth);
        return place(new Forest(region, sapling.defaultBlockState(), palette(timber, leaves)), origin, shape);
    }

    private static BlockState[] palette(Block timber, Block leaves) {
        BlockState[] states = new BlockState[10];
        var foliage = leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, false)
                .setValue(LeavesBlock.WATERLOGGED, false);
        for (int i = 1; i <= 6; i++) states[i] = foliage.setValue(LeavesBlock.DISTANCE, i);
        var log = timber.defaultBlockState();
        states[7] = log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        states[VERTICAL] = log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        states[9] = log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        return states;
    }

    static boolean place(Site site, BlockPos origin, RedwoodShapes.Shape shape) {
        int minX = 0, maxX = 0, minZ = 0, maxZ = 0;
        for (int i = 0; i < shape.size(); i++) {
            minX = Math.min(minX, shape.dx(i));
            maxX = Math.max(maxX, shape.dx(i));
            minZ = Math.min(minZ, shape.dz(i));
            maxZ = Math.max(maxZ, shape.dz(i));
        }

        // Region cache, write cutoff and upgrade heights are rectangular. Include the edge callback's halo.
        var low = origin.offset(minX - 1, -1, minZ - 1);
        var high = origin.offset(maxX + 1, shape.height(), maxZ + 1);
        if (high.getY() >= 255 || !site.contains(low) || !site.contains(high)
                || !site.supports(origin) || !site.clear(origin)) return false;

        // Keep the selector's anchor. Raise the entire silhouette over a one-block bank and
        // extend only the feet that need it, never carving the bank or converting the soil.
        int bottom = 0, lift = 0;
        byte[] floor = new byte[(maxX - minX + 1) * (maxZ - minZ + 1)];
        int foot = 0;
        var cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < shape.size(); i++) {
            if (shape.dy(i) != 0) continue;
            cursor.setWithOffset(origin, shape.dx(i), 0, shape.dz(i));
            if (!site.clear(cursor)) {
                if (!site.supports(cursor.above())) return false;
                floor[foot] = 1;
                lift = 1;
            } else if (!site.supports(cursor)) {
                if (!site.contains(low.below()) || !site.supports(cursor.below())) return false;
                floor[foot] = -1;
                bottom = -1;
            }
            foot++;
        }
        if (lift != 0 && (high.getY() + lift >= 255 || !site.contains(high.above()))) return false;

        foot = 0;
        for (int i = 0; i < shape.size(); i++) {
            int top = shape.dy(i) + lift;
            int start = shape.dy(i) == 0 ? floor[foot++] : top;
            for (int y = start; y <= top; y++) {
                cursor.setWithOffset(origin, shape.dx(i), y, shape.dz(i));
                if (!site.clear(cursor)) return false;
            }
        }

        // The immutable shape already contains six-face distances from its own wood. Extra
        // footing is below the crown. Vanilla edge updates reconcile touching canopies.
        var occupied = new BitSetDiscreteVoxelShape(maxX - minX + 1, shape.height() + lift - bottom, maxZ - minZ + 1);
        foot = 0;
        for (int i = 0; i < shape.size(); i++) {
            int top = shape.dy(i) + lift;
            int start = shape.dy(i) == 0 ? floor[foot++] : top;
            for (int y = start; y <= top; y++) {
                cursor.setWithOffset(origin, shape.dx(i), y, shape.dz(i));
                if (!site.write(cursor, y == top ? shape.type(i) : VERTICAL)) {
                    throw new IllegalStateException("Redwood write rejected after validation at " + cursor);
                }
                occupied.fill(shape.dx(i) - minX, y - bottom, shape.dz(i) - minZ);
            }
        }
        site.finish(occupied, origin.offset(minX, bottom, minZ));
        return true;
    }

    interface Site {
        boolean contains(BlockPos pos);
        boolean supports(BlockPos foot);
        boolean clear(BlockPos pos);
        boolean write(BlockPos pos, int type);
        void finish(DiscreteVoxelShape occupied, BlockPos min);
    }

    private record Forest(WorldGenRegion region, BlockState sapling, BlockState[] states) implements Site {
        public boolean contains(BlockPos pos) {
            int x = pos.getX() >> 4, z = pos.getZ() >> 4;
            var center = region.getCenter();
            return Math.abs(x - center.x) <= 1 && Math.abs(z - center.z) <= 1
                    && region.hasChunk(x, z) && !region.isOutsideBuildHeight(pos) && region.ensureCanWrite(pos);
        }

        public boolean supports(BlockPos foot) {
            var below = foot.below();
            var ground = region.getBlockState(below);
            return safe(ground) && ground.isFaceSturdy(region, below, Direction.UP) && sapling.canSurvive(region, foot);
        }

        public boolean clear(BlockPos pos) {
            var state = region.getBlockState(pos);
            if (!safe(state)) return false;
            if (!state.isAir() && !(state.canBeReplaced() && state.is(BlockTags.REPLACEABLE_BY_TREES)
                    && state.getCollisionShape(region, pos).isEmpty())) return false;
            return region.getBiome(pos).is(FOREST);
        }

        private static boolean safe(BlockState state) {
            return !state.hasBlockEntity() && state.getFluidState().isEmpty()
                    && !state.is(BlockTags.FEATURES_CANNOT_REPLACE) && !state.is(BlockTags.LOGS)
                    && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.SAPLINGS);
        }

        public boolean write(BlockPos pos, int type) {
            return region.setBlock(pos, states[type], Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE);
        }

        public void finish(DiscreteVoxelShape occupied, BlockPos min) {
            StructureTemplate.updateShapeAtEdge(region, Block.UPDATE_ALL, occupied, min.getX(), min.getY(), min.getZ());
        }
    }
}
