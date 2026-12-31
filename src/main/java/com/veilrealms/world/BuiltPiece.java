package com.veilrealms.world;

import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A piece that is built block by block in local coordinates around {@link #origin}, turned by quarter turns.
 * It is placed once per chunk it touches, so block variation must come from the position ({@link #roll})
 * and never from the shared random.
 */
abstract class BuiltPiece extends StructurePiece {
    protected static final ResourceKey<LootTable> LOOT_COMMON = loot("crypt_common"), LOOT_TREASURE = loot("crypt_treasure"), LOOT_LIBRARY = loot("crypt_library"),
            LOOT_SIGIL = loot("crypt_sigil"), LOOT_HOARD = loot("lair_hoard"), LOOT_FROZEN = loot("frozen_common"), LOOT_FROZEN_HOARD = loot("frozen_hoard"), LOOT_EXILE = loot("exile"),
            LOOT_SKY = loot("sky_common"), LOOT_SKY_HOARD = loot("sky_hoard"), LOOT_FUNGAL = loot("fungal_common"), LOOT_FUNGAL_HOARD = loot("fungal_hoard");

    protected final BlockPos origin;
    /** Quarter turns: 0 = local x is east, 1 = south, 2 = west, 3 = north. */
    protected final int turn;

    // valid only while postProcess runs
    protected WorldGenLevel level;
    /** The part of the world being built now, in world and in local coordinates. */
    private BoundingBox clip;
    protected BoundingBox part;

    /** @param local everything this piece may touch, in local coordinates */
    protected BuiltPiece(StructurePieceType type, BlockPos origin, int turn, BoundingBox local) {
        super(type, 0, toWorld(origin, turn, local));
        this.origin = origin;
        this.turn = turn;
    }

    protected BuiltPiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
        this.origin = new BlockPos(tag.getInt("OX"), tag.getInt("OY"), tag.getInt("OZ"));
        this.turn = tag.getInt("Turn");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("OX", origin.getX());
        tag.putInt("OY", origin.getY());
        tag.putInt("OZ", origin.getZ());
        tag.putInt("Turn", turn);
    }

    protected abstract void build(RandomSource random);

    @Override
    public final void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        this.level = level;
        this.clip = box;
        BlockPos a = local(new BlockPos(box.minX(), box.minY(), box.minZ())), b = local(new BlockPos(box.maxX(), box.maxY(), box.maxZ()));
        this.part = BoundingBox.fromCorners(a, b);
        try {
            build(random);
        } finally {
            this.level = null;
        }
    }

    // ---------------------------------------------------------------- coordinates
    static BlockPos toWorld(BlockPos origin, int turn, int x, int y, int z) {
        return switch (turn) {
            case 1 -> origin.offset(-z, y, x);
            case 2 -> origin.offset(-x, y, -z);
            case 3 -> origin.offset(z, y, -x);
            default -> origin.offset(x, y, z);
        };
    }

    private static BoundingBox toWorld(BlockPos origin, int turn, BoundingBox local) {
        return BoundingBox.fromCorners(toWorld(origin, turn, local.minX(), local.minY(), local.minZ()), toWorld(origin, turn, local.maxX(), local.maxY(), local.maxZ()));
    }

    protected final BlockPos at(int x, int y, int z) {
        return toWorld(origin, turn, x, y, z);
    }

    private BlockPos local(BlockPos world) {
        BlockPos d = world.subtract(origin);
        return switch (turn) {
            case 1 -> new BlockPos(d.getZ(), d.getY(), -d.getX());
            case 2 -> new BlockPos(-d.getX(), d.getY(), -d.getZ());
            case 3 -> new BlockPos(-d.getZ(), d.getY(), d.getX());
            default -> d;
        };
    }

    // ---------------------------------------------------------------- blocks
    /** Null while the position belongs to another chunk. */
    protected final BlockState get(int x, int y, int z) {
        return part.isInside(x, y, z) ? level.getBlockState(at(x, y, z)) : null;
    }

    protected final void set(int x, int y, int z, BlockState state) {
        if (!part.isInside(x, y, z)) return;
        BlockPos p = at(x, y, z);
        level.setBlock(p, state.rotate(Rotation.values()[turn]), 2);
        if (state.getBlock() instanceof WallBlock || state.getBlock() instanceof net.minecraft.world.level.block.CrossCollisionBlock) level.getChunk(p).markPosForPostprocessing(p); // joins up with its neighbours once they exist
    }

    protected final void set(int x, int y, int z, Block block) {
        set(x, y, z, block instanceof net.minecraft.world.level.block.LeavesBlock ? block.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true) : block.defaultBlockState());
    }

    protected interface Paint {
        Block at(int x, int y, int z);
    }

    /** Paints a box, skipping everything outside of the current chunk. A null block leaves the world as it is. */
    protected final void paint(int x0, int y0, int z0, int x1, int y1, int z1, Paint paint) {
        for (int x = Math.max(x0, part.minX()); x <= Math.min(x1, part.maxX()); x++)
            for (int z = Math.max(z0, part.minZ()); z <= Math.min(z1, part.maxZ()); z++)
                for (int y = Math.max(y0, part.minY()); y <= Math.min(y1, part.maxY()); y++) {
                    Block block = paint.at(x, y, z);
                    if (block != null) set(x, y, z, block);
                }
    }

    protected final void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        paint(x0, y0, z0, x1, y1, z1, (x, y, z) -> block);
    }

    /** Paints everything closer than the radius to the axis at cx, cz. */
    protected final void round(int cx, int cz, int y0, int y1, double radius, Paint paint) {
        int r = (int) Math.ceil(radius);
        paint(cx - r, y0, cz - r, cx + r, y1, cz + r, (x, y, z) -> Math.hypot(x - cx, z - cz) < radius ? paint.at(x, y, z) : null);
    }
    /** Fills downwards from y until it meets solid ground. */
    protected final void foundation(int x, int y, int z, int depth, Block block) {
        for (int i = 0; i < depth; i++) {
            BlockState state = get(x, y - i, z);
            if (state == null || state.isSolidRender(level, at(x, y - i, z))) return;
            set(x, y - i, z, block);
        }
    }

    /** Stable pseudo-random value in 0..99 for a local position. */
    protected final int roll(int x, int y, int z) {
        BlockPos p = at(x, y, z);
        return Math.floorMod(Mth.getSeed(p.getX(), p.getY(), p.getZ()) >> 20, 100);
    }

    /** Never plain moonstone: ore veins from a neighbouring chunk would grow into the walls. */
    protected Block masonry(int x, int y, int z) {
        int r = roll(x, y, z);
        return r < 18 ? ModBlocks.CRACKED_MOONSTONE_BRICKS.get() : r < 24 ? Blocks.POLISHED_DEEPSLATE : ModBlocks.MOONSTONE_BRICKS.get();
    }

    protected final void masonry(int x0, int y0, int z0, int x1, int y1, int z1) {
        paint(x0, y0, z0, x1, y1, z1, this::masonry);
    }

    // ---------------------------------------------------------------- stairs along the walls of a square shaft
    private static final Direction[] CLIMB = {Direction.SOUTH, Direction.EAST, Direction.NORTH, Direction.WEST};

    /**
     * A square stairwell: flights climb along the west, south, east and north wall in turn, with a landing in every corner.
     * @param x,z   north-west corner of the free space
     * @param size  width of the free space
     * @param width width of the stairs
     */
    protected record Stairwell(int x, int z, int size, int width) {
        /** Height of one flight. */
        int rise() {
            return size - 2 * width;
        }

        /** Local x and z of the given step of a flight. Steps from rise() on are the landing, then the wall, then outside. */
        int[] at(int flight, int step, int fromWall) {
            int s = width + step, last = size - 1;
            return switch (flight % 4) {
                case 0 -> new int[] {x + fromWall, z + s};
                case 1 -> new int[] {x + s, z + last - fromWall};
                case 2 -> new int[] {x + last - fromWall, z + last - s};
                default -> new int[] {x + last - s, z + fromWall};
            };
        }
    }

    /** Builds the stairs from floor block height 0 upwards. The rail may be null. */
    protected final void stairs(Stairwell well, int flights, Block stair, Block rail) {
        for (int f = 0; f < flights; f++) for (int w = 0; w < well.width; w++) {
            for (int s = 0; s < well.rise(); s++) {
                int[] p = well.at(f, s, w);
                int y = f * well.rise() + s + 1;
                set(p[0], y, p[1], stair.defaultBlockState().setValue(StairBlock.FACING, CLIMB[f % 4]));
                if (y > 1) masonry(p[0], y - 1, p[1], p[0], y - 1, p[1]);
                if (rail != null && w == well.width - 1) set(p[0], y + 1, p[1], rail);
            }
            for (int s = well.rise(); s < well.rise() + well.width; s++) {
                int[] p = well.at(f, s, w);
                int y = (f + 1) * well.rise();
                masonry(p[0], y - 1, p[1], p[0], y, p[1]);
                if (rail != null && w == well.width - 1 && s == well.rise()) set(p[0], y + 1, p[1], rail);
            }
        }
    }

    // ---------------------------------------------------------------- contents
    private static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, Veilrealms.id("chests/" + name));
    }

    protected final void chest(RandomSource random, int x, int y, int z, ResourceKey<LootTable> table) {
        createChest(level, clip, random, at(x, y, z), table, null);
    }

    protected final void guard(EntityType<? extends Mob> type, int x, int y, int z) {
        BlockPos p = at(x, y, z);
        if (!clip.isInside(p)) return;
        Mob mob = type.create(level.getLevel());
        if (mob == null) return;
        mob.setPersistenceRequired();
        mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
        level.addFreshEntityWithPassengers(mob);
    }

    /** A guard of a fortress. The dead ones among them wear helmets, or the sun would burn them. */
    protected final void soldier(EntityType<? extends Mob> type, int x, int y, int z) {
        BlockPos p = at(x, y, z);
        if (!clip.isInside(p)) return;
        Mob mob = type.create(level.getLevel());
        if (mob == null) return;
        mob.setPersistenceRequired();
        mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, roll(x, y, z) * 3.6F, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
        if (mob instanceof net.minecraft.world.entity.monster.AbstractSkeleton) {
            var helmet = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET);
            helmet.set(net.minecraft.core.component.DataComponents.UNBREAKABLE, new net.minecraft.world.item.component.Unbreakable(true));
            mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, helmet);
            mob.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0);
        }
        level.addFreshEntityWithPassengers(mob);
    }

    /** Where the wards of this place are. The altar sleeps while one of them still stands. */
    public java.util.List<BlockPos> wards() {
        return java.util.List.of();
    }

    /** Who guards the wards of this place. */
    @javax.annotation.Nullable
    public EntityType<? extends Mob> keeperType() {
        return null;
    }

    /** A ward on a low step, and its keeper on the same floor. */
    protected final void wardStand(int x, int floor, int z, int kx, int kz, Block trim, Block light) {
        round(x, z, floor + 1, floor + 1, 2.3, (a, y, c) -> trim);
        set(x, floor + 2, z, light);
        ward(x, floor + 3, z, kx, floor + 1, kz);
    }

    /** A ward, and its keeper at the second position. */
    protected final void ward(int x, int y, int z, int kx, int ky, int kz) {
        set(x, y, z, com.veilrealms.registry.ModBlocks.WARD_STONE.get());
        BlockPos p = at(kx, ky, kz);
        if (clip.isInside(p)) com.veilrealms.block.WardStoneBlock.callKeeper(level, level.getLevel(), keeperType(), p, at(x, y, z));
    }

    protected final void spawner(EntityType<?> type, int x, int y, int z) {
        BlockPos p = at(x, y, z);
        if (!clip.isInside(p)) return;
        level.setBlock(p, Blocks.SPAWNER.defaultBlockState(), 2);
        if (!(level.getBlockEntity(p) instanceof SpawnerBlockEntity spawner)) return;
        // ignore light, otherwise the room's own lamps would switch the spawner off
        CompoundTag any = new CompoundTag();
        any.putInt("min_inclusive", 0);
        any.putInt("max_inclusive", 15);
        CompoundTag rules = new CompoundTag();
        rules.put("block_light_limit", any);
        rules.put("sky_light_limit", any.copy());
        CompoundTag entity = new CompoundTag();
        entity.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        CompoundTag data = new CompoundTag();
        data.put("entity", entity);
        data.put("custom_spawn_rules", rules);
        CompoundTag tag = new CompoundTag();
        tag.put("SpawnData", data);
        tag.putShort("Delay", (short) 40);
        tag.putShort("MinSpawnDelay", (short) 200);
        tag.putShort("MaxSpawnDelay", (short) 600);
        tag.putShort("SpawnCount", (short) 2);
        tag.putShort("MaxNearbyEntities", (short) 5);
        tag.putShort("RequiredPlayerRange", (short) 12);
        tag.putShort("SpawnRange", (short) 4);
        spawner.loadWithComponents(tag, level.registryAccess());
    }
}
