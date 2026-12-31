package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The homes of the four lesser bosses of the Frozen Underworld: a round, even place with the altar in the middle, and
 * gentle slopes between it and the land around. The origin is the middle of the floor; the way in lies towards local +x.
 * Trees and spires generate later. They need bare earth, rimestone or ice, so every floor is either under a layer of
 * snow or made of something else, and so is every ceiling above it.
 */
public class FrozenLairPiece extends BuiltPiece {
    public enum Kind implements StringRepresentable {
        /** Eight giant trees for the monkey to jump between. */
        CANOPY(30),
        /** The sorcerer's round palace of ice. */
        SANCTUM(35),
        /** The Yeti's ring of rocks, open above. */
        HOLLOW(35),
        /** Vech's graveyard. */
        GRAVES(32);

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

    /** Width of the slope around the place, and so the largest difference in height it can overcome. */
    static final int SLOPE = 18;
    private static final int DEEP = 30, HIGH = 36;

    private final Kind kind;

    public FrozenLairPiece(Kind kind, BlockPos origin, int turn) {
        super(ModWorldgen.FROZEN_LAIR_PIECE.get(), origin, turn, new BoundingBox(-kind.radius - SLOPE, -DEEP, -kind.radius - SLOPE, kind.radius + SLOPE, HIGH, kind.radius + SLOPE));
        this.kind = kind;
    }

