package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A round arena of black stone that floats between the islands below a hole in the sky, a long bridge, and the temple
 * on the shore that was built to guard it. The origin is the middle of the arena's floor; the bridge leads towards +x.
 */
public class RiftTemplePiece extends BuiltPiece {
    static final int HALL = 24, RAMP = 11;
    private static final int REACH = 80, DEEP = 36, SKY = 62, HOLE = 40, COLUMN = 9;
    static final double ARENA = 66;
    /** Hills are cut down to the floor up to here. */
    static final int CLEAR = HOLE - 12;

    /** Local x where the temple begins, and how much higher the land behind it is. */
    private final int road, gate;

    public RiftTemplePiece(BlockPos origin, int turn, int road, int gate) {
        super(ModWorldgen.RIFT_TEMPLE_PIECE.get(), origin, turn, new BoundingBox(-REACH, -DEEP, -REACH, road + HALL + RAMP, SKY, REACH));
        this.road = road;
        this.gate = gate;
    }

    public RiftTemplePiece(CompoundTag tag) {
        super(ModWorldgen.RIFT_TEMPLE_PIECE.get(), tag);
        this.road = tag.getInt("Road");
        this.gate = tag.getInt("Gate");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putInt("Road", road);
        tag.putInt("Gate", gate);
    }

    /** Never plain galestone: ore veins and crystals would grow into the walls. */
    @Override
    protected Block masonry(int x, int y, int z) {
        return roll(x, y, z) < 22 ? ModBlocks.CRACKED_GALESTONE_BRICKS.get() : ModBlocks.GALESTONE_BRICKS.get();
    }

    private Block dark(int x, int y, int z) {
        return roll(x, y, z) < 20 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS;
    }

    /** x, height of the floor and z of the three wards, then x and z of their keepers. */
    private static final int[][] WARDS = {{-10, 0, 56, -4, 56}, {-56, 0, 0, -51, 0}, {-10, 0, -56, -4, -56}};

    @Override
    public java.util.List<net.minecraft.core.BlockPos> wards() {
        return java.util.Arrays.stream(WARDS).map(w -> at(w[0], w[1] + 3, w[2])).toList();
    }

    @Override
    public EntityType<? extends net.minecraft.world.entity.Mob> keeperType() {
        return ModEntities.TEMPLE_SENTINEL.get();
    }

    @Override
    protected void build(RandomSource random) {
        debris();
        arena();
        hole();
        bridge();
        hall(random);
        ramp();
        set(0, 1, 0, ModBlocks.RIFT_ALTAR.get());
        for (int[] w : WARDS) {
            wardStand(w[0], w[1], w[2], w[3], w[4], Blocks.AMETHYST_BLOCK, ModBlocks.STORMGLASS.get());
            for (int s : new int[] {-5, 5}) soldier(ModEntities.GRAVEBOUND_KNIGHT.get(), (int) (w[0] * 0.8) + s, 1, (int) (w[2] * 0.8));
        }
        for (int i = 0; i < 12; i++) {
            double a = (i + 0.25) * Math.PI / 6;
            int x = (int) Math.round(Math.cos(a) * 36), z = (int) Math.round(Math.sin(a) * 36);
            if (i % 3 == 0) soldier(ModEntities.TEMPLE_SENTINEL.get(), x, 1, z);
            else soldier(i % 3 == 1 ? ModEntities.ZEPHYR.get() : ModEntities.GRAVEBOUND_KNIGHT.get(), x, i % 3 == 1 ? 4 : 1, z);
        }
        for (int x = (int) ARENA + 8; x < road - 4; x += 14) soldier(ModEntities.TEMPLE_SENTINEL.get(), x, 1, 0); // on the bridge
    }

