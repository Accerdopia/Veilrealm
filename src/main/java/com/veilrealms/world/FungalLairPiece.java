package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The homes of the lesser bosses of the Fungal Forest: a round place with the altar in the middle. The origin is the
 * middle of the floor; the way in lies towards local +x.
 */
public class FungalLairPiece extends BuiltPiece {
    public enum Kind implements StringRepresentable {
        /** The Magician's dark hall: a dome with a hat as big as a house on top. */
        THEATRE(50),
        /** A drowned hollow with the bones of something that was even larger than its new owner. */
        MIRE(50),
        /** The black citadel of the Forsaken Knight, sunk into the ground. */
        CITADEL(64, ForsakenCitadel.RIM, ForsakenCitadel.HIGH),
        /** The temple of the Hydra, with a stone one around it. */
        SANCTUM(58, SerpentSanctum.RIM, 62);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        final int radius;
        /** How far the floor in the middle lies below the land around it. */
        final int rim;
        final int high;

        Kind(int radius) {
            this(radius, 0, HIGH);
        }

        Kind(int radius, int rim, int high) {
            this.radius = radius;
            this.rim = rim;
            this.high = high;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    static final int SLOPE = 16, DEEP = 24, HIGH = 62;

    private final Kind kind;

    public FungalLairPiece(Kind kind, BlockPos origin, int turn) {
        super(ModWorldgen.FUNGAL_LAIR_PIECE.get(), origin, turn, new BoundingBox(-kind.radius - SLOPE, -DEEP, -kind.radius - SLOPE, kind.radius + SLOPE, kind.high, kind.radius + SLOPE));
        this.kind = kind;
    }

    public FungalLairPiece(CompoundTag tag) {
        super(ModWorldgen.FUNGAL_LAIR_PIECE.get(), tag);
        this.kind = Kind.valueOf(tag.getString("Kind"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Kind", kind.name());
    }

    @Override
    protected Block masonry(int x, int y, int z) {
        return roll(x, y, z) < 25 ? ModBlocks.CRACKED_SPORESTONE_BRICKS.get() : ModBlocks.SPORESTONE_BRICKS.get();
    }

    private static int[] ring(double degrees, double radius) {
        double a = Math.toRadians(degrees);
        return new int[] {(int) Math.round(Math.cos(a) * radius), (int) Math.round(Math.sin(a) * radius)};
    }

    private void lantern(int x, int y, int z, int chain, Block lantern) {
        fill(x, y + 1, z, x, y + chain, z, Blocks.CHAIN);
        set(x, y, z, lantern.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private void ball(int cx, int cy, int cz, double wide, double high, Paint paint) {
        int w = (int) Math.ceil(wide), h = (int) Math.ceil(high);
        paint(cx - w, cy - h, cz - w, cx + w, cy + h, cz + w, (x, y, z) -> {
            double dx = (x - cx) / wide, dy = (y - cy) / high, dz = (z - cz) / wide;
            return dx * dx + dy * dy + dz * dz < 1 ? paint.at(x, y, z) : null;
        });
    }

    @Override
    protected void build(RandomSource random) {
        ground();
        switch (kind) {
            case THEATRE -> theatre(random);
            case MIRE -> mire(random);
            case CITADEL -> new ForsakenCitadel(this).build(random);
            case SANCTUM -> new SerpentSanctum(this).build(random);
        }
    }

    // ---------------------------------------------------------------- the ground
    private void ground() {
        int out = kind.radius + SLOPE;
        ForsakenCitadel citadel = kind == Kind.CITADEL ? new ForsakenCitadel(this) : null;
        SerpentSanctum sanctum = kind == Kind.SANCTUM ? new SerpentSanctum(this) : null;
        for (int x = Math.max(-out, part.minX()); x <= Math.min(out, part.maxX()); x++) for (int z = Math.max(-out, part.minZ()); z <= Math.min(out, part.maxZ()); z++) {
            double r = Math.hypot(x, z);
            if (r > out) continue;
            int over = Math.max(0, (int) Math.ceil(r - kind.radius)), step = kind.rim + over;
            if (over == 0 && citadel != null) {
                citadel.column(x, z, r);
                continue;
            }
            if (over == 0 && sanctum != null) {
                sanctum.column(x, z, r);
                continue;
            }
            boolean buried = get(x, step + 1, z) != null && get(x, step + 1, z).isSolid();
            for (int y = step + 1; y <= HIGH; y++) if (!get(x, y, z).isAir()) set(x, y, z, Blocks.AIR);
            if (over > 0) { // the land around, cut down or raised to where one can walk up
                if (buried) set(x, step, z, ModBlocks.SPORE_GRASS.get());
                int top = step;
                while (top > -DEEP && !get(x, top, z).isSolid()) top--;
                for (int y = top + 1; y <= kind.rim - over; y++) set(x, y, z, y == kind.rim - over ? ModBlocks.SPORE_GRASS.get() : ModBlocks.FUNGAL_SOIL.get());
                continue;
            }
            set(x, 0, z, kind == Kind.THEATRE ? stage(x, z, r) : swamp(x, z, r));
            set(x, -1, z, kind == Kind.THEATRE ? masonry(x, -1, z) : Blocks.MUD);
            foundation(x, -2, z, DEEP - 2, ModBlocks.SPORESTONE_BRICKS.get());
        }
    }

    // ---------------------------------------------------------------- 1: the Magician
    /** The hall: a glowing floor, a dark wall with coloured windows, a second row of windows, a dome, and on top his hat, which is open below. */
    private static final double MOSAIC = 26, HALL = 40, OUTSIDE = 47, UPPER = 30, HOLE = 10.5, TUBE = 14.5;
    private static final int WALL_TOP = 21, UPPER_TOP = 36, DOME_TOP = 44, GATE = 3;
    private static final Block[] SUNSET = {Blocks.BLUE_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.MAGENTA_STAINED_GLASS, Blocks.PINK_STAINED_GLASS, Blocks.RED_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS, Blocks.LIME_STAINED_GLASS};

    /** Eight great petals with a rosette between any two of them. What is violet is glass with light below it. */
    private Block stage(int x, int z, double r) {
        if (r >= HALL) return masonry(x, 0, z);
        if (r >= MOSAIC + 1.5) return x > 0 && Math.abs(z) <= 1 ? Blocks.PURPLE_CONCRETE : r > HALL - 2 ? Blocks.POLISHED_BLACKSTONE_BRICKS : roll(x, 0, z) < 88 ? Blocks.SMOOTH_SANDSTONE : Blocks.CUT_SANDSTONE;
        if (r >= MOSAIC - 1) return Blocks.POLISHED_BLACKSTONE;
        if (r >= MOSAIC - 2) return Blocks.GOLD_BLOCK;
        if (r < 1.6) return Blocks.CHISELED_QUARTZ_BLOCK;
        double part = Mth.frac(Math.atan2(z, x) / (2 * Math.PI) * 8 + 0.5) - 0.5, across = Math.abs(part) * r * Math.PI / 4; // blocks beside the middle of the petal
        double f = (r - 1.5) / 19, petal = f < 1 ? 5.4 * Math.pow(Math.sin(Math.PI * Math.pow(f, 1.25)), 0.75) : -1;
        double a = (Math.floor(Math.atan2(z, x) / (2 * Math.PI) * 8 + 1) - 0.5) * Math.PI / 4, rose = Math.hypot(x - Math.cos(a) * 19, z - Math.sin(a) * 19);
        double in = petal - across;
        if (in > 0) {
            if (in < 1) return Blocks.BLACK_CONCRETE;
            if (in < 1.9) return Blocks.GOLD_BLOCK;
            if (in < 3.1) return Blocks.PURPLE_STAINED_GLASS;
            return ((int) r) % 5 < 2 ? Blocks.QUARTZ_BLOCK : Blocks.SMOOTH_SANDSTONE;
        }
        if (rose < 5) return rose < 1.2 ? Blocks.QUARTZ_BLOCK : rose < 2.3 ? Blocks.SMOOTH_SANDSTONE : rose < 3.2 ? Blocks.GOLD_BLOCK : rose < 4.2 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.BLACK_CONCRETE;
        return in > -1 ? Blocks.YELLOW_CONCRETE : (Math.floorDiv(x, 2) + Math.floorDiv(z, 2) & 3) == 0 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS;
    }

    private static boolean gate(int x, int z) {
        return x > 0 && Math.abs(z) <= GATE;
    }

    private Block dark(int x, int y, int z) {
        int n = roll(x, y, z);
        return n < 55 ? Blocks.BLACK_CONCRETE : n < 80 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES;
    }

    /** Cloth in deep folds, with a violet hem. */
    private static Block drape(double along, int up) {
        return up == 0 ? Blocks.YELLOW_WOOL : up == 1 ? Blocks.PURPLE_WOOL : Mth.frac(along / 3) < 0.34 ? Blocks.GRAY_WOOL : Blocks.BLACK_WOOL;
    }

    private static Block sunset(int x, int y, int z, int low, int high) {
        double at = (y - low) / (double) (high - low) * (SUNSET.length - 1) + ((x * 5 + y * 3 + z * 7 & 3) - 1.5) * 0.28;
        return SUNSET[Mth.clamp((int) Math.round(at), 0, SUNSET.length - 1)];
    }

    private static final Block[] BEHIND = {Blocks.BLUE_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.MAGENTA_CONCRETE, Blocks.PINK_CONCRETE, Blocks.RED_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.LIME_CONCRETE};

    /** Behind the coloured glass: the same colour, and light in every fourth place. */
    private static Block glow(int x, int y, int z, int low, int high) {
        if ((x + z + y * 2 & 3) == 0) return Blocks.PEARLESCENT_FROGLIGHT;
        Block glass = sunset(x, y, z, low, high);
        for (int i = 0; i < SUNSET.length; i++) if (SUNSET[i] == glass) return BEHIND[i];
        return Blocks.PEARLESCENT_FROGLIGHT;
    }

    private void theatre(RandomSource random) {
        for (int x = Math.max(-49, part.minX()); x <= Math.min(49, part.maxX()); x++) for (int z = Math.max(-49, part.minZ()); z <= Math.min(49, part.maxZ()); z++) {
            double r = Math.hypot(x, z), turn = Mth.positiveModulo(Math.atan2(z, x) / (2 * Math.PI) + 1, 1);
            if (r >= OUTSIDE + 1.5) continue;
            if (r < MOSAIC + 1.5) {
                set(x, -1, z, r < MOSAIC && stage(x, z, r) == Blocks.MAGENTA_STAINED_GLASS ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.PURPLE_CONCRETE); // glass is as deep as what lies below it
                if (r >= MOSAIC && !gate(x, z)) set(x, 1, z, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB); // the rim
            }
            // between the four curtains stand four windows each
            double quarter = Mth.frac(turn * 4) * 90, along = turn * 2 * Math.PI * r;
            boolean windows = quarter > 22.5 && quarter < 67.5;
            double bay = Mth.frac((quarter - 22.5) / 11.25);
            boolean pillar = windows ? bay < 0.24 || bay > 0.76 : quarter > 20 && quarter < 70;
            seats(x, z, r, quarter);
            wall(x, z, r, along, windows, pillar, bay);
            roof(x, z, r, turn, along);
        }
        columns();
        cards();
        gateway();
        for (int side : new int[] {-1, 1}) {
            for (int back : new int[] {-1, 1}) { // braziers between the windows and the floor
                int[] c = ring(back < 0 ? 180 - side * 45 : side * 45, 33);
                fill(c[0] - 1, 1, c[1] - 1, c[0] + 1, 1, c[1] + 1, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
                fill(c[0], 1, c[1], c[0], 2, c[1], Blocks.GOLD_BLOCK);
                set(c[0], 3, c[1], Blocks.SOUL_CAMPFIRE);
            }
            int[] c = ring(180 - side * 26, 36);
            chest(random, c[0], 1, c[1], LOOT_FUNGAL);
            c = ring(side * 64, 36);
            chest(random, c[0], 1, c[1], LOOT_FUNGAL);
            guard(ModEntities.MYCONID.get(), 4, 1, side * 31);
            guard(ModEntities.DUSK_BEETLE.get(), -20, 1, side * 24);
        }
        chest(random, -30, 1, 0, LOOT_FUNGAL_HOARD);
        round(0, 0, 1, 1, 3, (x, y, z) -> Blocks.AIR);
        set(0, 1, 0, ModBlocks.MAGIC_HAT.get());
    }

    /** Three rows for the audience, in front of the curtains at both sides and at the back. */
    private void seats(int x, int z, double r, double quarter) {
        if (r < 32 || r >= HALL - 1 || x > 0 && Math.abs(z) < Math.abs(x) || quarter > 17 && quarter < 73 || Math.min(Math.abs(x), Math.abs(z)) < 2) return;
        int row = (int) ((r - 32) / 2.35);
        for (int h = 1; h <= row; h++) set(x, h, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
        Direction back = Math.abs(x) > Math.abs(z) ? Direction.WEST : z > 0 ? Direction.SOUTH : Direction.NORTH;
        if ((r - 32) / 2.35 - row > 0.5) set(x, row + 1, z, Blocks.CRIMSON_STAIRS.defaultBlockState().setValue(StairBlock.FACING, back));
        else if (row > 0) set(x, row, z, Blocks.PURPLE_CONCRETE);
    }

    private void wall(int x, int z, double r, double along, boolean windows, boolean pillar, double bay) {
        if (r >= HALL - 2 && r < HALL && pillar) { // half round pillars, lit from below and from above
            for (int y = 1; y <= WALL_TOP; y++) {
                boolean thick = y < 3 || y > WALL_TOP - 3;
                if (r < HALL - 1 && !thick) continue;
                set(x, y, z, y == 3 || y == WALL_TOP - 3 ? Blocks.OCHRE_FROGLIGHT : y == 2 || y == WALL_TOP - 2 ? Blocks.GOLD_BLOCK : thick ? Blocks.CHISELED_QUARTZ_BLOCK : Blocks.QUARTZ_PILLAR);
            }
        }
        if (r >= HALL && r < OUTSIDE) for (int y = 1; y <= WALL_TOP + 1; y++) {
            Block block = masonry(x, y, z);
            if (r < HALL + 1) {
                if (windows && !pillar) block = y > 2 && y < WALL_TOP - 1 - Math.abs(bay - 0.5) * 6 ? sunset(x, y, z, 3, WALL_TOP - 2) : Blocks.GOLD_BLOCK;
                else if (!windows && !pillar) block = drape(along, y - 1);
            } else if (r < HALL + 2.5 && windows && !pillar && y > 2 && y < WALL_TOP - 1) block = glow(x, y, z, 3, WALL_TOP - 2);
            else if (r >= OUTSIDE - 1) block = y % 7 == 0 ? Blocks.GOLD_BLOCK : pillar ? Blocks.PURPUR_PILLAR : block;
            set(x, y, z, block);
        }
        if (r >= OUTSIDE && pillar) for (int y = 1; y <= 17; y++) set(x, y, z, y == 17 ? Blocks.GOLD_BLOCK : Blocks.POLISHED_BLACKSTONE_BRICKS); // buttresses
        // the upper wall, set back
        if (r >= UPPER && r < UPPER + 2.5) for (int y = WALL_TOP + 3; y <= UPPER_TOP + 1; y++) {
            boolean small = windows && Math.abs(bay - 0.5) < 0.2, frame = windows && Math.abs(bay - 0.5) < 0.36;
            Block block = masonry(x, y, z);
            if (r < UPPER + 1) block = small && y > WALL_TOP + 6 && y < UPPER_TOP - 2 ? sunset(x, y, z, WALL_TOP + 6, UPPER_TOP - 2) : frame ? y == WALL_TOP + 5 || y == UPPER_TOP - 1 ? Blocks.OCHRE_FROGLIGHT : Blocks.SMOOTH_SANDSTONE : drape(along, y - WALL_TOP - 3);
            else if (r < UPPER + 2 && small && y > WALL_TOP + 6 && y < UPPER_TOP - 2) block = glow(x, y, z, WALL_TOP + 6, UPPER_TOP - 2);
            set(x, y, z, block);
        }
    }

    /** From the outside inwards: the lower roof, the dome, and the tube of the hat with a flower under its lid. */
    private void roof(int x, int z, double r, double turn, double along) {
        boolean rib = Math.abs(Mth.frac(turn * 16) - 0.5) * r * Math.PI / 8 > r * Math.PI / 16 - 0.8;
        if (r >= UPPER && r < OUTSIDE) {
            int y = WALL_TOP + 1 + (int) Math.round((OUTSIDE - r) * 0.28);
            if (r < HALL) for (int h = WALL_TOP; h < y; h++) if (h >= WALL_TOP + (int) ((HALL - r) * 0.35)) set(x, h, z, dark(x, h, z)); // steps, seen from below
            set(x, y, z, rib ? Blocks.GOLD_BLOCK : Blocks.PURPLE_CONCRETE);
            set(x, y - 1, z, dark(x, y - 1, z));
        }
        if (r >= HOLE && r < UPPER + 2.5) {
            double t = (r - HOLE) / (UPPER + 2.5 - HOLE);
            int y = (int) Math.round(DOME_TOP - (DOME_TOP - UPPER_TOP) * t * t);
            set(x, y, z, r < HOLE + 1 ? Blocks.GOLD_BLOCK : rib ? Blocks.POLISHED_BLACKSTONE_BRICKS : dark(x, y, z));
            set(x, y + 1, z, dark(x, y + 1, z));
            set(x, y + 2, z, rib ? Blocks.GOLD_BLOCK : Blocks.PURPLE_CONCRETE);
        }
        int lid = HIGH - 2;
        if (r >= TUBE - 2 && r < TUBE + 1) for (int y = DOME_TOP + 1; y <= lid; y++) {
            boolean band = y > DOME_TOP + 4 && y < DOME_TOP + 9;
            set(x, y, z, r < TUBE - 1 ? y < DOME_TOP + 3 ? Blocks.OCHRE_FROGLIGHT : Mth.frac(along / 4) < 0.5 ? Blocks.QUARTZ_BRICKS : Blocks.AMETHYST_BLOCK : band ? y == DOME_TOP + 5 || y == DOME_TOP + 8 ? Blocks.GOLD_BLOCK : Blocks.PURPLE_WOOL : Blocks.BLACK_WOOL);
        }
        if (r >= TUBE && r < TUBE + 8) { // the brim, a little bent at the edge
            int y = DOME_TOP + 3 + (r > TUBE + 6 ? 1 : 0);
            set(x, y, z, Blocks.BLACK_WOOL);
            if (r >= TUBE + 7) set(x, y, z, Blocks.GOLD_BLOCK);
        }
        if (r < TUBE - 1) {
            int y = Math.min(lid, (int) Math.round(DOME_TOP + 8 + 7 * Math.sqrt(1 - r * r / ((TUBE - 1) * (TUBE - 1)))));
            double wave = r + 1.6 * Math.cos(turn * 2 * Math.PI * 8);
            Block face = r < 2 ? Blocks.PEARLESCENT_FROGLIGHT : Mth.positiveModulo(wave, 5) < 1.2 ? Blocks.GOLD_BLOCK : Mth.positiveModulo(wave, 5) < 2 ? Blocks.QUARTZ_BLOCK : Mth.positiveModulo(wave, 5) < 2.7 ? Blocks.PEARLESCENT_FROGLIGHT : Mth.positiveModulo(wave, 5) < 3.9 ? Blocks.PURPLE_CONCRETE : Blocks.MAGENTA_CONCRETE;
            for (int h = y; h <= lid; h++) set(x, h, z, h == y ? face : Blocks.BLACK_WOOL);
        }
    }

    /** Six bright columns around the hole in the dome, inside of the hat. */
    private void columns() {
        for (int i = 0; i < 6; i++) {
            int[] c = ring(30 + i * 60, 11.3);
            for (int y = DOME_TOP + 1; y <= DOME_TOP + 12; y++) {
                int h = y - DOME_TOP;
                double wide = h % 5 == 1 ? 2.2 : 1.5;
                round(c[0], c[1], y, y, wide, (x, yy, z) -> x == c[0] && z == c[1] ? Blocks.PEARLESCENT_FROGLIGHT : h % 5 == 1 ? Blocks.CHISELED_QUARTZ_BLOCK : (x + z & 1) == 0 ? Blocks.PURPLE_STAINED_GLASS : Blocks.SMOOTH_SANDSTONE);
            }
        }
    }

    private void gateway() {
        paint(37, 1, -GATE - 2, 49, 12, GATE + 2, (x, y, z) -> {
            int side = Math.abs(z);
            double arch = 9.5 - side * side * 0.3;
            if (side <= GATE && y < arch) return Blocks.AIR;
            if (x < 39 || x > 47) return x == 48 || x == 38 ? y < 12 ? Blocks.GOLD_BLOCK : Blocks.PURPLE_CONCRETE : null;
            return masonry(x, y, z);
        });
        fill(40, 0, -1, 50, 0, 1, Blocks.PURPLE_CONCRETE);
        for (int side : new int[] {-1, 1}) {
            for (int x = 41; x < 48; x += 3) lantern(x, 6, side * 2, 1, Blocks.LANTERN);
            fill(50, 0, side * 5, 50, 4, side * 5, Blocks.PURPUR_PILLAR);
            set(50, 5, side * 5, Blocks.OCHRE_FROGLIGHT);
        }
    }
    private static final String[][] SUITS = {
            {".#.#.", "#####", "#####", ".###.", "..#.."}, {"..#..", ".###.", "#####", ".###.", "..#.."},
            {"..#..", ".###.", "#####", "..#..", ".###."}, {".###.", ".###.", "#####", "#.#.#", "..#.."}};

    /** Four playing cards, each as tall as a house, on chains below the hat. */
    private void cards() {
        for (int i = 0; i < 4; i++) {
            int[] c = ring(45 + i * 90, 17);
            boolean wideX = i % 2 == 0;
            int y0 = 24 + i % 2 * 2;
            String[] suit = SUITS[i];
            Block ink = i < 2 ? Blocks.RED_CONCRETE : Blocks.BLACK_CONCRETE;
            for (int u = -4; u <= 4; u++) for (int v = 0; v < 13; v++) {
                boolean edge = Math.abs(u) == 4 || v == 0 || v == 12;
                if (Math.abs(u) == 4 && (v == 0 || v == 12)) continue;
                boolean sign = v >= 4 && v <= 8 && Math.abs(u) <= 2 && suit[8 - v].charAt(u + 2) == '#' || u == -3 && v == 11 || u == 3 && v == 1;
                set(c[0] + (wideX ? u : 0), y0 + v, c[1] + (wideX ? 0 : u), edge ? Blocks.GOLD_BLOCK : sign ? ink : Blocks.WHITE_CONCRETE);
            }
            for (int u : new int[] {-2, 2}) for (int y = y0 + 13; y < DOME_TOP && get(c[0] + (wideX ? u : 0), y, c[1] + (wideX ? 0 : u)) != null && get(c[0] + (wideX ? u : 0), y, c[1] + (wideX ? 0 : u)).isAir(); y++) set(c[0] + (wideX ? u : 0), y, c[1] + (wideX ? 0 : u), Blocks.CHAIN);
        }
    }
    // ---------------------------------------------------------------- 2: the Shadow Shark
    /** Shallow black water everywhere, with rings and islets of firm ground in it. Nowhere deeper than one block. */
    private Block swamp(int x, int z, double r) {
        int n = roll(x, 0, z);
        double a = Math.atan2(z, x), wave = Math.sin(a * 5) * 1.2 + Math.sin(a * 11 + 1) * 0.6;
        if (r < 8.4 + wave * 0.4) return n < 40 ? Blocks.PACKED_MUD : n < 75 ? Blocks.MUD_BRICKS : Blocks.MOSSY_COBBLESTONE;
        boolean causeway = Math.abs(r - 21 - wave) < 1.9 && Mth.frac(a / (2 * Math.PI) * 6 + 0.1) > 0.16;
        boolean path = r < 48 && r > 5 && (x > 0 && Math.abs(z + Math.sin(x * 0.18) * 3) < 2.6 || r < 20 && Math.abs(x + Math.sin(z * 0.2) * 2) < 1.7);
        boolean islet = false;
        for (int i = 0; i < 14 && !islet; i++) {
            int[] c = ring(i * 25.7 + 9, 12 + i * 11 % 29);
            islet = Math.hypot(x - c[0], z - c[1]) < 1.8 + i % 3 * 0.8;
        }
        if (causeway || path || islet) return n < 45 ? Blocks.PACKED_MUD : n < 60 ? Blocks.MUD_BRICKS : n < 80 ? Blocks.MOSS_BLOCK : Blocks.MOSSY_COBBLESTONE;
        if (r > 45) return n < 50 ? Blocks.MOSS_BLOCK : Blocks.PACKED_MUD;
        return Blocks.WATER;
    }

    private void mire(RandomSource random) {
        // black rocks around everything, open only towards the jaws
        round(0, 0, 1, 24, 50, (x, y, z) -> {
            double r = Math.hypot(x, z), a = Math.atan2(z, x);
            if (r < 44 + y * 0.12 || x > 0 && Math.abs(z) < 8) return null;
            double top = 10 + 4 * Math.sin(a * 4 + 1) + 3 * Math.sin(a * 9) - Math.max(0, r - 47) * 1.5;
            if (y > top) return null;
            int n = roll(x, y, z);
            return y > top - 1 ? Blocks.MOSS_BLOCK : n < 30 ? Blocks.MOSSY_COBBLESTONE : n < 40 ? Blocks.SCULK : n < 75 ? Blocks.MUD_BRICKS : Blocks.DEEPSLATE_TILES;
        });
        jaws();
        skeleton();
        for (int i = 0; i < 9; i++) { // giant mushrooms that glow over the water
            double angle = 42 + i * 34.5;
            int[] c = ring(angle, 36 + i * 3 % 5);
            if (Math.abs(c[1]) < 11) continue;
            int height = 13 + i * 7 % 10;
            double cap = 5 + i % 3;
            for (int y = 0; y <= height; y++) {
                double lean = Math.pow(y / (double) height, 2) * 3;
                int px = c[0] - (int) Math.round(Math.cos(Math.toRadians(angle)) * lean), pz = c[1] - (int) Math.round(Math.sin(Math.toRadians(angle)) * lean);
                round(px, pz, y, y, y < 3 ? 2.3 : 1.4, (x, yy, z) -> ModBlocks.FUNGAL_STEM.get());
                if (y < height) continue;
                ball(px, height, pz, cap, cap * 0.8, (x, yy, z) -> yy < height ? null : yy == height && Math.hypot(x - px, z - pz) < cap - 1.2 ? ModBlocks.CAP_GILLS.get() : ModBlocks.MIRECAP.get());
                for (int k = 0; k < 4; k++) {
                    int[] d = ring(k * 90 + i * 20, cap - 1.8);
                    lantern(px + d[0], height - 3 - k, pz + d[1], 2 + k, Blocks.SOUL_LANTERN);
                }
            }
        }
        for (int i = 0; i < 26; i++) { // reeds, lilies, roots
            int[] c = ring(i * 47 + 5, 9 + i * 13 % 33);
            BlockState floor = get(c[0], 0, c[1]);
            if (floor == null) continue;
            if (floor.is(Blocks.WATER)) set(c[0], 1, c[1], Blocks.LILY_PAD);
            else if (i % 3 == 0) fill(c[0], 1, c[1], c[0], 2 + i % 3, c[1], Blocks.MANGROVE_ROOTS);
        }
        for (int i = 0; i < 6; i++) { // lights at the causeway, so that one sees where the water moves
            int[] c = ring(30 + i * 60, 26);
            fill(c[0], 0, c[1], c[0], 3, c[1], Blocks.MUD_BRICK_WALL);
            set(c[0], 0, c[1], Blocks.MUD_BRICKS);
            set(c[0], 4, c[1], Blocks.SOUL_LANTERN);
        }
        chest(random, -40, 1, 0, LOOT_FUNGAL_HOARD);
        chest(random, -40, 1, 3, LOOT_FUNGAL);
        for (int side : new int[] {-1, 1}) {
            round(0, side * 40, 0, 0, 3.2, (x, y, z) -> Blocks.MUD_BRICKS);
            chest(random, 0, 1, side * 40, LOOT_FUNGAL);
            guard(ModEntities.SPORELING.get(), 4, 1, side * 20);
            guard(ModEntities.SPORELING.get(), 30, 1, side * 2);
        }
        round(0, 0, 0, 0, 4.4, (x, y, z) -> Math.hypot(x, z) < 1.6 ? ModBlocks.CHISELED_SPORESTONE.get() : masonry(x, y, z));
        round(0, 0, 1, 3, 4.4, (x, y, z) -> Blocks.AIR);
        set(0, 1, 0, ModBlocks.SUNKEN_IDOL.get());
    }

    private Block bone(int x, int y, int z) {
        int n = roll(x, y, z);
        return n < 70 ? Blocks.BONE_BLOCK : n < 88 ? Blocks.CALCITE : Blocks.SMOOTH_QUARTZ;
    }

    /** The way in goes through the open mouth of a shark that must have been a hundred blocks long. */
    private void jaws() {
        for (int k = 0; k <= 60; k++) { // two bows of bone, each with two rows of teeth
            double a = Math.PI * k / 60, c = Math.cos(a), s = Math.sin(a);
            int z = (int) Math.round(c * 11), y = (int) Math.round(s * 17), x = 46 - (int) Math.round(s * 4);
            paint(x - 1, y, z - 1, x + 1, y + 1, z + 1, (px, py, pz) -> py < 0 ? null : bone(px, py, pz));
            if (k % 5 == 0 && s > 0.25) for (int t = 1; t <= 4; t++) {
                int tz = (int) Math.round(c * (10.6 - t)), ty = (int) Math.round(s * (16.4 - t));
                set(x - 1, ty, tz, Blocks.SMOOTH_QUARTZ);
                if (t < 3) set(x + 1, ty, tz, Blocks.SMOOTH_QUARTZ);
            }
        }
        for (int side : new int[] {-1, 1}) {
            fill(41, 0, side * 5, 45, 0, side * 5, Blocks.BONE_BLOCK); // teeth of the lower jaw, beside the path
            for (int x = 41; x <= 45; x += 2) fill(x, 1, side * 5, x, 2 + x % 3, side * 5, Blocks.SMOOTH_QUARTZ);
            ball(45, 20, side * 8, 2.4, 2.4, (x, y, z) -> Math.hypot(x - 45, y - 20) < 1.5 && Math.abs(z) > 8 ? Blocks.SHROOMLIGHT : bone(x, y, z));
        }
    }

    /** Ribs over the back half of the water, and a spine that ends in a tail. */
    private void skeleton() {
        for (int k = 0; k <= 34; k++) {
            int x = -9 - k, y = 15 - (int) Math.round(k * k * 0.006);
            paint(x, y, -1, x, y + 1, 1, this::bone);
            if (k % 3 == 0) set(x, y + 2, 0, Blocks.BONE_BLOCK);
        }
        for (int i = 0; i < 7; i++) {
            int x = -11 - i * 4;
            double wide = 13 - Math.abs(i - 2) * 1.4;
            for (int k = 0; k <= 40; k++) for (int side : new int[] {-1, 1}) {
                double a = Math.PI / 2 * k / 40;
                int z = (int) Math.round(Math.sin(a * 1.25) * wide) * side, y = (int) Math.round(Math.cos(a) * 15);
                if (k > 34 && i % 3 == 1) continue; // some are broken
                set(x, y, z, bone(x, y, z));
                set(x + 1, y, z, bone(x + 1, y, z));
            }
        }
        for (int h = -7; h <= 9; h++) for (int d = 0; d < 3; d++) set(-43 - Math.abs(h) / 2 - d, 11 + h, 0, bone(-43, 11 + h, d));
    }
}
