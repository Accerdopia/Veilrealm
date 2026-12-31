package com.veilrealms.world;

import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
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
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * One room of the crypt, built block by block. Coordinates are local to {@link #origin}:
 * y 0 is the floor block and y {@link #HEIGHT} the ceiling. A piece is placed once per chunk it
 * touches, so block variation must come from the position and never from the shared random.
 */
public class CryptPiece extends StructurePiece {
    static final int SIZE = 15, HEIGHT = 8, ARENA_SIZE = 61, ARENA_HEIGHT = 27;
    private static final int PIT_DEPTH = 5, TOWER_HEIGHT = 11, MID = SIZE / 2, LAST = SIZE - 1;

    public enum Kind { START, GATE, SIGIL, SPAWNER, TREASURE, LIBRARY, PIT, HALL, SHRINE, ARENA }

    private static final ResourceKey<LootTable> LOOT_COMMON = loot("crypt_common");
    private static final ResourceKey<LootTable> LOOT_TREASURE = loot("crypt_treasure");
    private static final ResourceKey<LootTable> LOOT_LIBRARY = loot("crypt_library");
    private static final ResourceKey<LootTable> LOOT_SIGIL = loot("crypt_sigil");

    private final Kind kind;
    private final BlockPos origin;
    private final int doors;
    /** START only: blocks between the crypt floor and the surface block. */
    private final int depth;

    // valid only while postProcess runs
    private WorldGenLevel level;
    private BoundingBox clip;

    public CryptPiece(Kind kind, BlockPos origin, int doors, int depth) {
        super(ModWorldgen.CRYPT_PIECE.get(), 0, bounds(kind, origin, depth));
        this.kind = kind;
        this.origin = origin;
        this.doors = doors;
        this.depth = depth;
    }

    public CryptPiece(CompoundTag tag) {
        super(ModWorldgen.CRYPT_PIECE.get(), tag);
        this.kind = Kind.valueOf(tag.getString("Kind"));
        this.origin = new BlockPos(tag.getInt("OX"), tag.getInt("OY"), tag.getInt("OZ"));
        this.doors = tag.getInt("Doors");
        this.depth = tag.getInt("Depth");
    }

    private static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, Veilrealms.id("chests/" + name));
    }

    private static BoundingBox bounds(Kind kind, BlockPos o, int depth) {
        int size = kind == Kind.ARENA ? ARENA_SIZE : SIZE;
        int bottom = kind == Kind.PIT ? -PIT_DEPTH : 0;
        int top = kind == Kind.ARENA ? ARENA_HEIGHT : kind == Kind.START ? depth + TOWER_HEIGHT : HEIGHT;
        return new BoundingBox(o.getX(), o.getY() + bottom, o.getZ(), o.getX() + size - 1, o.getY() + top, o.getZ() + size - 1);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Kind", kind.name());
        tag.putInt("OX", origin.getX());
        tag.putInt("OY", origin.getY());
        tag.putInt("OZ", origin.getZ());
        tag.putInt("Doors", doors);
        tag.putInt("Depth", depth);
    }

    // ---------------------------------------------------------------- helpers
    private void set(int x, int y, int z, BlockState state) {
        BlockPos p = origin.offset(x, y, z);
        if (clip.isInside(p)) level.setBlock(p, state, 2);
    }

    private void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, block);
    }

    /** Stable pseudo-random value in 0..99 for a local position. */
    private int roll(int x, int y, int z) {
        BlockPos p = origin.offset(x, y, z);
        return Math.floorMod(Mth.getSeed(p.getX(), p.getY(), p.getZ()) >> 20, 100);
    }

    /** Never plain moonstone: ore veins from a neighbouring chunk would grow into the walls. */
    private Block masonry(int x, int y, int z) {
        int r = roll(x, y, z);
        return r < 18 ? ModBlocks.CRACKED_MOONSTONE_BRICKS.get() : r < 24 ? Blocks.POLISHED_DEEPSLATE : ModBlocks.MOONSTONE_BRICKS.get();
    }

    private void masonry(int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, masonry(x, y, z));
    }

    private void chest(RandomSource random, int x, int y, int z, ResourceKey<LootTable> table) {
        createChest(level, clip, random, origin.offset(x, y, z), table, null);
    }

    private void guard(EntityType<? extends Mob> type, int x, int y, int z) {
        BlockPos p = origin.offset(x, y, z);
        if (!clip.isInside(p)) return;
        Mob mob = type.create(level.getLevel());
        if (mob == null) return;
        mob.setPersistenceRequired();
        mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
        level.addFreshEntityWithPassengers(mob);
    }

    private void spawner(EntityType<?> type, int x, int y, int z) {
        BlockPos p = origin.offset(x, y, z);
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

    // ---------------------------------------------------------------- building
    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        this.level = level;
        this.clip = box;
        try {
            if (kind == Kind.ARENA) {
                arena();
                return;
            }
            shell();
            switch (kind) {
                case START -> stairs();
                case GATE -> gate(random);
                case SIGIL -> sigil(random);
                case SPAWNER -> {
                    fill(6, 1, 6, 8, 1, 8, ModBlocks.MOONSTONE_BRICK_SLAB.get());
                    set(MID, 1, MID, ModBlocks.CHISELED_MOONSTONE.get());
                    spawner(roll(0, 0, 0) < 70 ? ModEntities.SHADE.get() : EntityType.SKELETON, MID, 2, MID);
                    chest(random, 2, 1, 2, LOOT_COMMON);
                    if (roll(1, 0, 1) < 50) chest(random, 12, 1, 12, LOOT_COMMON);
                }
                case TREASURE -> {
                    fill(5, 1, 5, 9, 1, 9, ModBlocks.MOONSTONE_BRICK_SLAB.get());
                    set(MID, 1, MID, ModBlocks.CHISELED_MOONSTONE.get());
                    chest(random, MID, 2, MID, LOOT_TREASURE);
                    guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 4, 1, 10);
                    guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 10, 1, 4);
                }
                case LIBRARY -> library(random);
                case PIT -> pit();
                case HALL -> {
                    for (int x : new int[] {4, 10}) for (int z : new int[] {4, 10}) pillar(x, z, HEIGHT - 1);
                    if (roll(0, 1, 0) < 60) chest(random, 1, 1, 13, LOOT_COMMON);
                    guard(ModEntities.SHADE.get(), 7, 1, 3);
                    guard(ModEntities.SHADE.get(), 7, 1, 11);
                }
                case SHRINE -> {
                    fill(5, 1, 5, 9, 1, 9, ModBlocks.MOONSTONE_BRICKS.get());
                    fill(6, 1, 6, 8, 1, 8, Blocks.WATER);
                    set(MID, 1, MID, ModBlocks.MOON_LAMP.get());
                    set(MID, 2, MID, Blocks.AMETHYST_CLUSTER);
                    for (int x : new int[] {3, 11}) for (int z : new int[] {3, 11}) {
                        set(x, 0, z, ModBlocks.LUNAR_GRASS.get());
                        set(x, 1, z, ModBlocks.NIGHTBLOOM.get());
                    }
                }
                default -> { }
            }
        } finally {
            this.level = null;
        }
    }

    private void shell() {
        masonry(0, 0, 0, LAST, HEIGHT, LAST);
        fill(1, 1, 1, LAST - 1, HEIGHT - 1, LAST - 1, Blocks.AIR);
        for (int x : new int[] {3, 11}) for (int z : new int[] {3, 11}) set(x, HEIGHT, z, ModBlocks.MOON_LAMP.get());
        for (int x : new int[] {1, 13}) for (int z : new int[] {1, 13}) {
            for (int y = 1; y < HEIGHT; y++) set(x, y, z, y == 4 ? ModBlocks.CHISELED_MOONSTONE.get() : ModBlocks.MOONSTONE_BRICKS.get());
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if ((doors & 1 << d.get2DDataValue()) != 0) doorway(d, Blocks.AIR);
        }
    }

    private void doorway(Direction d, Block fillWith) {
        switch (d) {
            case NORTH -> fill(MID - 1, 1, 0, MID + 1, 4, 0, fillWith);
            case SOUTH -> fill(MID - 1, 1, LAST, MID + 1, 4, LAST, fillWith);
            case WEST -> fill(0, 1, MID - 1, 0, 4, MID + 1, fillWith);
            default -> fill(LAST, 1, MID - 1, LAST, 4, MID + 1, fillWith);
        }
    }

    private void pillar(int x, int z, int top) {
        for (int y = 1; y <= top; y++) set(x, y, z, y == 1 || y == top ? ModBlocks.CHISELED_MOONSTONE.get() : ModBlocks.MOONSTONE_BRICK_WALL.get());
    }

    private void gate(RandomSource random) {
        doorway(Direction.EAST, ModBlocks.MOON_SEAL.get());
        for (int z : new int[] {5, 9}) {
            pillar(12, z, HEIGHT - 1);
            set(11, 1, z, ModBlocks.MOON_LAMP.get());
        }
        chest(random, 13, 1, 2, LOOT_COMMON);
    }

    private void sigil(RandomSource random) {
        masonry(5, 1, 5, 9, 1, 9);
        fill(6, 2, 6, 8, 2, 8, ModBlocks.MOONSTONE_BRICK_SLAB.get());
        set(MID, 2, MID, ModBlocks.CHISELED_MOONSTONE.get());
        for (int x : new int[] {5, 9}) for (int z : new int[] {5, 9}) set(x, 2, z, ModBlocks.MOON_LAMP.get());
        chest(random, MID, 3, MID, LOOT_SIGIL);
        guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 3, 1, 7);
        guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 11, 1, 7);
        guard(ModEntities.SHADE.get(), 7, 1, 3);
        guard(ModEntities.SHADE.get(), 7, 1, 11);
    }

    private void library(RandomSource random) {
        for (int k = 2; k <= 12; k++) {
            if (Math.abs(k - MID) <= 2) continue; // keep the doorways free
            for (int y = 1; y <= 4; y++) {
                for (int[] p : new int[][] {{k, 1}, {k, 13}, {1, k}, {13, k}}) {
                    set(p[0], y, p[1], roll(p[0], y, p[1]) < 12 ? Blocks.COBWEB : Blocks.BOOKSHELF);
                }
            }
        }
        set(MID, 1, MID, Blocks.LECTERN);
        set(MID, HEIGHT - 1, MID, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        chest(random, 4, 1, 4, LOOT_LIBRARY);
        guard(ModEntities.SHADE.get(), 9, 1, 9);
    }

    /** Stepping stones over dripstone. Ladders in two corners make sure nobody gets stuck. */
    private void pit() {
        masonry(0, -PIT_DEPTH, 0, LAST, 0, LAST);
        fill(1, 1 - PIT_DEPTH, 1, LAST - 1, 0, LAST - 1, Blocks.AIR);
        for (int x = 1; x < LAST; x++) for (int z = 1; z < LAST; z++) {
            boolean corner = (x <= 2 || x >= 12) && (z <= 2 || z >= 12);
            if (!corner && roll(x, -1, z) < 45) set(x, 1 - PIT_DEPTH, z, Blocks.POINTED_DRIPSTONE);
        }
        masonry(6, 1 - PIT_DEPTH, 6, 8, 0, 8);
        for (int k : new int[] {1, 3, 4, 10, 11, 13}) {
            masonry(k, 1 - PIT_DEPTH, MID, k, 0, MID);
            masonry(MID, 1 - PIT_DEPTH, k, MID, 0, k);
        }
        // corner columns carried down from the shell, with a ladder and a ledge that leads back up
        for (int x : new int[] {1, 13}) for (int z : new int[] {1, 13}) masonry(x, 1 - PIT_DEPTH, z, x, 0, z);
        for (int y = 1 - PIT_DEPTH; y <= 0; y++) {
            set(2, y, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            set(12, y, 13, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        }
        masonry(3, 0, 1, 6, 0, 1);
        masonry(8, 0, 13, 11, 0, 13);
    }

    /** Spiral stairs around a solid core, eight blocks per turn, ending in a ruined tower. */
    private void stairs() {
        int surface = depth;
        // shaft and tower walls, foundation included
        for (int x = 3; x <= 11; x++) for (int z = 3; z <= 11; z++) {
            boolean wall = x == 3 || x == 11 || z == 3 || z == 11;
            for (int y = HEIGHT; y <= surface + TOWER_HEIGHT; y++) {
                if (!wall) set(x, y, z, Blocks.AIR);
                else if (y <= surface + 2 + roll(x, 0, z) % 7) set(x, y, z, masonry(x, y, z));
                else if (y > surface) set(x, y, z, Blocks.AIR);
            }
        }
        masonry(6, 1, 6, 8, surface + 6, 8);
        for (int x : new int[] {6, 8}) for (int z : new int[] {6, 8}) set(x, surface + 7, z, ModBlocks.MOONSTONE_BRICK_WALL.get());
        set(MID, surface + 7, MID, ModBlocks.MOON_LAMP.get());
        set(MID, surface + 8, MID, ModBlocks.MOON_LAMP.get());

        for (int x = 4; x <= 10; x++) for (int z = 4; z <= 10; z++) {
            if (x >= 6 && x <= 8 && z >= 6 && z <= 8) continue;
            double angle = Math.atan2(z - MID, x - MID);
            if (angle < 0) angle += 2 * Math.PI;
            int half = (int) (angle / (2 * Math.PI) * 16); // half blocks climbed within this turn
            for (int turn = 0; ; turn++) {
                int climbed = half + 16 * turn;
                if (climbed > 2 * surface) break;
                if (climbed == 0) continue; // the crypt floor itself
                boolean bottom = climbed % 2 == 1;
                BlockState slab = ModBlocks.MOONSTONE_BRICK_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, bottom ? SlabType.BOTTOM : SlabType.TOP);
                set(x, bottom ? climbed / 2 + 1 : climbed / 2, z, slab);
            }
        }
        // light the shaft from inside the core
        for (int y = 5; y < surface; y += 5) {
            set(y % 2 == 0 ? 6 : 8, y, MID, ModBlocks.MOON_LAMP.get());
            set(MID, y + 2, y % 2 == 0 ? 8 : 6, ModBlocks.MOON_LAMP.get());
        }
        // tower door on the east side, level with the top step
        fill(11, surface + 1, 6, LAST, surface + 4, 8, Blocks.AIR);
        masonry(11, surface, 5, LAST, surface, 9);
        masonry(12, surface - 3, 5, LAST, surface - 1, 9);
    }

    /** The King's hall: round, below a dome, a hollow moon in the floor, two rings of columns and his empty seat at the far end. */
    private void arena() {
        int mid = ARENA_SIZE / 2, end = ARENA_SIZE - 1;
        BoundingBox part = clip.moved(-origin.getX(), -origin.getY(), -origin.getZ());
        for (int x = Math.max(0, part.minX()); x <= Math.min(end, part.maxX()); x++) for (int z = Math.max(0, part.minZ()); z <= Math.min(end, part.maxZ()); z++) {
            double dx = x - mid, dz = z - mid, r = Math.hypot(dx, dz);
            if (r > 30.5) continue;
            double turn = (Math.atan2(dz, dx) / (2 * Math.PI) + 1) * 12;
            boolean rib = Math.abs(turn - Math.rint(turn)) * r < 6;
            double roof = 16 + 10 * Math.sqrt(Math.max(0, 1 - r * r / (28.5 * 28.5))) - (rib && r > 5 ? 1 : 0);
            for (int y = 0; y <= ARENA_HEIGHT; y++) {
                if (y == 0 && r < 28.5) set(x, y, z, moonFloor(x, z, dx, dz, r));
                else if (y > 0 && r < 28.5 && y < roof) set(x, y, z, Blocks.AIR);
                else if (r < 4.5 && y > 0 && y < roof + 1) set(x, y, z, ModBlocks.MOON_LAMP.get()); // the moon in the dome
                else if (rib && r < 28.5 && y > 0 && y < roof + 1) set(x, y, z, ModBlocks.CHISELED_MOONSTONE.get());
                else set(x, y, z, masonry(x, y, z));
            }
        }
        // the way in from the gate
        for (int x = 0; x <= 3; x++) for (int z = mid - 2; z <= mid + 2; z++) {
            set(x, 0, z, ModBlocks.MOONSTONE_BRICKS.get());
            for (int y = 1; y <= 5; y++) set(x, y, z, x == 0 && (Math.abs(z - mid) == 2 || y == 5) ? ModBlocks.CHISELED_MOONSTONE.get() : Blocks.AIR);
        }
        for (int i = 0; i < 12; i++) {
            double a = (i + 0.5) * Math.PI / 6;
            column(mid + (int) Math.round(Math.cos(a) * 21), mid + (int) Math.round(Math.sin(a) * 21), roll(i, 5, i) < 22 ? 6 + roll(i, 6, i) % 6 : 22);
            // a lamp in a niche of the wall behind each of them
            int x = mid + (int) Math.round(Math.cos(a) * 28), z = mid + (int) Math.round(Math.sin(a) * 28);
            for (int y = 1; y <= 7; y++) set(x, y, z, y == 4 ? ModBlocks.MOON_LAMP.get() : ModBlocks.CHISELED_MOONSTONE.get());
        }
        emptySeat(mid);
        set(mid, 1, mid, ModBlocks.HOLLOW_THRONE.get());
    }

    /** A crescent of bright stone on the dark one, with the altar in the hollow of it. */
    private Block moonFloor(int x, int z, double dx, double dz, double r) {
        if (r < 1.5) return ModBlocks.CHISELED_MOONSTONE.get();
        if (r < 5.4) return Blocks.POLISHED_DEEPSLATE;
        if (Math.abs(r - 6) < 0.6) return Blocks.CRYING_OBSIDIAN;
        if (r > 24.4 && r < 25.6) return Math.floorMod(x * 3 + z * 5, 13) == 0 ? ModBlocks.MOON_LAMP.get() : ModBlocks.CHISELED_MOONSTONE.get();
        if (r < 17.5 && Math.hypot(dx + 5, dz) > 13.5) return ModBlocks.MOONSTONE_BRICKS.get();
        if (r < 17.5 && Math.hypot(dx + 5, dz) > 12.6) return Blocks.CRYING_OBSIDIAN;
        return roll(x, 0, z) < 22 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES;
    }

    /** Cut to the dome above it: the air of the hall is only ever replaced below the roof. */
    private void column(int cx, int cz, int height) {
        for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++) {
            double r = Math.hypot(x - cx, z - cz);
            for (int y = 1; y <= height; y++) {
                boolean wide = y <= 1 || y == 12 || y >= 20;
                if (r > (wide ? 2.4 : 1.5)) continue;
                set(x, y, z, !wide && r > 0.9 && r < 1.2 && (y == 4 || y == 10) ? ModBlocks.MOON_LAMP.get() : wide && r > 1.5 ? ModBlocks.CHISELED_MOONSTONE.get() : masonry(x, y, z));
            }
        }
    }

    /** Where he sat before he was cursed: seven steps wide, a back as high as a house with a crescent of light in it. */
    private void emptySeat(int mid) {
        int back = mid + 26;
        for (int step = 0; step < 3; step++) for (int x = back - 6 + step; x <= back; x++) for (int z = -6 + step; z <= 6 - step; z++) set(x, step + 1, mid + z, step == 2 ? Blocks.POLISHED_DEEPSLATE : masonry(x, step + 1, mid + z));
        for (int z = -3; z <= 3; z++) for (int y = 4; y <= 14 - Math.abs(z); y++) {
            boolean light = Math.hypot(z, y - 9) < 2.8 && Math.hypot(z - 1.3, y - 9.6) > 2.2;
            set(back, y, mid + z, light ? ModBlocks.MOON_LAMP.get() : Math.abs(z) == 3 ? ModBlocks.CHISELED_MOONSTONE.get() : Blocks.POLISHED_DEEPSLATE);
        }
        for (int z : new int[] {-2, 2}) for (int x = back - 2; x < back; x++) set(x, 4, mid + z, ModBlocks.CHISELED_MOONSTONE.get());
        for (int z = -1; z <= 1; z++) for (int x = back - 2; x < back; x++) set(x, 4, mid + z, ModBlocks.MOONSTONE_BRICK_SLAB.get());
    }
}