    // ---------------------------------------------------------------- the arena
    private void arena() {
        round(0, 0, -DEEP, 0, ARENA, (x, y, z) -> {
            double r = Math.hypot(x, z);
            if (y == 0) return tile(x, z, r);
            if (-y > (DEEP - 3) * Math.pow(1 - r / ARENA, 0.7) + roll(x, 0, z) * 0.04 + 0.6) return null;
            int q = roll(x, y, z);
            return y > -3 ? dark(x, y, z) : q < 10 ? Blocks.CRYING_OBSIDIAN : q < 45 ? Blocks.OBSIDIAN : Blocks.BLACKSTONE;
        });
        round(0, 0, 1, CLEAR, ARENA + 1, (x, y, z) -> Blocks.AIR); // no clouds and no hills in the way
        // a broken parapet
        round(0, 0, 1, 2, ARENA - 0.6, (x, y, z) -> {
            if (Math.hypot(x, z) <= ARENA - 1.7 || !guarded(x, z)) return null;
            return y == 1 ? Blocks.POLISHED_BLACKSTONE_BRICKS : roll(x, 2, z) < 70 ? Blocks.POLISHED_BLACKSTONE_BRICK_WALL : null;
        });
        // eight pillars around the middle, where he plays with the stars, and sixteen higher ones further out, some of them joined
        for (int i = 0; i < 8; i++) pillar((i + 0.5) * Math.PI / 4, 29, 9 + i * 7 % 13, 1.8);
        for (int i = 0; i < 16; i++) pillar((i + 0.5) * Math.PI / 8, 50, tall(i), 2.4);
        for (int i = 0; i < 16; i += 2) if (tall(i) > 20 && tall(i + 1) > 20) lintel(i);
        for (int i = 0; i < 4; i++) shard((i + 0.5) * Math.PI / 2);
    }

    private static int tall(int i) {
        return i % 4 == 3 ? 11 + i : 22;
    }

    private void pillar(double a, double far, int height, double thick) {
        round((int) Math.round(Math.cos(a) * far), (int) Math.round(Math.sin(a) * far), 1, height, thick, (x, y, z) -> y > height - 3 && height != 22 && roll(x, y, z) < 45 ? null
                : y % 6 == 4 ? ModBlocks.STORMGLASS.get() : y == 1 || y % 6 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : dark(x, y, z));
    }

    /** A curved beam from one of the high pillars to the next. */
    private void lintel(int i) {
        double from = (i + 0.5) * Math.PI / 8, to = from + Math.PI / 8;
        round(0, 0, 22, 24, 53, (x, y, z) -> {
            double r = Math.hypot(x, z), a = Math.atan2(z, x);
            if (a < 0) a += 2 * Math.PI;
            if (r < 47.6 || r > 52.4 || a < from - 0.05 || a > to + 0.05) return null;
            return y == 23 ? r > 49 && r < 51 ? ModBlocks.STORMGLASS.get() : Blocks.CHISELED_POLISHED_BLACKSTONE : dark(x, y, z);
        });
    }

    /** Four splinters of the hole, stuck in the floor at a slant. */
    private void shard(double a) {
        double ux = Math.cos(a), uz = Math.sin(a);
        int cx = (int) Math.round(ux * 40), cz = (int) Math.round(uz * 40);
        paint(cx - 9, 1, cz - 9, cx + 9, 17, cz + 9, (x, y, z) -> {
            double d = Math.hypot(x - cx + ux * y * 0.35, z - cz + uz * y * 0.35), size = 3.2 - y * 0.18;
            return d > size ? null : d > size - 1 ? Blocks.AMETHYST_BLOCK : roll(x, y, z) < 40 ? Blocks.CRYING_OBSIDIAN : ModBlocks.STORMGLASS.get();
        });
    }

    private static boolean guarded(int x, int z) {
        return !(x > 0 && Math.abs(z) < 4) && Mth.floor((Math.atan2(z, x) + Math.PI) * 18 / Math.PI) % 3 != 0;
    }

