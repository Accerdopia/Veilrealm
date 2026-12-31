package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A boss cave: a great hall with the altar in its middle, three side caves, and a winding tunnel up to a mouth
 * on the surface. The origin is the middle of the hall floor; the mouth lies towards local +x.
 */
public class CavernPiece extends BuiltPiece {
    /** Distance from the altar to the mouth, and the reach of the cave in the other directions. */
    static final int MOUTH = 70, REACH = 46;
    static final int HALL = 24, HALL_HEIGHT = 16, ROOF = 23;
    private static final int SIDE_CAVE = 34;
    /** The tunnel climbs from here on: past the hall's wall, or its floor would end in a ledge. The climb is long enough for one block per step. */
    private static final int TUNNEL_START = HALL + 2;
    /** Last block of the open way in front of the mouth. */
    static final int END = MOUTH + 10;

    public enum Theme implements StringRepresentable {
        DEN("den"), SILK("silk");

        public static final Codec<Theme> CODEC = StringRepresentable.fromEnum(Theme::values);
        private final String name;

        Theme(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private final Theme theme;
    /** Blocks between the hall floor and the ground at the mouth. */
    private final int depth;
    /** How much higher the ground is at the end of the way out. */
    private final int lead;

    public CavernPiece(Theme theme, BlockPos origin, int turn, int depth, int lead) {
        super(ModWorldgen.CAVERN_PIECE.get(), origin, turn, new BoundingBox(-REACH, -4, -REACH, END, top(depth), REACH));
        this.theme = theme;
        this.depth = depth;
        this.lead = lead;
    }

    private static int top(int depth) {
        return Math.max(ROOF, depth + 18);
    }

    public CavernPiece(CompoundTag tag) {
        super(ModWorldgen.CAVERN_PIECE.get(), tag);
        this.theme = Theme.valueOf(tag.getString("Theme"));
        this.depth = tag.getInt("Depth");
        this.lead = tag.getInt("Lead");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Theme", theme.name());
        tag.putInt("Depth", depth);
        tag.putInt("Lead", lead);
    }

    // ---------------------------------------------------------------- shape
    private double corner(int x, int y, int z, int salt) {
        BlockPos p = at(x * 6 + salt, y * 6, z * 6);
        return Math.floorMod(Mth.getSeed(p.getX(), p.getY(), p.getZ()) >> 18, 1000) / 500.0 - 1;
    }

    /** Smooth bumps, -1..1, about six blocks across. */
    private double bumps(double x, double y, double z, int salt) {
        int ix = Mth.floor(x / 6), iy = Mth.floor(y / 6), iz = Mth.floor(z / 6);
        double tx = Mth.smoothstep(x / 6 - ix), ty = Mth.smoothstep(y / 6 - iy), tz = Mth.smoothstep(z / 6 - iz);
        return Mth.lerp3(tx, ty, tz, corner(ix, iy, iz, salt), corner(ix + 1, iy, iz, salt), corner(ix, iy + 1, iz, salt), corner(ix + 1, iy + 1, iz, salt),
                corner(ix, iy, iz + 1, salt), corner(ix + 1, iy, iz + 1, salt), corner(ix, iy + 1, iz + 1, salt), corner(ix + 1, iy + 1, iz + 1, salt));
    }

    /** Height of the tunnel floor. */
    private int path(int x) {
        if (x > MOUTH) return depth + Math.round(lead * (x - MOUTH) / (float) (END - MOUTH));
        return (int) Math.round(depth * Mth.clamp((x - TUNNEL_START) / (double) (MOUTH - 2 - TUNNEL_START), 0, 1));
    }

    /** The tunnel winds, but starts and ends in the middle. */
    private static double bend(int x) {
        double t = Mth.clamp((x - TUNNEL_START) / (double) (MOUTH - TUNNEL_START), 0, 1);
        return Math.sin(t * Math.PI * 3) * 5 * Math.sin(t * Math.PI);
    }

    private static double blob(double x, double y, double z, double radius, double height) {
        return Math.sqrt((x * x + z * z) / (radius * radius) + y * y / (height * height));
    }

    /** Whether the open space, grown by the margin on all sides, contains this block. */
    private boolean inside(int x, int y, int z, double margin) {
        double bump = bumps(x, y, z, 0);
        if (y > -margin && blob(x, y - 1, z, HALL - 1 + margin + bump * 2, HALL_HEIGHT + margin + bump * 2) < 1) return true;
        for (int i = 0; i < 3; i++) {
            // side caves at the back, left and right, with a short passage each
            double along = i == 0 ? -x : i == 1 ? z : -z, across = i == 0 ? z : x;
            if (y > -margin && blob(along - SIDE_CAVE, y - 1, across, 8 + margin + bump, 7 + margin + bump) < 1) return true;
            if (y > -margin && along > 14 && along < SIDE_CAVE && Math.hypot(across, (y - 1) * 0.8) < 2.7 + margin + bump * 0.5) return true;
        }
        if (x < TUNNEL_START - 8 || x > END) return false;
        int floor = path(x);
        if (x >= MOUTH) return margin == 0 && y > floor && y < floor + 9 && Math.abs(z) < 4.5 + (x - MOUTH) * 0.5; // open ground in front of the mouth
        return y > floor - margin && blob(0, y - floor - 1, z - bend(x), 4.6 + margin + bump * 0.6, 6.6 + margin + bump * 0.6) < 1;
    }

    // ---------------------------------------------------------------- building
    private Block wall(int x, int y, int z) {
        int r = roll(x, y, z);
        if (theme == Theme.SILK) return r < 12 ? Blocks.CALCITE : r < 30 ? Blocks.TUFF : ModBlocks.MOONSTONE.get();
        return r < 10 ? Blocks.COBBLED_DEEPSLATE : r < 22 ? Blocks.TUFF : ModBlocks.MOONSTONE.get();
    }

    /** No soil anywhere: trees generate later and would grow in the mouth. */
    private Block floor(int x, int z) {
        double r = Math.hypot(x, z), patch = bumps(x, 0, z, 97);
        int n = roll(x, 0, z);
        if (r < 3.5) return n < 30 ? ModBlocks.CRACKED_MOONSTONE_BRICKS.get() : ModBlocks.MOONSTONE_BRICKS.get();
        if (theme == Theme.SILK) return patch > 0.25 ? n < 70 ? Blocks.WHITE_WOOL : Blocks.CALCITE : n < 15 ? Blocks.GRAVEL : Blocks.SOUL_SOIL;
        return patch > 0.2 ? Blocks.WARPED_WART_BLOCK : n < 25 ? Blocks.GRAVEL : n < 28 ? Blocks.BONE_BLOCK : ModBlocks.MOONSTONE.get();
    }

    @Override
    protected void build(RandomSource random) {
        int top = top(depth);
        for (int x = Math.max(-REACH, part.minX()); x <= Math.min(END, part.maxX()); x++) for (int z = Math.max(-REACH, part.minZ()); z <= Math.min(REACH, part.maxZ()); z++) {
            boolean below = false;
            for (int y = -4; y <= top; y++) {
                boolean open = inside(x, y, z, 0);
                if (open) {
                    set(x, y, z, Blocks.AIR);
                    if (!below) {
                        set(x, y - 1, z, floor(x, z));
                        if (x >= MOUTH) foundation(x, y - 2, z, 8, ModBlocks.MOONSTONE.get());
                    }
                } else if (inside(x, y, z, 2)) {
                    set(x, y, z, wall(x, y, z)); // also keeps water and other caves out
                }
                below = open;
            }
            stones(x, z);
        }
        if (theme == Theme.DEN) den(random);
        else silk(random);
        set(0, 1, 0, theme == Theme.DEN ? ModBlocks.HOWLING_STONE.get() : ModBlocks.SILKEN_ALTAR.get());
    }

    /** Dripping stones: one spot in every 7x7 cell, growing from the ceiling and, near the walls, from the floor. */
    private void stones(int x, int z) {
        double r = Math.hypot(x, z);
        if (r > HALL + 1) return;
        int ceiling = ceiling(x, z);
        if (ceiling < 4) return;
        for (int cx = Math.floorDiv(x, 7) - 1; cx <= Math.floorDiv(x, 7) + 1; cx++) for (int cz = Math.floorDiv(z, 7) - 1; cz <= Math.floorDiv(z, 7) + 1; cz++) {
            int n = roll(cx * 7, 50, cz * 7), px = cx * 7 + n % 7, pz = cz * 7 + n / 7 % 7;
            double off = Math.hypot(x - px, z - pz), size = 3 + n % 4;
            int hang = (int) (size - off * 2.4);
            for (int i = 0; i < hang && ceiling - i > 8; i++) set(x, ceiling - i, z, off == 0 && i == hang - 1 && n % 2 == 0 ? ModBlocks.MOON_LAMP.get() : wall(x, ceiling - i, z));
            boolean clear = Math.hypot(px, pz) > 16 && Math.abs(px) > 4 && Math.abs(pz) > 4; // keep the arena and the ways out free
            if (clear) for (int i = 1; i <= hang; i++) set(x, i, z, off == 0 && i == hang && n % 3 != 0 ? ModBlocks.MOON_LAMP.get() : wall(x, i, z));
        }
    }

    /** Highest free block above the hall floor, 0 if there is none. */
    private int ceiling(int x, int z) {
        int y = 1;
        if (!inside(x, y, z, 0)) return 0;
        while (inside(x, y + 1, z, 0)) y++;
        return y;
    }

    private void den(RandomSource random) {
        // the skeleton of something even bigger, behind the altar
        for (int i = 0; i < 5; i++) for (int a = 0; a <= 24; a++) {
            double angle = a * Math.PI / 24, size = 5.5 - Math.abs(i - 2) * 0.6;
            if (angle > 1.2 && angle < 1.45 && i == 3) continue; // a broken rib
            set(-12 - i * 2, 1 + (int) Math.round(Math.sin(angle) * size), (int) Math.round(Math.cos(angle) * size), Blocks.BONE_BLOCK);
        }
        for (int x = -21; x <= -11; x++) set(x, 7 - (x < -19 || x > -13 ? 1 : 0), 0, Blocks.BONE_BLOCK);
        // fangs in the mouth
        for (int z = -4; z <= 4; z += 2) {
            int floor = path(MOUTH - 2), y = floor + 1;
            while (y < floor + 10 && inside(MOUTH - 2, y + 1, z, 0)) y++;
            for (int i = 0; i < 2 + Math.abs(z) / 2; i++) if (y - i > floor + 4 || Math.abs(z) == 4) set(MOUTH - 2, y - i, z, i == 0 ? Blocks.BONE_BLOCK : Blocks.CALCITE);
        }
        lights();
        for (int i = 0; i < 3; i++) {
            int x = i == 0 ? -SIDE_CAVE : 0, z = i == 0 ? 0 : i == 1 ? SIDE_CAVE : -SIDE_CAVE;
            // a nest
            paint(x - 3, 1, z - 3, x + 3, 1, z + 3, (px, py, pz) -> {
                double r = Math.hypot(px - x, pz - z);
                return r > 2.4 && r < 3.5 && roll(px, py, pz) < 75 ? Blocks.BONE_BLOCK : null;
            });
            chest(random, x, 1, z, i == 0 ? LOOT_HOARD : LOOT_COMMON);
            set(x + 5, 1, z + 3, ModBlocks.MOON_LAMP.get());
            guard(ModEntities.SHADE.get(), x + 1, 1, z + 4);
            guard(ModEntities.SHADE.get(), x - 1, 1, z - 4);
        }
        for (int i = 0; i < 6; i++) guard(ModEntities.SHADE.get(), (int) (Math.cos(i * 1.05 + 0.5) * 13), 1, (int) (Math.sin(i * 1.05 + 0.5) * 13));
    }

    private void silk(RandomSource random) {
        // webs cling to the walls, never in the middle of a passage
        paint(-REACH, 1, -REACH, MOUTH - 1, top(depth), REACH, (x, y, z) -> roll(x, y, z) < 16 && inside(x, y, z, 0) && !inside(x, y, z, -1.3) && (Math.hypot(x, z) > 15 || y > 6) && bumps(x, y, z, 31) > -0.1 ? Blocks.COBWEB : null);
        for (int i = 0; i < 9; i++) {
            // threads from floor to ceiling
            double a = i * 2 * Math.PI / 9 + 0.35;
            int x = (int) Math.round(Math.cos(a) * 18), z = (int) Math.round(Math.sin(a) * 18);
            int top = ceiling(x, z);
            for (int y = 1; y <= top; y++) {
                set(x, y, z, Blocks.WHITE_WOOL);
                if (y < 3 || y > top - 3) for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (roll(x + d[0], y, z + d[1]) < 60) set(x + d[0], y, z + d[1], y < 2 || y > top - 2 ? Blocks.WHITE_WOOL : Blocks.COBWEB);
            }
            // wrapped prey, hanging between them
            int px = (int) Math.round(Math.cos(a + 0.35) * 12), pz = (int) Math.round(Math.sin(a + 0.35) * 12), high = ceiling(px, pz), low = 6 + roll(i, 3, 9) % 3;
            for (int y = low + 4; y <= high; y++) set(px, y, pz, Blocks.COBWEB);
            for (int y = low; y < low + 4; y++) for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) if (y > low && y < low + 3 || dx == dz) set(px + dx, y, pz + dz, Blocks.WHITE_WOOL);
            // glowing eggs
            int ex = (int) Math.round(Math.cos(a - 0.2) * 20), ez = (int) Math.round(Math.sin(a - 0.2) * 20);
            if (Math.abs(ex) > 4 && Math.abs(ez) > 4) for (int[] e : new int[][] {{0, 1, 0}, {1, 1, 0}, {0, 1, 1}, {0, 2, 0}}) if (inside(ex + e[0], e[1], ez + e[2], 0)) set(ex + e[0], e[1], ez + e[2], e[1] == 2 || e[0] == 1 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.WHITE_WOOL);
        }
        lights();
        for (int i = 0; i < 3; i++) {
            int x = i == 0 ? -SIDE_CAVE : 0, z = i == 0 ? 0 : i == 1 ? SIDE_CAVE : -SIDE_CAVE;
            set(x, 1, z, Blocks.WHITE_WOOL);
            if (i == 0) guard(EntityType.CAVE_SPIDER, x, 2, z);
            else spawner(EntityType.CAVE_SPIDER, x, 2, z);
            for (int[] e : new int[][] {{3, 3}, {-3, 4}, {4, -3}, {-4, -2}}) {
                set(x + e[0], 1, z + e[1], Blocks.PEARLESCENT_FROGLIGHT);
                set(x + e[0], 2, z + e[1], Blocks.COBWEB);
            }
            chest(random, x + (i == 0 ? -5 : 0), 1, z + (i == 0 ? 0 : i == 1 ? 5 : -5), i == 0 ? LOOT_HOARD : LOOT_COMMON);
        }
        for (int i = 0; i < 5; i++) guard(EntityType.SPIDER, (int) (Math.cos(i * 1.25 + 0.6) * 13), 1, (int) (Math.sin(i * 1.25 + 0.6) * 13));
    }

    /** Lamps in the tunnel wall, just above the floor. */
    private void lights() {
        for (int x = TUNNEL_START + 4; x < MOUTH; x += 7) {
            int side = x % 2 == 0 ? 1 : -1, z = (int) Math.round(bend(x)), y = path(x) + 2;
            while (inside(x, y, z, 0)) z += side;
            set(x, y, z, theme == Theme.DEN ? ModBlocks.MOON_LAMP.get() : Blocks.PEARLESCENT_FROGLIGHT);
        }
    }
}