    public FrozenLairPiece(CompoundTag tag) {
        super(ModWorldgen.FROZEN_LAIR_PIECE.get(), tag);
        this.kind = Kind.valueOf(tag.getString("Kind"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Kind", kind.name());
    }

    @Override
    protected Block masonry(int x, int y, int z) {
        int r = roll(x, y, z);
        return r < 25 ? ModBlocks.CRACKED_RIMESTONE_BRICKS.get() : ModBlocks.RIMESTONE_BRICKS.get();
    }

    private static int[] ring(double degrees, double radius) {
        double a = Math.toRadians(degrees);
        return new int[] {(int) Math.round(Math.cos(a) * radius), (int) Math.round(Math.sin(a) * radius)};
    }

    @Override
    protected void build(RandomSource random) {
        ground();
        switch (kind) {
            case CANOPY -> canopy(random);
            case SANCTUM -> sanctum(random);
            case HOLLOW -> hollow(random);
            case GRAVES -> graves(random);
        }
        // the altar on its own small round floor
        round(0, 0, 0, 0, 3.6, (x, y, z) -> Math.hypot(x, z) < 1.5 ? ModBlocks.CHISELED_RIMESTONE.get() : masonry(x, y, z));
        round(0, 0, 1, 1, 3.6, (x, y, z) -> Blocks.AIR);
        set(0, 1, 0, switch (kind) {
            case CANOPY -> ModBlocks.BANANA_IDOL.get();
            case SANCTUM -> ModBlocks.RIME_ALTAR.get();
            case HOLLOW -> ModBlocks.YETI_CAIRN.get();
            case GRAVES -> ModBlocks.BLOODFROST_ALTAR.get();
        });
    }

    // ---------------------------------------------------------------- the ground
    private Block floor(int x, int z) {
        int n = roll(x, 0, z);
        return switch (kind) {
            case CANOPY -> n < 20 ? Blocks.MOSS_BLOCK : n < 35 ? ModBlocks.PERMAFROST.get() : Blocks.SNOW_BLOCK;
            case SANCTUM -> Math.floorMod(x, 6) == 0 && Math.floorMod(z, 6) == 0 ? ModBlocks.FROST_LAMP.get() : Math.floorMod(x, 6) == 0 || Math.floorMod(z, 6) == 0 ? ModBlocks.CHISELED_RIMESTONE.get() : masonry(x, 0, z);
            case HOLLOW -> n < 25 ? ModBlocks.RIMESTONE.get() : n < 32 ? Blocks.COBBLED_DEEPSLATE : Blocks.SNOW_BLOCK;
            case GRAVES -> n < 40 ? Blocks.SOUL_SOIL : n < 60 ? Blocks.GRAVEL : ModBlocks.PERMAFROST.get();
        };
    }

    /** Even inside of the radius; outside of it at most one block up or down per step, until it meets the land. */
    private void ground() {
        int out = kind.radius + SLOPE;
        for (int x = Math.max(-out, part.minX()); x <= Math.min(out, part.maxX()); x++) for (int z = Math.max(-out, part.minZ()); z <= Math.min(out, part.maxZ()); z++) {
            double r = Math.hypot(x, z);
            if (r > out) continue;
            int step = Math.max(0, (int) Math.ceil(r - kind.radius));
            boolean buried = get(x, step + 1, z) != null && !get(x, step + 1, z).isAir();
            for (int y = step + 1; y <= HIGH; y++) if (!get(x, y, z).isAir()) set(x, y, z, Blocks.AIR);
            if (step > 0) {
                if (buried) set(x, step, z, Blocks.SNOW_BLOCK);
                foundation(x, -step, z, DEEP - step, ModBlocks.RIMESTONE.get());
                continue;
            }
            set(x, 0, z, floor(x, z));
            foundation(x, -1, z, DEEP - 1, ModBlocks.RIMESTONE.get());
            if (kind != Kind.SANCTUM) set(x, 1, z, Blocks.SNOW);
        }
    }

    // ---------------------------------------------------------------- 1: the Icy Monkey
    private void canopy(RandomSource random) {
        for (int i = 0; i < 8; i++) {
            double angle = 22.5 + i * 45;
            int[] c = ring(angle, 16);
            int height = 25 + roll(i, 5, 5) % 5;
            // crown: rings of needles that get smaller towards the top
            for (int y = 15; y <= height + 2; y++) {
                double wide = (height + 3 - y) * 0.42 * (y % 3 == 0 ? 1.25 : y % 3 == 1 ? 1 : 0.7) + 0.8;
                round(c[0], c[1], y, y, Math.min(5.5, wide), (x, yy, z) -> roll(x, yy, z) < 88 ? ModBlocks.FROSTPINE_LEAVES.get() : null);
            }
            paint(c[0] - 1, 1, c[1] - 1, c[0] + 1, height, c[1] + 1, (x, y, z) -> Math.abs(x - c[0]) + Math.abs(z - c[1]) < 2 || y < 3 ? ModBlocks.FROSTPINE_LOG.get() : null);
            // a branch to sit on, towards the middle, and a bunch of bananas that glows below it
            int high = 8 + i % 3;
            for (int k = 2; k <= 6; k++) {
                int[] b = ring(angle, 16 - k);
                fill(b[0], high, b[1], b[0], high, b[1], ModBlocks.FROSTPINE_LOG.get());
                fill(b[0], high, b[1] + 1, b[0], high, b[1] + 1, ModBlocks.FROSTPINE_LOG.get());
            }
            int[] lamp = ring(angle, 11);
            set(lamp[0], high - 1, lamp[1], Blocks.OCHRE_FROGLIGHT);
            set(lamp[0], high - 2, lamp[1], Blocks.OCHRE_FROGLIGHT);
        }
        // huts between the trees
        for (int i = 0; i < 4; i++) {
            int[] c = ring(i * 90 + 45, 25);
            int x0 = c[0], z0 = c[1];
            paint(x0 - 2, 0, z0 - 2, x0 + 2, 4, z0 + 2, (x, y, z) -> {
                boolean wall = Math.abs(x - x0) == 2 || Math.abs(z - z0) == 2, corner = Math.abs(x - x0) == 2 && Math.abs(z - z0) == 2;
                if (y == 0 || y == 4) return ModBlocks.FROSTPINE_PLANKS.get();
                if (corner) return ModBlocks.FROSTPINE_LOG.get();
                return wall && x != x0 && z != z0 ? ModBlocks.FROSTPINE_PLANKS.get() : Blocks.AIR;
            });
            set(x0, 4, z0, ModBlocks.FROST_LAMP.get());
            chest(random, x0 + 1, 1, z0 + 1, i == 2 ? LOOT_FROZEN_HOARD : LOOT_FROZEN);
        }
        for (int i = 0; i < 3; i++) {
            int[] p = ring(i * 120 + 60, 22);
            guard(ModEntities.RIMEBOUND.get(), p[0], 1, p[1]);
        }
    }

    // ---------------------------------------------------------------- 2: the Frozen Sorcerer
    private void sanctum(RandomSource random) {
        double arena = 23, inner = 25, outer = 32, wall = 34.5;
        round(0, 0, 1, 31, wall, (x, y, z) -> {
            double r = Math.hypot(x, z);
            double degrees = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(z, x)) * 10), 300) / 10.0;
            if (r < inner) {
                // a flat dome on top of the round wall
                double dome = 15 + Math.sqrt(Math.max(0, 1 - r * r / (inner * inner))) * 13;
                if (y > 15) return Math.abs(y - dome) < 1.1 ? degrees < 3 || Math.abs(r - 12) < 1 ? masonry(x, y, z) : Blocks.LIGHT_BLUE_STAINED_GLASS : null;
                if (r < arena) return null;
                if (x < 0 && Math.abs(z) <= 2 && y <= 5) return null; // the inner door, opposite to the gate
                return degrees > 12 && degrees < 18 && y > 3 && y < 12 ? r < arena + 1 ? Blocks.LIGHT_BLUE_STAINED_GLASS : ModBlocks.FROST_LAMP.get() : masonry(x, y, z);
            }
            if (r < outer) return y == 9 ? masonry(x, y, z) : null;
            if (x > 0 && Math.abs(z) <= 2 && y <= 5) return null; // the gate
            return y <= 11 || y == 12 && degrees % 6 < 3 ? masonry(x, y, z) : null;
        });
        for (int i = 0; i < 6; i++) {
            // towers in the outer wall, and pillars in the hall
            int[] t = ring(30 + i * 60, 34), p = ring(30 + i * 60, 17);
            round(t[0], t[1], 1, 19, 3.6, (x, y, z) -> Math.hypot(x, z) < outer ? null : y == 17 && (x == t[0] || z == t[1]) ? ModBlocks.FROST_LAMP.get() : masonry(x, y, z));
            for (int k = 0; 4.6 - k * 0.45 > 0; k++) round(t[0], t[1], 20 + k, 20 + k, 4.6 - k * 0.45, (x, y, z) -> roll(x, y, z) < 40 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE);
            for (int x = t[0] - 4; x <= t[0] + 4; x++) for (int z = t[1] - 4; z <= t[1] + 4; z++) if (Math.hypot(x - t[0], z - t[1]) < 3.6) foundation(x, 0, z, DEEP - 1, ModBlocks.RIMESTONE_BRICKS.get());
            round(p[0], p[1], 1, 23, 1.6, (x, y, z) -> y == 23 ? ModBlocks.CHISELED_RIMESTONE.get() : y % 6 == 5 ? ModBlocks.FROSTGLOW.get() : Blocks.BLUE_ICE);
        }
        for (int i = 0; i < 12; i++) {
            int[] l = ring(15 + i * 30, 28.5);
            set(l[0], 9, l[1], ModBlocks.FROST_LAMP.get());
        }
        for (int side : new int[] {-1, 1}) {
            for (int angle : new int[] {60, 120}) {
                int[] c = ring(side * angle, 30), g = ring(side * angle, 27), shelf = ring(side * (angle + 12), 30.5);
                chest(random, c[0], 1, c[1], angle == 60 ? LOOT_FROZEN : side == 1 ? LOOT_LIBRARY : LOOT_FROZEN_HOARD);
                fill(shelf[0], 1, shelf[1], shelf[0], 3, shelf[1], Blocks.BOOKSHELF);
                guard(ModEntities.FROST_WRAITH.get(), g[0], 1, g[1]);
            }
            int[] g = ring(side * 90, 28);
            guard(ModEntities.RIMEBOUND.get(), g[0], 1, g[1]);
        }
    }