    /** Five arms wind out from the middle, like water around a drain. */
    private Block tile(int x, int z, double r) {
        if (r > ARENA - 3 && !guarded(x, z) && !(x > 0 && Math.abs(z) < 4) && roll(x, 0, z) < (r - ARENA + 4) * 22) return null;
        if (r < 3.2) return Blocks.OBSIDIAN;
        if (Math.abs(r - 9) < 0.6 || Math.abs(r - 25) < 0.6 || Math.abs(r - 44) < 0.6 || Math.abs(r - 62) < 0.6) return Blocks.AMETHYST_BLOCK;
        double arm = Mth.frac(Math.atan2(z, x) / (2 * Math.PI) * 5 + Math.sqrt(r) * 0.55);
        if (r < 61 && arm < 0.1) return arm > 0.04 && arm < 0.06 && r > 25 && roll(x, 7, z) < 60 ? ModBlocks.STORMGLASS.get() : Blocks.CRYING_OBSIDIAN;
        if (r > 25.6 && r < 43.4 && arm > 0.5 && arm < 0.62) return Blocks.OBSIDIAN;
        return dark(x, 0, z);
    }

    /** What Void came through. Nothing of it reaches down to where people fight. */
    private void hole() {
        paint(-20, HOLE - 11, -20, 20, HOLE + 11, 20, (x, y, z) -> {
            double h = y - HOLE, r = Math.hypot(x, z);
            if (r * r + h * h < 8.4 * 8.4) return Blocks.BLACK_CONCRETE;
            if (r < 10 || r > 19.4 || Math.abs(h - x * 0.4) > 0.8) return null;
            return r < 12.5 ? ModBlocks.STORMGLASS.get() : r < 15.5 ? Blocks.AMETHYST_BLOCK : roll(x, y, z) < (r - 14.5) * 18 ? null : Blocks.PURPLE_STAINED_GLASS;
        });
    }

