package com.veilrealms.block;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.realm.Realm;
import com.veilrealms.realm.SkyIslands;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.world.GiantMushroomFeature;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A 2x2 pool set in the ground that links the overworld with one realm. */
public class VeilPortalBlock extends Block implements Portal {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 13, 16);
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private final Realm realm;

    public VeilPortalBlock(Realm realm, Properties properties) {
        super(properties);
        this.realm = realm;
    }

    // ---------------------------------------------------------------- lighting
    /** Turns the 2x2 water pool containing {@code water} into a portal; false if it is not a valid pool. */
    public static boolean light(ServerLevel level, BlockPos water, Realm realm) {
        for (int ox = -1; ox <= 0; ox++) {
            for (int oz = -1; oz <= 0; oz++) {
                BlockPos corner = water.offset(ox, 0, oz);
                if (isPool(level, corner)) {
                    for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(1, 0, 1))) {
                        level.setBlock(p, realm.portal().defaultBlockState(), PLACE_FLAGS);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isPool(LevelReader level, BlockPos corner) {
        for (int x = -1; x <= 2; x++) {
            for (int z = -1; z <= 2; z++) {
                BlockPos p = corner.offset(x, 0, z);
                boolean insideX = x == 0 || x == 1, insideZ = z == 0 || z == 1;
                if (insideX && insideZ) {
                    if (!level.getFluidState(p).isSourceOfType(Fluids.WATER) || !level.getBlockState(p).is(Blocks.WATER)) return false;
                    if (!isEdge(level, p.below())) return false;
                } else if (insideX || insideZ) {
                    if (!isEdge(level, p)) return false;
                }
            }
        }
        return true;
    }

    private static boolean isEdge(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (side != Direction.UP && !neighbor.is(this) && !neighbor.isFaceSturdy(level, neighborPos, Direction.UP)) {
            return Blocks.WATER.defaultBlockState();
        }
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    // ---------------------------------------------------------------- travel
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity.canUsePortal(false)) entity.setAsInsidePortal(this, pos);
    }

    @Override
    public int getPortalTransitionTime(ServerLevel level, Entity entity) {
        return entity instanceof Player player && !player.getAbilities().invulnerable ? 40 : 1;
    }

    @Override
    public Portal.Transition getLocalTransition() {
        return Portal.Transition.CONFUSION;
    }

    @Nullable
    @Override
    public DimensionTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
        ServerLevel target = level.getServer().getLevel(level.dimension() == realm.dimension ? Level.OVERWORLD : realm.dimension);
        if (target == null) return null;
        BlockPos around = target.getWorldBorder().clampToBounds(pos.getX(), pos.getY(), pos.getZ());
        BlockPos portal = findPortal(target, around);
        if (portal == null) portal = buildPortal(target, around);
        return new DimensionTransition(target, new Vec3(portal.getX() + 0.5, portal.getY() + 1, portal.getZ() + 0.5), Vec3.ZERO,
                entity.getYRot(), entity.getXRot(), DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET));
    }

    @Nullable
    private BlockPos findPortal(ServerLevel level, BlockPos around) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                LevelChunk chunk = level.getChunk((around.getX() >> 4) + cx, (around.getZ() >> 4) + cz);
                for (int i = 0; i < chunk.getSectionsCount(); i++) {
                    LevelChunkSection section = chunk.getSection(i);
                    if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(this))) continue;
                    BlockPos origin = new BlockPos(chunk.getPos().getMinBlockX(), level.getSectionYFromSectionIndex(i) << 4, chunk.getPos().getMinBlockZ());
                    for (int n = 0; n < 4096; n++) {
                        int x = n & 15, y = n >> 8, z = n >> 4 & 15;
                        if (!section.getBlockState(x, y, z).is(this)) continue;
                        BlockPos p = origin.offset(x, y, z);
                        double d = p.distSqr(around.atY(p.getY()));
                        if (d < bestDistance) {
                            bestDistance = d;
                            best = p;
                        }
                    }
                }
            }
        }
        return best;
    }

    private BlockPos buildPortal(ServerLevel level, BlockPos around) {
        BlockPos corner = level.dimension() == Realm.SKY.dimension ? betweenIslands(level, around) : level.dimension() == Realm.FUNGAL.dimension ? forestFloor(level, around) : level.dimensionType().hasCeiling() ? belowRoof(level, around) : onSurface(level, around);
        for (int x = -1; x <= 2; x++) {
            for (int z = -1; z <= 2; z++) {
                BlockPos p = corner.offset(x, 0, z);
                boolean pool = x >= 0 && x <= 1 && z >= 0 && z <= 1;
                level.setBlock(p.below(), realm.frame().defaultBlockState(), PLACE_FLAGS);
                level.setBlock(p, pool ? defaultBlockState() : realm.frame().defaultBlockState(), PLACE_FLAGS);
                for (int up = 1; up <= 4; up++) level.setBlock(p.above(up), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        return corner;
    }

    /**
     * On the nearest island if it is close. Otherwise the portal floats exactly here, where the next trip finds it
     * again, and a path of clouds leads to the land.
     */
    private static BlockPos betweenIslands(ServerLevel level, BlockPos around) {
        BlockPos land = SkyIslands.nearestLand(level, around);
        if (land == null) return around.atY(100);
        if (Math.max(Math.abs(land.getX() - around.getX()), Math.abs(land.getZ() - around.getZ())) <= 30) return land;
        BlockPos corner = around.atY(land.getY());
        BlockState cloud = ModBlocks.CLOUD.get().defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(corner.offset(-4, -1, -4), corner.offset(5, 0, 5))) {
            double r = Math.hypot(p.getX() - corner.getX() - 0.5, p.getZ() - corner.getZ() - 0.5);
            if (r < (p.getY() == corner.getY() ? 5 : 3.5) && level.isEmptyBlock(p)) level.setBlock(p, cloud, PLACE_FLAGS);
        }
        int steps = (int) Math.ceil(Math.hypot(land.getX() - corner.getX(), land.getZ() - corner.getZ()));
        for (int i = 0; i <= steps; i++) {
            int x = corner.getX() + (land.getX() - corner.getX()) * i / steps, z = corner.getZ() + (land.getZ() - corner.getZ()) * i / steps;
            for (BlockPos p : BlockPos.betweenClosed(x - 1, corner.getY(), z - 1, x + 1, corner.getY(), z + 1)) if (level.isEmptyBlock(p)) level.setBlock(p, cloud, PLACE_FLAGS);
        }
        return corner;
    }

    private static BlockPos onSurface(ServerLevel level, BlockPos around) {
        level.getChunk(around);
        return around.atY(Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, around.getX(), around.getZ()) - 1, level.getSeaLevel()));
    }

    /** The nearest ground with room above it. The top of the world is the cap of a giant mushroom here. */
    private static BlockPos forestFloor(ServerLevel level, BlockPos around) {
        for (int ring = 0; ring <= 32; ring += 2) for (int x = -ring; x <= ring; x += 2) for (int z = -ring; z <= ring; z += 2) {
            if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
            BlockPos column = around.offset(x, 0, z);
            level.getChunk(column);
            for (int y = 130; y >= level.getSeaLevel(); y--) {
                BlockPos p = column.atY(y);
                if (level.getBlockState(p).is(GiantMushroomFeature.GROUND) && isOpenGround(level, p)) return p;
            }
        }
        return onSurface(level, around);
    }

    /** The nearest open ground. Stays within reach of {@link #findPortal}, or every trip would build another portal. */
    private static BlockPos belowRoof(ServerLevel level, BlockPos around) {
        for (int ring = 0; ring <= 32; ring += 4) for (int x = -ring; x <= ring; x += 4) for (int z = -ring; z <= ring; z += 4) {
            if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
            BlockPos column = around.offset(x, 0, z);
            level.getChunk(column);
            for (int y = level.getMinBuildHeight() + level.getLogicalHeight() / 2; y >= level.getSeaLevel() - 1; y--) {
                if (isOpenGround(level, column.atY(y))) return column.atY(y);
            }
        }
        return around.atY(level.getSeaLevel() + 16); // solid rock everywhere: buildPortal digs a small room
    }

    private static boolean isOpenGround(ServerLevel level, BlockPos corner) {
        for (BlockPos p : BlockPos.betweenClosed(corner.offset(-1, 0, -1), corner.offset(2, 0, 2))) if (!isEdge(level, p)) return false;
        for (BlockPos p : BlockPos.betweenClosed(corner.offset(-1, 1, -1), corner.offset(2, 8, 2))) if (level.getBlockState(p).blocksMotion() || !level.getFluidState(p).isEmpty()) return false;
        return true;
    }

    // ---------------------------------------------------------------- looks
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            level.addParticle(ModParticles.HOLY.get(), pos.getX() + random.nextDouble(), pos.getY() + 0.9, pos.getZ() + random.nextDouble(), 0, 0.03, 0);
        }
    }
}