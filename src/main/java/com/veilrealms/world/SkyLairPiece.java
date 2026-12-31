package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.veilrealms.entity.boss.Dragoon;
import com.veilrealms.entity.boss.SanctuaryTrial;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The homes of the four lesser bosses of the Sky Islands: a round, even place with the altar in the middle. Where the
 * island ends too early, the floor goes on over a floating cone of rock. The origin is the middle of the floor; the way
 * in lies towards local +x. Floors are never bare sky grass, soil or galestone, or trees and crystals would grow there.
 */
public class SkyLairPiece extends BuiltPiece {
    public enum Kind implements StringRepresentable {
        /** The witch's circle of stones. */
        COVEN(42),
        /** A burning hole that something fell into. */
        CRATER(47),
        /** The dragon's nest between eight pillars. */
        ROOST(54),
        /** A round arena in ruins, with three sanctuaries in it. */
        CATHEDRAL(62);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        final int radius;

        Kind(int radius) {
            this.radius = radius;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    static final int SLOPE = 16, DEEP = 36, HIGH = 58;

    private final Kind kind;

    public SkyLairPiece(Kind kind, BlockPos origin, int turn) {
        super(ModWorldgen.SKY_LAIR_PIECE.get(), origin, turn, new BoundingBox(-kind.radius - SLOPE, -DEEP, -kind.radius - SLOPE, kind.radius + SLOPE, HIGH, kind.radius + SLOPE));
        this.kind = kind;
    }

    public SkyLairPiece(CompoundTag tag) {
        super(ModWorldgen.SKY_LAIR_PIECE.get(), tag);
        this.kind = Kind.valueOf(tag.getString("Kind"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Kind", kind.name());
    }

    @Override
    protected Block masonry(int x, int y, int z) {
        return roll(x, y, z) < 25 ? ModBlocks.CRACKED_GALESTONE_BRICKS.get() : ModBlocks.GALESTONE_BRICKS.get();
    }

    private Block dark(int x, int y, int z) {
        return roll(x, y, z) < 20 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS;
    }

    private Block slate(int x, int y, int z) {
        return roll(x, y, z) < 25 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS;
    }

    private static int[] ring(double degrees, double radius) {
        double a = Math.toRadians(degrees);
        return new int[] {(int) Math.round(Math.cos(a) * radius), (int) Math.round(Math.sin(a) * radius)};
    }

    @Override
    protected void build(RandomSource random) {
        ground();
        switch (kind) {
            case COVEN -> coven(random);
            case CRATER -> crater(random);
            case ROOST -> roost(random);
            case CATHEDRAL -> cathedral(random);
        }
        round(0, 0, 0, 0, 3.6, (x, y, z) -> Math.hypot(x, z) < 1.5 ? ModBlocks.CHISELED_GALESTONE.get() : kind == Kind.COVEN || kind == Kind.ROOST ? masonry(x, y, z) : dark(x, y, z));
        round(0, 0, 1, 1, 3.6, (x, y, z) -> Blocks.AIR);
        set(0, 1, 0, switch (kind) {
            case COVEN -> ModBlocks.STORM_CAULDRON.get();
            case CRATER -> ModBlocks.INFERNAL_BRAZIER.get();
            case ROOST -> ModBlocks.DRAGON_BEACON.get();
            case CATHEDRAL -> ModBlocks.SERAPH_ALTAR.get();
        });
    }

    // ---------------------------------------------------------------- the ground
    private Block floor(int x, int z) {
        int n = roll(x, 0, z);
        double r = Math.hypot(x, z);
        return switch (kind) {
            case COVEN -> Math.abs(r - 22) < 0.7 || Math.abs(r - 32.5) < 0.7 ? ModBlocks.CHISELED_GALESTONE.get() : r < 22 && star(x, z, 11, 0.6) ? ModBlocks.STORMGLASS.get() : n < 45 ? Blocks.DIRT_PATH : n < 65 ? Blocks.GRAVEL : masonry(x, 0, z);
            case CRATER -> {
                double crack = Math.abs(Mth.frac(Math.atan2(z, x) / (2 * Math.PI) * 7 + Math.sin(r * 0.45) * 0.12) - 0.5);
                yield crack < 0.04 && r > 5 ? Blocks.MAGMA_BLOCK : n < 35 ? Blocks.BLACKSTONE : n < 60 ? Blocks.SMOOTH_BASALT : n < 80 ? Blocks.NETHERRACK : Blocks.POLISHED_BLACKSTONE_BRICKS;
            }
            case ROOST -> Math.abs(r - 19) < 0.7 || Math.abs(r - 41) < 0.7 || Math.abs(r - 52) < 0.7 ? ModBlocks.CHISELED_GALESTONE.get() : r < 19 && r > 6 && star(x, z, 9.5, 0.5) ? ModBlocks.STORMGLASS.get() : n < 50 ? Blocks.DEEPSLATE_TILES : n < 65 ? Blocks.CRACKED_DEEPSLATE_TILES : slate(x, 0, z);
            case CATHEDRAL -> sanctumFloor(x, z, r);
        };
    }

    /** Six lines that make a star with six points. */
    private static boolean star(int x, int z, double far, double half) {
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3 + Math.PI / 6;
            if (Math.abs(x * Math.cos(a) + z * Math.sin(a) - far) < half) return true;
        }
        return false;
    }

    private void ball(int cx, int cy, int cz, double wide, double high, Paint paint) {
        int w = (int) Math.ceil(wide), h = (int) Math.ceil(high);
        paint(cx - w, cy - h, cz - w, cx + w, cy + h, cz + w, (x, y, z) -> {
            double dx = (x - cx) / wide, dy = (y - cy) / high, dz = (z - cz) / wide;
            return dx * dx + dy * dy + dz * dz < 1 ? paint.at(x, y, z) : null;
        });
    }

    private void lantern(int x, int y, int z, int chain, Block lantern) {
        fill(x, y + 1, z, x, y + chain, z, Blocks.CHAIN);
        set(x, y, z, lantern.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** What holds the floor where there is no island below it. */
    private Block rock(int x, int y, int z) {
        int n = roll(x, y, z);
        return kind == Kind.CRATER ? n < 50 ? Blocks.BLACKSTONE : n < 80 ? Blocks.BASALT : Blocks.NETHERRACK : ModBlocks.GALESTONE.get();
    }

    private void ground() {
        int out = kind.radius + SLOPE;
        for (int x = Math.max(-out, part.minX()); x <= Math.min(out, part.maxX()); x++) for (int z = Math.max(-out, part.minZ()); z <= Math.min(out, part.maxZ()); z++) {
            double r = Math.hypot(x, z);
            if (r > out) continue;
            int step = Math.max(0, (int) Math.ceil(r - kind.radius));
            boolean buried = get(x, step + 1, z) != null && get(x, step + 1, z).isSolid();
            for (int y = step + 1; y <= HIGH; y++) if (!get(x, y, z).isAir()) set(x, y, z, Blocks.AIR);
            if (step > 0) {
                if (buried) set(x, step, z, ModBlocks.SKY_GRASS.get());
                int top = step; // the land around: raised to where one can walk up, but never made out of nothing
                while (top > -DEEP && !get(x, top, z).isSolid()) top--;
                if (top <= -DEEP) continue;
                for (int y = top + 1; y <= -step; y++) set(x, y, z, y == -step ? ModBlocks.SKY_GRASS.get() : ModBlocks.SKY_SOIL.get());
                continue;
            }
            set(x, 0, z, floor(x, z));
            int depth = 3 + (int) ((kind.radius - r) * 0.8) + roll(x, 3, z) % 3;
            for (int y = -1; y >= -Math.min(depth, DEEP); y--) {
                BlockState state = get(x, y, z);
                if (state.isSolidRender(level, at(x, y, z))) break;
                set(x, y, z, rock(x, y, z));
            }
        }
    }

    // ---------------------------------------------------------------- 1: the Tornado Witch
    private void coven(RandomSource random) {
        // sixteen standing stones in pairs with a lintel on top; one pair has fallen
        for (int i = 0; i < 16; i++) {
            int[] c = ring(11.25 + i * 22.5, 27);
            boolean fallen = i / 2 == 4;
            int height = fallen ? 3 + i % 2 * 3 : 13;
            paint(c[0] - 1, 1, c[1] - 1, c[0] + 1, height, c[1] + 1, (x, y, z) -> y == 5 || y == 10 ? ModBlocks.STORMGLASS.get() : y == 1 ? ModBlocks.CHISELED_GALESTONE.get() : masonry(x, y, z));
            if (fallen || i % 2 == 1) continue;
            int[] d = ring(33.75 + i * 22.5, 27);
            for (int k = 0; k <= 14; k++) {
                int x = Math.round(Mth.lerp(k / 14F, c[0], d[0])), z = Math.round(Mth.lerp(k / 14F, c[1], d[1]));
                masonry(x - 1, 14, z - 1, x + 1, 15, z + 1);
            }
            int mx = (c[0] + d[0]) / 2, mz = (c[1] + d[1]) / 2;
            ball(mx, 18, mz, 1.6, 2.6, (x, y, z) -> ModBlocks.STORMGLASS.get());
            lantern(mx, 10, mz, 3, Blocks.LANTERN);
        }
        // six crooked houses with roofs like witches' hats
        for (int i = 0; i < 6; i++) {
            int[] c = ring(30 + i * 60, 35.5);
            int x0 = c[0], z0 = c[1], bendX = i % 2 == 0 ? 1 : -1, bendZ = i % 3 == 0 ? 1 : -1;
            paint(x0 - 8, 0, z0 - 8, x0 + 8, 19, z0 + 8, (x, y, z) -> {
                if (y >= 6) { // the roof hangs over, and its point is bent
                    double lean = y < 12 ? 0 : (y - 11) * 0.45, wide = y == 6 ? 5.4 : y < 9 ? 4.6 - (y - 7) * 0.5 : 3.7 - (y - 9) * 0.36;
                    double edge = Math.max(Math.abs(x - x0 - bendX * lean), Math.abs(z - z0 - bendZ * lean));
                    return edge > wide ? null : y == 9 ? Blocks.GOLD_BLOCK : roll(x, y, z) < 12 ? Blocks.WARPED_WART_BLOCK : Blocks.WARPED_PLANKS;
                }
                int a = Math.abs(x - x0), b = Math.abs(z - z0), edge = Math.max(a, b);
                if (edge > 3) return y == 0 && edge == 4 ? Blocks.DARK_OAK_PLANKS : null;
                if (y == 0) return Blocks.DARK_OAK_PLANKS;
                if (a == 3 && b == 3) return Blocks.DARK_OAK_LOG;
                if (edge < 3) return Blocks.AIR;
                if ((a == 0 || b == 0) && y <= 3) return Blocks.AIR;
                return (y == 2 || y == 3) && Math.min(a, b) == 2 ? Blocks.CYAN_STAINED_GLASS : Blocks.DARK_OAK_PLANKS;
            });
            set(x0, 5, z0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            set(x0 - 2, 1, z0 + 2, i % 2 == 0 ? Blocks.CAULDRON : Blocks.BREWING_STAND);
            set(x0 - 2, 1, z0 - 2, Blocks.BOOKSHELF);
            set(x0 - 2, 2, z0 - 2, Blocks.BOOKSHELF);
            set(x0 + 2, 1, z0 - 2, Blocks.ENCHANTING_TABLE);
            chest(random, x0 + 2, 1, z0 + 2, i == 2 || i == 3 ? LOOT_SKY_HOARD : i == 1 ? LOOT_LIBRARY : LOOT_SKY);
        }
        // rocks that the storm keeps in the air, with lights hanging from them
        for (int i = 0; i < 9; i++) {
            int[] c = ring(i * 40 + 12, 16 + i * 7 % 22);
            int y0 = 24 + i * 5 % 13;
            double wide = 2.6 + i % 3 * 0.8;
            ball(c[0], y0, c[1], wide, wide * 0.8, (x, y, z) -> y > y0 + wide * 0.35 ? Blocks.CALCITE : roll(x, y, z) < 18 ? ModBlocks.STORMGLASS.get() : masonry(x, y, z));
            lantern(c[0], y0 - (int) wide - 5, c[1], 5, i % 2 == 0 ? Blocks.SOUL_LANTERN : Blocks.LANTERN);
        }
        // a storm of glass that turns above the circle and gets wider towards the sky
        Block[] glass = {Blocks.WHITE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS};
        round(0, 0, 32, HIGH, 23, (x, y, z) -> {
            double r = Math.hypot(x, z), wide = 3 + (y - 32) * 0.72, arm = Mth.frac(Math.atan2(z, x) / (2 * Math.PI) * 3 + y * 0.075 + 10);
            return Math.abs(r - wide) < 1.3 && arm < 0.42 ? glass[(int) (arm / 0.141) % 3] : null;
        });
        for (int i = 0; i < 8; i++) {
            int[] l = ring(i * 45 + 8, 40), g = ring(i * 90 + 80, 20);
            fill(l[0], 1, l[1], l[0], 4, l[1], Blocks.DARK_OAK_FENCE);
            set(l[0], 5, l[1], ModBlocks.GALE_LAMP.get());
            if (i < 4) guard(ModEntities.ZEPHYR.get(), g[0], 2, g[1]);
        }
    }

    // ---------------------------------------------------------------- 2: Ghastanious
    private Block burnt(int x, int y, int z) {
        int n = roll(x, y, z);
        return n < 8 ? Blocks.MAGMA_BLOCK : n < 45 ? Blocks.BLACKSTONE : n < 75 ? Blocks.BASALT : Blocks.SMOOTH_BASALT;
    }

    private void crater(RandomSource random) {
        round(0, 0, 1, 24, 47, (x, y, z) -> {
            double r = Math.hypot(x, z), a = Math.atan2(z, x), inside = 41 + y * 0.12;
            if (r < inside || x > 0 && Math.abs(z) < 6) return null;
            double top = 13 + 4 * Math.sin(a * 5 + 2) + 3 * Math.sin(a * 11) - Math.max(0, r - 44) * 2.4;
            return y > top ? null : burnt(x, y, z);
        });
        // lakes of lava in stone rims, away from every path
        for (int i = 0; i < 4; i++) {
            int[] c = ring(45 + i * 90, 29);
            round(c[0], c[1], -2, 1, 5.6, (x, y, z) -> {
                double d = Math.hypot(x - c[0], z - c[1]);
                if (y == -2) return Blocks.BLACKSTONE;
                return d < 4.5 ? y == 1 ? null : Blocks.LAVA : y < 1 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICK_SLAB;
            });
        }
        // claws of basalt that lean inwards
        for (int i = 0; i < 14; i++) {
            double angle = 14 + i * 25.7, s = Math.sin(Math.toRadians(angle)), c0 = Math.cos(Math.toRadians(angle));
            if (Math.abs(s) < 0.34 || Math.abs(c0) < 0.17) continue; // the gate, the skull and the shrines
            int height = 17 + roll(i, 6, 6) % 8;
            for (int y = 1; y <= height; y++) {
                int[] c = ring(angle, 38.5 - y * y * 0.019);
                round(c[0], c[1], y, y, 3 - y * 2.3 / height, (x, yy, z) -> yy > height - 4 ? Blocks.MAGMA_BLOCK : roll(x, yy, z) < 15 ? Blocks.CRYING_OBSIDIAN : Blocks.BASALT);
            }
        }
        // the skull of a ghast as big as a house; the hoard is behind its teeth
        paint(-46, 0, -10, -36, 20, 10, (x, y, z) -> {
            int side = Math.abs(z);
            if (y == 0) return Blocks.POLISHED_BLACKSTONE_BRICKS;
            if (y > 19 - Math.max(0, side - 6) - roll(x, 9, z) % 3 || side == 10 && y < 4) return null;
            boolean front = x == -36, eye = side >= 3 && side <= 7 && y >= 11 && y <= 14 && y - 11 <= side - 2;
            if (eye && x >= -38) return front ? Blocks.AIR : x == -37 ? Blocks.MAGMA_BLOCK : Blocks.SHROOMLIGHT;
            if (front && side == 5 && y >= 7 && y < 11) return Blocks.CRYING_OBSIDIAN; // tears
            if (side <= 6 && y <= 7 && x > -45) return front && (y == 7 || y == 6 && side % 2 == 0 || side > 5) ? Blocks.BONE_BLOCK : Blocks.AIR;
            return roll(x, y, z) < 70 ? Blocks.BONE_BLOCK : roll(z, y, x) < 60 ? Blocks.CALCITE : Blocks.SMOOTH_QUARTZ;
        });
        chest(random, -43, 1, 0, LOOT_SKY_HOARD);
        chest(random, -43, 1, 4, LOOT_SKY);
        for (int side : new int[] {-1, 1}) {
            set(-44, 1, side * 6, Blocks.SHROOMLIGHT);
            fill(-44, 1, side * 2, -44, 2, side * 2, Blocks.GOLD_BLOCK);
            // two burnt temples in the walls
            int z0 = side * 41;
            paint(-5, 0, z0 - 4, 5, 10, z0 + 4, (x, y, z) -> {
                int a = Math.abs(x), b = (z - z0) * side; // b = -4 is the front
                if (y == 0) return Blocks.POLISHED_BLACKSTONE_BRICKS;
                if (y > 6) return a <= 10 - y ? dark(x, y, z) : null;
                if (b == -4) return a % 4 == 1 || y == 6 ? Blocks.POLISHED_BASALT : Blocks.AIR;
                return a == 5 || b == 4 || y == 6 ? dark(x, y, z) : Blocks.AIR;
            });
            chest(random, 0, 1, side * 43, LOOT_SKY);
            lantern(0, 4, side * 41, 1, Blocks.LANTERN);
            set(3, 1, side * 43, Blocks.SHROOMLIGHT);
            set(-3, 1, side * 43, Blocks.SHROOMLIGHT);
            // the gate: two horns that nearly touch
            for (int y = 1; y <= 19; y++) {
                double in = 8.5 - Math.max(0, y - 6) * Math.max(0, y - 6) * 0.045, wide = 2.7 - y * 0.1;
                int z1 = (int) Math.round(side * in);
                round(43, z1, y, y, wide, (x, yy, z) -> yy % 6 == 0 ? Blocks.MAGMA_BLOCK : Blocks.POLISHED_BLACKSTONE);
            }
        }
        // burning rocks that never came down
        for (int i = 0; i < 8; i++) {
            int[] c = ring(i * 45 + 22, 13 + i * 9 % 25);
            int y0 = 30 + i * 7 % 19;
            double wide = 2.4 + i % 4 * 0.8;
            ball(c[0], y0, c[1], wide, wide, (x, y, z) -> y > y0 + wide * 0.3 ? Blocks.NETHERRACK : burnt(x, y, z));
            ball(c[0], y0 - 1, c[1], wide * 0.5, wide, (x, y, z) -> Blocks.MAGMA_BLOCK);
        }
        // bones of the ones who came before
        for (int i = 0; i < 12; i++) {
            int[] c = ring(20 + i * 61, 15 + i % 3 * 7);
            set(c[0], 1, c[1], i % 2 == 0 ? Blocks.BONE_BLOCK : Blocks.SKELETON_SKULL);
        }
    }

    // ---------------------------------------------------------------- 3: the Dragoon
    private void roost(RandomSource random) {
        for (int i = 0; i < Dragoon.PILLARS; i++) {
            double angle = (i + 0.5) * 360 / Dragoon.PILLARS;
            int[] c = ring(angle, Dragoon.PILLAR_RING), v = ring(angle, Dragoon.PILLAR_RING - 7);
            int height = 17 + i * 3 % 8; // a vent lifts 26 blocks high: every top can be reached
            round(c[0], c[1], 1, height, 5, (x, y, z) -> {
                double r = Math.hypot(x - c[0], z - c[1]);
                if (y > 3 && y < height - 2 && r > 3.7) return null; // foot and head are wider than the shaft
                if (y == height) return r < 1.6 ? Blocks.AMETHYST_BLOCK : Blocks.POLISHED_DEEPSLATE;
                double turn = Mth.frac(Math.atan2(z - c[1], x - c[0]) / (2 * Math.PI) + y * 0.07 + 10);
                return r > 2.5 && turn < 0.17 ? ModBlocks.STORMGLASS.get() : y < 4 || y > height - 3 ? Blocks.POLISHED_DEEPSLATE : slate(x, y, z);
            });
            for (int k = 0; k < 4; k++) { // a crown of horns around the crystal
                int[] h = ring(45 + k * 90, 4);
                fill(c[0] + h[0], height + 1, c[1] + h[1], c[0] + h[0], height + 3, c[1] + h[1], k % 2 == 0 ? ModBlocks.STORMGLASS.get() : Blocks.POLISHED_DEEPSLATE);
            }
            set(v[0], 0, v[1], ModBlocks.GALE_VENT.get());
            // bridges from pillar to pillar, broken in the middle
            int[] d = ring(angle + 45, Dragoon.PILLAR_RING);
            for (int k = 6; k <= 34; k++) {
                float share = k / 40F;
                if (share > 0.36 && share < 0.64) continue;
                int x0 = Math.round(Mth.lerp(share, c[0], d[0])), z0 = Math.round(Mth.lerp(share, c[1], d[1])), y0 = 9 + (int) Math.round(6 * Math.sin(share * Math.PI));
                paint(x0 - 1, y0, z0 - 1, x0 + 1, y0 + 1, z0 + 1, this::slate);
            }
        }
        // the nest: a ring of branches and bones that leaves four gaps, with three eggs in it
        round(0, 0, 1, 3, 17.6, (x, y, z) -> {
            double r = Math.hypot(x, z);
            if (r < 13.6 + y * 0.5 || r > 17.6 - y * 0.5 || Math.min(Math.abs(x), Math.abs(z)) < 3) return null;
            int n = roll(x, y, z);
            return y == 3 && n < 45 ? null : n < 35 ? ModBlocks.GALEWOOD_LOG.get() : n < 55 ? Blocks.BONE_BLOCK : n < 80 ? Blocks.HAY_BLOCK : Blocks.STRIPPED_OAK_WOOD;
        });
        for (int i = 0; i < 3; i++) {
            int[] c = ring(45 + (i + 1) * 90, 15.5);
            ball(c[0], 4, c[1], 2.5, 3.9, (x, y, z) -> (x + y + z) % 4 == 0 ? ModBlocks.STORMGLASS.get() : roll(x, y, z) < 35 ? Blocks.AMETHYST_BLOCK : Blocks.PURPUR_BLOCK);
        }
        // the idol of the first dragon: neck and head, and wings of glass behind it
        for (int side : new int[] {-1, 1}) paint(-41, 1, side < 0 ? -34 : 4, -40, 40, side < 0 ? -4 : 34, (x, y, z) -> {
            double dz = Math.abs(z) - 3, dy = y - 9, a = Math.atan2(dy, dz), r = Math.hypot(dy, dz);
            if (a < -0.25 || a > 1.4) return null;
            double finger = Mth.frac((a + 0.25) / 0.33), end = 31 - 5 * Math.sin(finger * Math.PI) - Math.max(0, 0.5 - a) * 6;
            if (r > end) return null;
            boolean bone = Math.min(finger, 1 - finger) * 0.33 * r < 0.75 || r < 3;
            return bone ? Blocks.POLISHED_DEEPSLATE : x == -40 ? null : roll(x, y, z) < 7 ? null : r > end - 5 ? Blocks.PURPLE_STAINED_GLASS : Blocks.BLUE_STAINED_GLASS;
        });
        paint(-45, 1, -5, -38, 4, 5, (x, y, z) -> y == 4 && (x > -40 || Math.abs(z) > 3) ? null : Blocks.POLISHED_DEEPSLATE);
        for (int y = 4; y <= 22; y++) {
            int x0 = -42 + (int) Math.round(2.5 * Math.sin((y - 4) * 0.17));
            round(x0, 0, y, y, 3.3 - y * 0.05, (x, yy, z) -> x > x0 + 1 ? Blocks.CALCITE : slate(x, yy, z));
        }
        paint(-44, 20, -3, -30, 27, 3, (x, y, z) -> {
            int a = Math.abs(z);
            if (x > -37) { // jaws
                double wide = 2.6 - (x + 37) * 0.17;
                if (a > wide) return null;
                return y == 23 || y == 24 ? Blocks.POLISHED_DEEPSLATE : y == 20 ? Blocks.DEEPSLATE_TILES : (y == 22 || y == 21) && a > wide - 1 && Math.floorMod(x, 2) == 0 ? Blocks.BONE_BLOCK : null;
            }
            if (y > 26 || y < 20) return null;
            return a == 3 && x == -38 && y == 24 ? Blocks.SEA_LANTERN : a == 3 && (y == 26 || y == 20) ? null : slate(x, y, z);
        });
        for (int side : new int[] {-1, 1}) for (int k = 0; k < 9; k++) masonry(-43 - k / 2, 26 + k, side * (2 + k / 4), -42 - k / 2, 27 + k, side * (2 + k / 4));
        chest(random, -36, 1, 0, LOOT_SKY_HOARD);
        for (int i = 0; i < 9; i++) set(-37 + i % 3, 1, (i < 5 ? -1 : 1) * (2 + i % 4), i % 2 == 0 ? Blocks.GOLD_BLOCK : Blocks.RAW_GOLD_BLOCK);
        // hoards under arches
        for (int side : new int[] {-1, 1}) {
            for (int k = -5; k <= 5; k++) {
                int high = 10 - Math.abs(k) * Math.abs(k) / 5;
                fill(k, Math.abs(k) == 5 ? 1 : high - 1, side * 47, k, high, side * 48, Blocks.POLISHED_DEEPSLATE);
                if (Math.abs(k) == 3) fill(k, 1, side * 48, k, 2, side * 48, Blocks.RAW_GOLD_BLOCK);
            }
            chest(random, 0, 1, side * 48, LOOT_SKY);
            lantern(0, 6, side * 47, 2, Blocks.SOUL_LANTERN);
        }
        // the way in leads through the ribs of an older dragon
        for (int x = 38; x <= 53; x += 3) for (int y = 1; y <= 14; y++) {
            int z0 = (int) Math.round(8 * Math.sqrt(Math.max(0, 1 - (y - 3) * (y - 3) / 130.0)));
            for (int side : new int[] {-1, 1}) paint(x, y, side * z0 - (side < 0 ? 0 : 1), x, y, side * z0 + (side < 0 ? 1 : 0), (a, b, c) -> Blocks.BONE_BLOCK);
        }
        for (int x = 37; x <= 53; x++) set(x, 14, 0, Blocks.BONE_BLOCK);
        for (int i = 0; i < 6; i++) {
            int[] g = ring(i * 60 + 30, 20), l = ring(i * 60 + 15, 44);
            guard(ModEntities.STORMHAWK.get(), g[0], 12, g[1]);
            fill(l[0], 1, l[1], l[0], 3, l[1], Blocks.POLISHED_DEEPSLATE_WALL);
            set(l[0], 4, l[1], ModBlocks.GALE_LAMP.get());
        }
    }

    // ---------------------------------------------------------------- 4: the Dark Angel
    private static final String[][] RUNES = {{"##...##", ".#####.", "...#...", "..###.."}, {"#####..", "#...###", "..##..#", "..#####"}, {"..#..##", "###.##.", "..###..", ".##.###"}, {"####...", "...#.##", ".#####.", "##...#."}};
    private static final int COLUMNS = 36, DECK = 24;

    /** Signs in a circle around the altar, every one seven by four squares of this size. */
    private static boolean rune(int x, int z, int count, double radius, double from, int size) {
        double step = 360.0 / count;
        int i = Math.floorMod((int) Math.round((Math.toDegrees(Math.atan2(z, x)) - from) / step), count);
        int[] c = ring(from + i * step, radius);
        int u = Math.floorDiv(x - c[0] + 7 * size / 2, size), v = Math.floorDiv(z - c[1] + 2 * size, size);
        return u >= 0 && u < 7 && v >= 0 && v < 4 && RUNES[i % 4][v].charAt(u) == '#';
    }

    private static int[] shrine(int i) {
        return ring(SanctuaryTrial.FIRST_ANGLE + i * 120, SanctuaryTrial.SHRINE_RING);
    }

    /** The dark power that runs through everything here. */
    private Block corrupt(int x, int y, int z) {
        int n = roll(x, y, z);
        return n < 50 ? Blocks.CRYING_OBSIDIAN : n < 80 ? Blocks.AMETHYST_BLOCK : Blocks.PURPLE_CONCRETE;
    }

    private Block sanctumFloor(int x, int z, double r) {
        for (int i = 0; i < SanctuaryTrial.SHRINES; i++) {
            int[] c = shrine(i);
            double d = Math.hypot(x - c[0], z - c[1]);
            if (d < 0.5) return Blocks.LODESTONE; // where the sanctuary stands: the fight looks for this block
            if (d < 7) return d > 6 || d > 1.8 && d < 2.8 ? Blocks.GOLD_BLOCK : (x + z) % 4 == 0 ? Blocks.CHISELED_QUARTZ_BLOCK : roll(x, 0, z) < 60 ? Blocks.QUARTZ_BRICKS : Blocks.SMOOTH_QUARTZ;
        }
        if (r > 4.6 && r < 6.3) return Blocks.PURPLE_STAINED_GLASS;
        if (r > 17.2 && r < 19.6 || r > 44 && r < 45.6) return corrupt(x, 0, z);
        if (r > 19 && r < 45) for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3;
            if (x * Math.cos(a) + z * Math.sin(a) > 0 && Math.abs(z * Math.cos(a) - x * Math.sin(a)) < 1.3) return corrupt(x, 0, z);
        }
        if (rune(x, z, 8, 11.8, 22.5, 1)) return Blocks.PURPLE_STAINED_GLASS;
        if (r > 20 && rune(x, z, 14, 24, 12.8, 1)) return Blocks.MAGENTA_STAINED_GLASS;
        if (r > 27 && r < 43.5 && rune(x, z, 12, 36, 15, 2)) return Math.floorMod(x / 9 + z / 9, 2) == 0 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS;
        if (Math.floorMod(x, 6) == 0 || Math.floorMod(z, 6) == 0) return Blocks.POLISHED_BLACKSTONE;
        int n = roll(x, 0, z);
        return Math.floorMod(x, 6) == 3 && Math.floorMod(z, 6) == 3 ? Blocks.CHISELED_DEEPSLATE : n < 45 ? Blocks.DEEPSLATE_TILES : n < 60 ? Blocks.CRACKED_DEEPSLATE_TILES : slate(x, 0, z);
    }

    /** Old stone with purple veins that run through whole walls. */
    private Block veined(int x, int y, int z) {
        double v = Math.sin(x * 0.19 + y * 0.11) + Math.sin(z * 0.21 - y * 0.15) + 0.5 * Math.sin((x - z) * 0.3 + y * 0.23);
        if (Math.abs(v) < 0.13) return roll(x, y, z) < 55 ? Blocks.AMETHYST_BLOCK : Blocks.PURPLE_STAINED_GLASS;
        if (Math.abs(v) < 0.2) return Blocks.CRYING_OBSIDIAN;
        return roll(x, y, z) < 25 ? Blocks.DEEPSLATE_TILES : slate(x, y, z);
    }

    /** How high the ring still stands in this direction. */
    private static double ringTop(double a) {
        return 50 - Math.max(0, 6 + 13 * Math.sin(a * 2 + 2.6) + 9 * Math.sin(a * 5 + 1));
    }

    private void cathedral(RandomSource random) {
        // light below everything in the floor that is made of glass
        round(0, 0, -1, -1, 46, (x, y, z) -> {
            Block above = floor(x, z);
            return above == Blocks.PURPLE_STAINED_GLASS || above == Blocks.MAGENTA_STAINED_GLASS ? Blocks.SEA_LANTERN : null;
        });
        // two rows of columns on top of each other, with a gallery between them, broken off here and there
        round(0, 0, 1, 50, 58.5, (x, y, z) -> {
            double r = Math.hypot(x, z);
            if (r < 49) return null;
            double a = Math.atan2(z, x), around = (Mth.frac(a / (2 * Math.PI) * COLUMNS + COLUMNS) - 0.5) * 2 * Math.PI / COLUMNS * r, side = Math.abs(around);
            if (y > ringTop(a) - roll(x, 3, z) % 4) return null;
            if (y >= DECK && y < DECK + 3) return y == DECK + 1 ? Blocks.POLISHED_DEEPSLATE : veined(x, y, z);
            if (y >= 46 && r > 50 && r < 57) return veined(x, y, z);
            if (y == DECK + 3) return r > 57.4 || side < 1.7 && r > 51.5 && r < 55.5 ? veined(x, y, z) : null; // a low wall along the outside
            if (y < DECK) {
                double wide = y < 3 || y > 20 ? 2.6 : 2; // foot and head, then an arch to the next one
                if (y > 18) wide = Math.max(wide, 2 + (y - 18) * (y - 18) * 0.11);
                return side < wide && r > 50 && r < 57 ? veined(x, y, z) : null;
            }
            return side < (y > 43 ? 2.6 : 1.7) && r > 51.5 && r < 55.5 ? veined(x, y, z) : null;
        });
        // two great stairs along the inside of the ring; only one of them still reaches the gallery
        for (int side : new int[] {-1, 1}) round(0, 0, 1, DECK + 2, 49.4, (x, y, z) -> {
            double r = Math.hypot(x, z), along = (Math.toDegrees(Math.atan2(z * side, x)) - 66) / 54;
            if (r < 44.4 || along < 0 || along > (side > 0 ? 1.1 : 0.6)) return null;
            int top = 1 + (int) Math.min(DECK + 1, along * (DECK + 2));
            if (y > top) return null;
            boolean pier = Mth.frac(along * 5) < 0.4;
            return y > top - 4 || pier ? y == top ? Blocks.DEEPSLATE_TILES : veined(x, y, z) : null;
        });
        // towers of obsidian that something has torn apart
        for (int i = 0; i < 4; i++) {
            double angle = new double[] {28, 150, 210, 332}[i], a = Math.toRadians(angle);
            int[] c = ring(angle, 34);
            int height = 17 + i * 5 % 9;
            double leanX = Math.cos(a + 0.7) * 0.3, leanZ = Math.sin(a + 0.7) * 0.3;
            paint(c[0] - 11, 1, c[1] - 11, c[0] + 11, height, c[1] + 11, (x, y, z) -> {
                double cut = 9 + (x + z) * 0.25 - (c[0] + c[1]) * 0.25, lift = y > cut ? 1.8 : 0; // the upper half has slipped to one side
                double dx = x - c[0] - y * leanX - lift, dz = z - c[1] - y * leanZ, wide = 3.4 - y * 0.07;
                if (Math.max(Math.abs(dx), Math.abs(dz)) > wide || y > height - roll(x, 5, z) % 5) return null;
                if (Math.abs(y - cut) < 1.4) return roll(x, y, z) < 45 ? Blocks.PURPLE_STAINED_GLASS : null;
                return roll(x, y, z) < 38 ? Blocks.CRYING_OBSIDIAN : roll(z, x, y) < 8 ? Blocks.AMETHYST_BLOCK : Blocks.OBSIDIAN;
            });
        }
        // two gates of the same stone, broken in the middle
        for (int side : new int[] {-1, 1}) paint(-10, 1, side < 0 ? -37 : 33, 10, 18, side < 0 ? -33 : 37, (x, y, z) -> {
            int wide = Math.abs(x);
            boolean post = wide >= 6 && wide <= 9 && y < 15, beam = y >= 13 + (wide < 6 ? roll(x, 8, z) % 2 : 0) && y <= 17 - roll(x, 2, z) % 2 && (x < -1 || x > 3);
            return !post && !beam ? null : roll(x, y, z) < 40 ? Blocks.CRYING_OBSIDIAN : roll(z, x, y) < 10 ? Blocks.PURPLE_STAINED_GLASS : Blocks.OBSIDIAN;
        });
        // the three sanctuaries: the only clean places here
        for (int i = 0; i < SanctuaryTrial.SHRINES; i++) {
            int[] c = shrine(i);
            for (int dx : new int[] {-4, 4}) for (int dz : new int[] {-4, 4}) {
                fill(c[0] + dx, 1, c[1] + dz, c[0] + dx, 1, c[1] + dz, Blocks.CHISELED_QUARTZ_BLOCK);
                fill(c[0] + dx, 2, c[1] + dz, c[0] + dx, 8, c[1] + dz, Blocks.QUARTZ_PILLAR);
                set(c[0] + dx, 11, c[1] + dz, Blocks.GOLD_BLOCK);
                set(c[0] + dx, 12, c[1] + dz, Blocks.SEA_LANTERN);
                lantern(c[0] + dx - Integer.signum(dx), 7, c[1] + dz, 1, Blocks.LANTERN);
            }
            round(c[0], c[1], 9, 10, 6.8, (x, y, z) -> {
                double d = Math.hypot(x - c[0], z - c[1]);
                return d < 4.4 ? null : y == 10 && d > 5.8 ? Blocks.GOLD_BLOCK : Blocks.QUARTZ_BRICKS;
            });
        }
        // the statue of the angel, with six wings, at the far end
        paint(-48, 1, -6, -40, 3, 6, (x, y, z) -> x > -40 - y || Math.abs(z) > 7 - y ? null : Blocks.POLISHED_BLACKSTONE_BRICKS);
        for (int side : new int[] {-1, 1}) paint(-47, 4, side < 0 ? -18 : 1, -46, 36, side < 0 ? -1 : 18, (x, y, z) -> {
            double dz = Math.abs(z), dy = y - 16, a = Math.atan2(dy, dz), r = Math.hypot(dy, dz);
            int wing = a > 0.42 && a < 1.25 ? 0 : a > -0.22 && a < 0.36 ? 1 : a > -0.95 && a < -0.3 ? 2 : -1;
            if (wing < 0 || Math.abs(z) > 17) return null;
            double feather = Mth.frac(a * 9 + 10), end = new double[] {20, 18, 13}[wing] - 2.5 * Math.abs(feather - 0.5) * 2;
            return r > end ? null : feather < 0.2 && r > 4 ? x == -46 ? null : Blocks.CRYING_OBSIDIAN : r > end - 3 ? Blocks.PURPUR_BLOCK : Blocks.POLISHED_BLACKSTONE;
        });
        for (int y = 4; y <= 18; y++) round(-44, 0, y, y, y < 13 ? 3.6 - (y - 4) * 0.16 : y == 18 ? 1.3 : 2.5, (x, yy, z) -> yy == 12 ? Blocks.GOLD_BLOCK : Blocks.SMOOTH_QUARTZ);
        ball(-44, 20, 0, 2.3, 2.5, (x, y, z) -> x >= -42 && y == 20 && Math.abs(z) == 1 ? Blocks.AMETHYST_BLOCK : Blocks.SMOOTH_QUARTZ);
        round(-44, 0, 24, 24, 3.8, (x, y, z) -> Math.hypot(x + 44, z) > 2.6 ? Blocks.GOLD_BLOCK : null);
        for (int side : new int[] {-1, 1}) fill(-43, 14, side * 3, -39, 15, side * 3, Blocks.SMOOTH_QUARTZ); // open arms
        // pieces of the ring that never came down
        for (int i = 0; i < 9; i++) {
            int[] c = ring(i * 40 + 18, 30 + i * 11 % 27);
            int y0 = 32 + i * 7 % 20;
            double wide = 2 + i % 4 * 0.7;
            ball(c[0], y0, c[1], wide, wide * 1.3, this::veined);
        }
        chest(random, -38, 1, 0, LOOT_SKY_HOARD);
        int[] high = ring(128, 54);
        chest(random, high[0], DECK + 3, high[1], LOOT_SKY_HOARD); // for those who climb the stairs
        for (int side : new int[] {-1, 1}) {
            int[] c = ring(side * 32, 48), l = ring(side * 32 + 6, 48), g = ring(side * 45, 38);
            chest(random, c[0], 1, c[1], side < 0 ? LOOT_LIBRARY : LOOT_SKY);
            set(l[0], 1, l[1], ModBlocks.GALE_LAMP.get());
            for (int k = 0; k < 4; k++) set(-39 - k % 2, 1, side * (2 + k), k % 2 == 0 ? Blocks.GOLD_BLOCK : Blocks.SOUL_LANTERN);
            guard(ModEntities.TEMPLE_SENTINEL.get(), g[0], 1, g[1]);
            guard(ModEntities.TEMPLE_SENTINEL.get(), -37, 1, side * 9);
        }
    }
}