    // ---------------------------------------------------------------- 3: the Yeti
    /** Height of the rocks around the place, in steps so that it looks broken. */
    private static double rim(int x, int z) {
        double a = Math.atan2(z, x);
        return 11 + 3.5 * Math.sin(a * 3 + 1) + 2.5 * Math.sin(a * 7) + 1.5 * Math.sin(a * 17);
    }

    private void hollow(RandomSource random) {
        round(0, 0, 1, 22, 35, (x, y, z) -> {
            double r = Math.hypot(x, z), inside = 26 + y * 0.12;
            if (r < inside || x > 0 && Math.abs(z) < 5) return null;
            double top = rim(x, z) - Math.max(0, r - 31) * 2.2;
            if (y > top) return null;
            int n = roll(x, y, z);
            return y > top - 1.5 ? Blocks.SNOW_BLOCK : n < 25 ? Blocks.PACKED_ICE : n < 35 ? Blocks.COBBLED_DEEPSLATE : ModBlocks.RIMESTONE.get();
        });
        // three caves in the rocks, each with a nest of bones
        for (int i = 1; i <= 3; i++) {
            int[] c = ring(i * 90, 29);
            round(c[0], c[1], 1, 5, 4.6, (x, y, z) -> {
                double wide = 3.6 - (y - 1) * 0.5, d = Math.hypot(x - c[0], z - c[1]);
                return y < 5 && d < wide ? y == 1 ? Blocks.SNOW : Blocks.AIR : d < wide + 1.1 ? Blocks.COBBLED_DEEPSLATE : null;
            });
            int[] mouth = ring(i * 90, 26);
            round(mouth[0], mouth[1], 1, 3, 2.2, (x, y, z) -> y == 1 ? Blocks.SNOW : Blocks.AIR);
            chest(random, c[0], 1, c[1], i == 2 ? LOOT_FROZEN_HOARD : LOOT_FROZEN);
            int[] lamp = ring(i * 90 + 6, 26.5);
            set(lamp[0], 4, lamp[1], ModBlocks.FROSTGLOW.get());
        }
        // bones of what it ate, and boulders to hide behind
        for (int side : new int[] {-1, 1}) for (int k = 0; k < 4; k++) for (int i = 0; i <= 8; i++) {
            double a = i / 8.0 * Math.PI / 2;
            set(-20 + k * 2, 1 + (int) Math.round(Math.sin(a) * 5), side * (int) Math.round(1 + Math.cos(a) * 4), Blocks.BONE_BLOCK);
        }
        for (int i = 0; i < 5; i++) {
            int[] c = ring(35 + i * 58, 18 + i % 2 * 3);
            double size = 1.8 + i % 3 * 0.5;
            round(c[0], c[1], 1, 3, size, (x, y, z) -> Math.hypot(x - c[0], z - c[1]) + y * 0.5 < size + 0.4 ? roll(x, y, z) < 40 ? Blocks.PACKED_ICE : ModBlocks.RIMESTONE.get() : null);
        }
        for (int i = 0; i < 6; i++) {
            int[] l = ring(30 + i * 60, 25);
            set(l[0], 1, l[1], ModBlocks.RIMESTONE_BRICK_WALL.get());
            set(l[0], 2, l[1], ModBlocks.FROST_LAMP.get());
        }
        for (int i = 0; i < 3; i++) {
            int[] p = ring(i * 120 + 60, 21);
            guard(ModEntities.RIMEBOUND.get(), p[0], 1, p[1]);
        }
    }