    private void debris() {
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12 + 0.2, size = 1.8 + i % 4 * 0.8;
            int far = 70 + i * 5 % 6, cx = (int) Math.round(Math.cos(a) * far), cz = (int) Math.round(Math.sin(a) * far), cy = i * 11 % 33 - 14;
            if (cx > 0 && Math.abs(cz) < 10) continue;
            paint(cx - 5, cy - 5, cz - 5, cx + 5, cy + 5, cz + 5, (x, y, z) -> {
                double d = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) * 1.8 + (z - cz) * (z - cz));
                return d > size + roll(x, y, z) * 0.006 ? null : roll(x, y, z) < 15 ? Blocks.CRYING_OBSIDIAN : roll(x, y, z) < 50 ? Blocks.OBSIDIAN : Blocks.BLACKSTONE;
            });
        }
    }
    // ---------------------------------------------------------------- the bridge
    private void bridge() {
        int from = (int) ARENA - 2, length = road - from, arches = Math.max(2, Math.round(length / 22F));
        fill(from + 2, 1, -3, road, 6, 3, Blocks.AIR); // through whatever hill stands in the way
        paint(from, -8, -2, road, 2, 2, (x, y, z) -> {
            boolean edge = Math.abs(z) == 2, broken = edge && x > from + 3 && x < road - 3 && roll(x, 0, z) < 16;
            boolean light = roll(x, y, z) < 100 * (x - from) / length;
            Block stone = light ? masonry(x, y, z) : dark(x, y, z);
            if (y == 0) return broken ? null : stone;
            if (y < 0) {
                double arch = 1 + 7 * Math.pow(Math.abs(Math.cos(Math.PI * arches * (x - from) / length)), 4);
                return edge || -y > arch ? null : stone;
            }
            if (!edge || x < from + 2 || broken) return null;
            if ((x - from) % 12 == 6) return y == 1 ? (light ? ModBlocks.CHISELED_GALESTONE.get() : Blocks.CHISELED_POLISHED_BLACKSTONE) : light ? ModBlocks.GALE_LAMP.get() : ModBlocks.STORMGLASS.get();
            return y == 1 && roll(x, 9, z) < 72 ? light ? ModBlocks.GALESTONE_BRICK_WALL.get() : Blocks.POLISHED_BLACKSTONE_BRICK_WALL : null;
        });
    }

    // ---------------------------------------------------------------- the temple on the shore
    private void hall(RandomSource random) {
        int x0 = road, x1 = road + HALL, top = COLUMN + 1;
        fill(x0, 1, -11, x1, top + 9, 11, Blocks.AIR);
        paint(x0, 0, -11, x1, 0, 11, (x, y, z) -> Math.abs(z) == 2 ? ModBlocks.CHISELED_GALESTONE.get() : masonry(x, y, z));
        for (int x = x0; x <= x1; x++) for (int z = -11; z <= 11; z++) foundation(x, -1, z, 12, ModBlocks.GALESTONE_BRICKS.get());
        for (int side : new int[] {-1, 1}) for (int row : new int[] {4, 10}) for (int x = x0 + 2; x <= x1 - 2; x += 5) {
            boolean fallen = row == 10 && x == x0 + 12 && side == 1;
            int height = fallen ? 3 : COLUMN;
            round(x, side * row, 1, height, 1.2, (a, y, c) -> y == 1 || y == COLUMN ? ModBlocks.CHISELED_GALESTONE.get() : masonry(a, y, c));
        }
        // a stepped roof, broken open where the column fell
        for (int k = 0; k <= 5; k++) {
            int level = k, half = 11 - 2 * k;
            paint(x0, top + k, -half, x1, top + k, half, (x, y, z) -> {
                if (Math.hypot(x - x0 - 12, z - 8) < 5.5 + roll(x, 0, z) * 0.02) return null;
                boolean gable = x == x0 || x == x1;
                return Math.abs(z) > half - 3 || gable || level == 0 && Math.abs(z) > 3 && x % 5 == (x0 + 2) % 5 ? masonry(x, y, z) : null;
            });
        }
        // two chambers between the rows of columns
        for (int side : new int[] {-1, 1}) {
            int a0 = x1 - 7, a1 = x1 - 1;
            paint(a0, 1, side < 0 ? -10 : 5, a1, 5, side < 0 ? -5 : 10, (x, y, z) -> {
                int depth = Math.abs(z);
                boolean wall = x == a0 || x == a1 || depth == 5 || depth == 10 || y == 5;
                boolean door = depth == 5 && y <= 3 && (x == a0 + 2 || x == a0 + 3);
                return !wall || door ? Blocks.AIR : masonry(x, y, z);
            });
            fill(a0 + 2, 1, side < 0 ? -4 : 3, a0 + 3, 3, side < 0 ? -3 : 4, Blocks.AIR);
            set(a1 - 1, 3, side * 6, ModBlocks.GALE_LAMP.get());
            chest(random, a1 - 1, 1, side * 8, side < 0 ? LOOT_SKY_HOARD : LOOT_SKY);
        }
        chest(random, x0 + 5, 1, -8, LOOT_SKY);
        spawner(ModEntities.ZEPHYR.get(), x1 - 5, 1, 8);
        for (int z : new int[] {-6, 6}) set(x0 + 4, 1, z, ModBlocks.GALE_LAMP.get());
        guard(ModEntities.TEMPLE_SENTINEL.get(), x0 + 5, 1, 1);
        guard(ModEntities.TEMPLE_SENTINEL.get(), x0 + 14, 1, -1);
        guard(ModEntities.STORMHAWK.get(), x0 - 10, 9, 0);
    }

    /** From the temple's floor to the land behind it, never more than one block at a time. */
    private void ramp() {
        for (int i = 1; i <= RAMP; i++) {
            int x = road + HALL + i, y = Math.round(gate * i / (float) RAMP);
            fill(x, y + 1, -3, x, y + 7, 3, Blocks.AIR);
            masonry(x, y, -3, x, y, 3);
            for (int z = -3; z <= 3; z++) foundation(x, y - 1, z, 12, ModBlocks.GALESTONE_BRICKS.get());
        }
    }
}