    // ---------------------------------------------------------------- 4: Vech
    private void graves(RandomSource random) {
        // a low wall with gaps
        round(0, 0, 1, 3, 31.5, (x, y, z) -> {
            double r = Math.hypot(x, z);
            if (r < 30.4 || x > 0 && Math.abs(z) < 4 || roll(x / 3, 9, z / 3) < 12) return null;
            return y == 1 ? masonry(x, y, z) : y == 2 ? ModBlocks.RIMESTONE_BRICK_WALL.get() : roll(x, 7, z) < 12 ? Blocks.SOUL_LANTERN : null;
        });
        for (int z : new int[] {-5, 5}) {
            fill(30, 1, z, 30, 4, z, Blocks.POLISHED_DEEPSLATE);
            set(30, 5, z, ModBlocks.FROST_LAMP.get());
        }
        // graves in two rings
        for (int i = 0; i < 26; i++) {
            boolean far = i >= 11;
            double angle = far ? (i - 11) * 24 + 12 : i * 32.7 + 16;
            int[] c = ring(angle, far ? 26 : 16);
            if (c[0] > 0 && Math.abs(c[1]) < 4 || Math.abs(Math.floorMod((int) angle + 45, 90) - 45) < 13 && far) continue; // the way in, and the tombs
            int side = c[0] > 0 ? 1 : -1;
            set(c[0], 1, c[1], roll(c[0], 1, c[1]) < 50 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
            if (roll(c[0], 2, c[1]) < 60) set(c[0], 2, c[1], Blocks.COBBLED_DEEPSLATE_WALL);
            for (int k = 1; k <= 2; k++) {
                set(c[0] - side * k, 0, c[1], Blocks.NETHER_WART_BLOCK);
                set(c[0] - side * k, 1, c[1], Blocks.AIR);
            }
        }
        // three tombs, open towards the middle
        for (int i = 1; i <= 3; i++) {
            int[] c = ring(i * 90, 23);
            int x0 = c[0], z0 = c[1], dx = Integer.signum(-c[0]), dz = Integer.signum(-c[1]);
            paint(x0 - 3, 0, z0 - 3, x0 + 3, 7, z0 + 3, (x, y, z) -> {
                if (y == 0) return Blocks.DEEPSLATE_TILES;
                int a = Math.abs(x - x0), b = Math.abs(z - z0), edge = Math.max(a, b);
                if (y > 4) return edge <= 7 - y + 1 && (dx != 0 ? b : a) <= 8 - y ? Blocks.DEEPSLATE_TILES : null; // a pointed roof
                boolean door = (dx != 0 ? x - x0 == dx * 3 && b == 0 : z - z0 == dz * 3 && a == 0) && y <= 3;
                if (edge == 3) return door ? Blocks.AIR : a == 3 && b == 3 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS;
                return Blocks.AIR;
            });
            set(x0, 4, z0, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            chest(random, x0 - dx * 2, 1, z0 - dz * 2, i == 2 ? LOOT_FROZEN_HOARD : LOOT_FROZEN);
            for (int k = -2; k <= 2; k += 4) set(x0 + (dx != 0 ? 0 : k), 1, z0 + (dx != 0 ? k : 0), Blocks.NETHER_WART_BLOCK);
            guard(ModEntities.FROST_WRAITH.get(), x0, 1, z0);
        }
        // dead trees
        for (int i = 0; i < 4; i++) {
            int[] c = ring(45 + i * 90, 21);
            int high = 7 + roll(i, 1, 1) % 3;
            fill(c[0], 1, c[1], c[0], high, c[1], ModBlocks.FROSTPINE_LOG.get());
            for (int k = 1; k <= 3; k++) {
                set(c[0] + k, high - 3 + k, c[1], ModBlocks.FROSTPINE_LOG.get());
                set(c[0] - k, high - 4 + k, c[1] + (k > 1 ? 1 : 0), ModBlocks.FROSTPINE_LOG.get());
                if (k < 3) set(c[0], high - 2 + k, c[1] - k, ModBlocks.FROSTPINE_LOG.get());
            }
            set(c[0] + 3, high - 1, c[1], Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }
}