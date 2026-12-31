package com.veilrealms.world;

import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** The proving grounds. Each world has a shape of its own; all have the trial stone in the middle and an open floor around it. */
public class TrialPiece extends SitePiece {
    private static final int REACH = 27, DEEP = 12, HIGH = 26;
    private final TrialWorld world;

    public TrialPiece(TrialWorld world, BlockPos origin, int turn) {
        super(ModWorldgen.TRIAL_PIECE.get(), origin, turn, REACH, DEEP, HIGH);
        this.world = world;
    }

    public TrialPiece(CompoundTag tag) {
        super(ModWorldgen.TRIAL_PIECE.get(), tag, REACH, DEEP);
        this.world = TrialWorld.values()[tag.getInt("World")];
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putInt("World", world.ordinal());
    }

    @Override
    protected void build(RandomSource random) {
        switch (world) {
            case OVERWORLD -> grove(random);
            case NETHER -> pit(random);
            case END -> ring(random);
            case MOONLIT -> court(random);
            case FROZEN -> basin(random);
            case SKY -> nest(random);
            case FUNGAL -> hollow(random);
        }
        set(0, 1, 0, ModBlocks.TRIAL_STONE.get());
    }

    // ---------------------------------------------------------------- parts
    /** A pillar that thickness makes round. */
    private void pillar(int x, int z, int y0, int y1, double thick, Paint paint) {
        round(x, z, y0, y1, thick, paint);
    }

    // ---------------------------------------------------------------- Overworld: standing stones under an old tree
    private void grove(RandomSource random) {
        Paint mossy = (x, y, z) -> roll(x, y, z) < 55 ? Blocks.MOSSY_COBBLESTONE : roll(x, y, z) < 80 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE;
        ground(17, 14, Blocks.DIRT, (x, y, z) -> {
            double d = Math.hypot(x, z);
            if (d < 3.2 || d > 8.4 && d < 9.6) return mossy.at(x, y, z);
            return roll(x, y, z) < 60 ? Blocks.MOSS_BLOCK : roll(x, y, z) < 85 ? Blocks.PODZOL : Blocks.COARSE_DIRT;
        });
        // eight gates of two stones and a lintel; two of them have fallen
        for (int i = 0; i < 8; i++) {
            boolean fallen = i == 2 || i == 5;
            int[] a = polar(i * 45 + 12, 13.5), b = polar(i * 45 + 33, 13.5);
            pillar(a[0], a[1], 1, fallen ? 2 : 6, 1.3, mossy);
            pillar(b[0], b[1], 1, 6, 1.3, mossy);
            if (fallen) continue;
            for (int k = 0; k <= 12; k++) {
                int x = Math.round(a[0] + (b[0] - a[0]) * k / 12F), z = Math.round(a[1] + (b[1] - a[1]) * k / 12F);
                paint(x, 7, z, x, 7, z, mossy);
                if (k == 6) set(x, 6, z, hanging(Blocks.LANTERN));
            }
        }
        // roots of the old tree run over the floor from its stump at the edge
        pillar(-19, 0, 0, 11, 3.4, (x, y, z) -> Math.hypot(x + 19, z) < 2 && y > 0 && y < 5 ? Blocks.AIR : y > 8 && roll(x, y, z) < 45 ? null : Blocks.DARK_OAK_WOOD);
        for (int k = 0; k < 11; k++) {
            set(-16 + k, k < 6 ? 1 : 0, (int) Math.round(Math.sin(k * 0.7) * 1.6) - 3, log(Blocks.DARK_OAK_WOOD, Direction.Axis.X));
            set(-16 + k, k < 5 ? 1 : 0, (int) Math.round(Math.cos(k * 0.6) * 1.6) + 3, log(Blocks.DARK_OAK_WOOD, Direction.Axis.X));
        }
        set(-19, 4, 0, Blocks.SHROOMLIGHT);
        chest(random, -19, 1, 0, LOOT_COMMON);
    }

    // ---------------------------------------------------------------- Nether: a ring for bulls, with walls to run against
    private void pit(RandomSource random) {
        Paint black = (x, y, z) -> roll(x, y, z) < 25 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : roll(x, y, z) < 32 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS;
        ground(19, 16, Blocks.NETHERRACK, (x, y, z) -> {
            double d = Math.hypot(x, z);
            if (d > 13.4) return Blocks.POLISHED_BLACKSTONE_BRICKS;
            if (d < 2.4 || (int) d % 5 == 0) return Blocks.POLISHED_BASALT;
            return roll(x, y, z) < 40 ? Blocks.SOUL_SAND : roll(x, y, z) < 44 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE;
        });
        // the wall of the ring and three rows of seats behind it, open in four places
        paint(-19, 1, -19, 19, 6, 19, (x, y, z) -> {
            double d = Math.hypot(x, z);
            if (d < 13.4 || d >= 19 || Math.min(Math.abs(x), Math.abs(z)) <= 1) return null;
            if (d < 14.6) return y <= 4 ? black.at(x, y, z) : null;
            int row = d < 16 ? 2 : d < 17.5 ? 3 : 4;
            return y <= row ? black.at(x, y, z) : null;
        });
        for (int i = 0; i < 8; i++) {
            int[] p = polar(i * 45 + 22.5, 18);
            pillar(p[0], p[1], 1, 9 + i % 3 * 2, 1.3, (x, y, z) -> Blocks.BASALT);
            set(p[0], 10 + i % 3 * 2, p[1], Blocks.SHROOMLIGHT);
            // a pair of horns above every second gate
            int[] q = polar(i * 45 + 22.5, 14);
            set(q[0], 5, q[1], Blocks.BONE_BLOCK);
            set(q[0], 6, q[1], i % 2 == 0 ? Blocks.SOUL_LANTERN : Blocks.BONE_BLOCK);
        }
        chest(random, 16, 4, 5, LOOT_COMMON);
        chest(random, -16, 4, -5, LOOT_COMMON);
    }

    // ---------------------------------------------------------------- End: the broken ring of a star
    private void ring(RandomSource random) {
        ground(16, 20, Blocks.END_STONE, (x, y, z) -> {
            double d = Math.hypot(x, z), a = Math.atan2(z, x);
            double star = 6.5 + 5 * Math.cos(a * 5); // five rays
            return d < star ? Blocks.PURPUR_BLOCK : d < star + 1.2 ? Blocks.OBSIDIAN : roll(x, y, z) < 30 ? Blocks.END_STONE : Blocks.END_STONE_BRICKS;
        });
        // a great wheel stands on its rim behind the floor; a quarter of it is gone
        for (int k = 0; k < 240; k++) {
            double a = Math.toRadians(k * 1.5 - 90);
            if (k > 95 && k < 150) continue;
            int z = (int) Math.round(Math.cos(a) * 10), y = 11 + (int) Math.round(Math.sin(a) * 10);
            paint(-15, y, z, -14, y, z, (x, h, w) -> roll(x, h, w) < 20 ? Blocks.CRYING_OBSIDIAN : Blocks.PURPUR_PILLAR);
        }
        // pieces of it hang in the air, and spikes stand around
        for (int i = 0; i < 10; i++) {
            int[] p = polar(i * 36 + 10, 14);
            if (p[0] < -10) continue;
            pillar(p[0], p[1], 1, 2 + i % 4 * 2, 1.2, (x, y, z) -> Blocks.OBSIDIAN);
            set(p[0], 3 + i % 4 * 2, p[1], Blocks.END_ROD);
            int[] q = polar(i * 36 + 28, 11);
            paint(q[0], 9 + i % 3 * 2, q[1], q[0] + 1, 9 + i % 3 * 2, q[1] + 1, (x, y, z) -> i(x, z) ? Blocks.PURPUR_BLOCK : Blocks.CRYING_OBSIDIAN);
        }
        chest(random, -11, 1, 0, LOOT_COMMON);
    }

    private static boolean i(int x, int z) {
        return (x + z & 1) == 0;
    }

    // ---------------------------------------------------------------- Moonlit: a square court full of lamps
    private void court(RandomSource random) {
        ground(22, 14, ModBlocks.MOONSTONE.get(), (x, y, z) -> null);
        int side = 15;
        paint(-side, 0, -side, side, 0, side, (x, y, z) -> Math.max(Math.abs(x), Math.abs(z)) == 8 || Math.abs(x) == Math.abs(z) ? ModBlocks.CHISELED_MOONSTONE.get() : ((x >> 1) + (z >> 1) & 1) == 0 ? ModBlocks.MOONSTONE_BRICKS.get() : Blocks.POLISHED_DEEPSLATE);
        // a covered walk on all four sides: outer wall with windows, inner columns, roof of slabs
        paint(-side, 1, -side, side, 5, side, (x, y, z) -> {
            int far = Math.max(Math.abs(x), Math.abs(z)), along = Math.min(Math.abs(x), Math.abs(z));
            if (far == side) return along <= 2 && y <= 4 ? null : y >= 2 && y <= 3 && along % 4 == 1 && along > 3 ? Blocks.IRON_BARS : masonry(x, y, z);
            if (far == side - 4 && (along % 4 == 0 && along != 0 || along == far)) return y <= 4 ? ModBlocks.MOONSTONE_BRICK_WALL.get() : masonry(x, y, z);
            return y == 5 && far >= side - 4 ? masonry(x, y, z) : null;
        });
        paint(-side, 6, -side, side, 6, side, (x, y, z) -> Math.max(Math.abs(x), Math.abs(z)) == side && (x + z & 1) == 0 ? ModBlocks.MOONSTONE_BRICK_SLAB.get() : null);
        // lamps under the roof, and lamp posts in the court; some have gone out
        for (int a = -12; a <= 12; a += 4) for (int s : new int[] {-13, 13}) {
            if (roll(a, 4, s) < 75) set(a, 4, s, hanging(Blocks.LANTERN));
            if (roll(s, 4, a) < 75) set(s, 4, a, hanging(Blocks.SOUL_LANTERN));
        }
        for (int x : new int[] {-7, 7}) for (int z : new int[] {-7, 7}) {
            for (int y = 1; y <= 5; y++) set(x, y, z, ModBlocks.MOONSTONE_BRICK_WALL.get());
            set(x, 6, z, ModBlocks.MOON_LAMP.get());
        }
        chest(random, 13, 1, 13, LOOT_COMMON);
        chest(random, -13, 1, -13, LOOT_LIBRARY);
    }

    // ---------------------------------------------------------------- Frozen: the bones of something large, around a frozen pool
    private void basin(RandomSource random) {
        ground(18, 15, ModBlocks.RIMESTONE.get(), (x, y, z) -> {
            double d = Math.hypot(x * 0.8, z);
            if (d < 9) return roll(x, y, z) < 35 ? Blocks.LIGHT_BLUE_WOOL : Blocks.LIGHT_BLUE_CONCRETE; // looks like ice, but no spires grow on it
            return roll(x, y, z) < 70 ? Blocks.WHITE_WOOL : ModBlocks.RIMESTONE_BRICKS.get();
        });
        // six pairs of ribs meet high above the pool
        for (int rib = -10; rib <= 10; rib += 4) {
            double span = 13 - Math.abs(rib) * 0.35, top = 11 - Math.abs(rib) * 0.3;
            for (int k = 0; k <= 60; k++) {
                double a = Math.PI * k / 60;
                if (rib == 6 && k > 22 && k < 34) continue; // a broken one
                int z = (int) Math.round(Math.cos(a) * span), y = (int) Math.round(Math.sin(a) * top) + 1;
                set(rib, y, z, log(Blocks.BONE_BLOCK, k < 12 || k > 48 ? Direction.Axis.Y : Direction.Axis.Z));
                if (k < 9 || k > 51) set(rib + 1, y, z, log(Blocks.BONE_BLOCK, Direction.Axis.Y));
            }
        }
        // the spine above them, and the skull at one end
        paint(-13, 12, -1, 11, 12, 1, (x, y, z) -> z == 0 || x % 2 == 0 ? Blocks.BONE_BLOCK : null);
        paint(14, 1, -4, 20, 7, 4, (x, y, z) -> {
            if (Math.abs(z) == 4 && (y == 1 || y == 7)) return null;
            if (x == 14 && y >= 2 && y <= 3 && Math.abs(z) <= 2) return Blocks.AIR; // its mouth
            if (x > 14 && x < 19 && y > 1 && y < 6 && Math.abs(z) < 3) return Blocks.AIR;
            if (x <= 15 && y == 5 && Math.abs(z) >= 2 && Math.abs(z) <= 3) return ModBlocks.FROST_LAMP.get();
            return Blocks.BONE_BLOCK;
        });
        chest(random, 17, 2, 0, LOOT_FROZEN);
        for (int i = 0; i < 6; i++) {
            int[] p = polar(i * 60 + 30, 16);
            if (p[0] > 12) continue;
            pillar(p[0], p[1], 1, 2 + i % 3, 1.3, (x, y, z) -> Blocks.PACKED_ICE);
            set(p[0], 3 + i % 3, p[1], ModBlocks.FROSTGLOW.get());
        }
    }

    // ---------------------------------------------------------------- Sky: the nest
    private void nest(RandomSource random) {
        ground(17, 18, ModBlocks.GALESTONE.get(), (x, y, z) -> {
            double d = Math.hypot(x, z);
            return d < 2.5 ? ModBlocks.GALESTONE_BRICKS.get() : d < 12 ? roll(x, y, z) < 50 ? Blocks.HAY_BLOCK : Blocks.STRIPPED_SPRUCE_WOOD : Blocks.SPRUCE_WOOD;
        });
        // the rim is woven of trunks, higher at the back; three gaps lead in
        paint(-17, 1, -17, 17, 5, 17, (x, y, z) -> {
            double d = Math.hypot(x, z), a = Math.toDegrees(Math.atan2(z, x));
            if (d < 12.5 || d >= 17 || Math.abs(a) < 11 || Math.abs(Math.abs(a) - 120) < 10) return null;
            double top = 1.6 + (x < 0 ? 2.2 : 0.8) * Math.sin((d - 12.5) / 4.5 * Math.PI) + roll(x, 0, z) % 3 * 0.5;
            return y > top ? null : roll(x, y, z) < 45 ? Blocks.SPRUCE_WOOD : roll(x, y, z) < 75 ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.HAY_BLOCK;
        });
        // branches stick out of it, with feathers of light at the ends
        for (int i = 0; i < 9; i++) {
            double deg = i * 40 + 20;
            if (Math.abs(Math.abs(deg > 180 ? deg - 360 : deg) - 120) < 12) continue;
            for (int k = 0; k < 7; k++) {
                int[] p = polar(deg, 14 + k * 0.8);
                set(p[0], 2 + k, p[1], log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
                if (k == 6) set(p[0], 9, p[1], Blocks.LIGHTNING_ROD);
            }
        }
        // three eggs, one of them open with something in it
        for (int i = 0; i < 3; i++) {
            int[] p = polar(i * 28 + 152, 9.5);
            boolean open = i == 1;
            for (int y = 1; y <= (open ? 2 : 4); y++) {
                boolean hollow = open;
                pillar(p[0], p[1], y, y, y == 1 || y == 4 ? 1.2 : 1.7, (x, h, z) -> hollow && h == 2 && x == p[0] && z == p[1] ? Blocks.AIR : roll(x, h, z) < 35 ? Blocks.YELLOW_TERRACOTTA : Blocks.CALCITE);
            }
            if (open) chest(random, p[0], 2, p[1], LOOT_SKY);
        }
    }

    // ---------------------------------------------------------------- Fungal: inside a giant mushroom
    private void hollow(RandomSource random) {
        ground(16, 17, ModBlocks.FUNGAL_SOIL.get(), (x, y, z) -> {
            double d = Math.hypot(x, z);
            return d > 13.6 ? ModBlocks.FUNGAL_PLANKS.get() : roll(x, y, z) < 12 ? ModBlocks.MIRECAP.get() : roll(x, y, z) < 60 ? ModBlocks.SPORE_GRASS.get() : ModBlocks.FUNGAL_SOIL.get();
        });
        // the stem is a round wall with four doors and round windows
        paint(-16, 1, -16, 16, 11, 16, (x, y, z) -> {
            double d = Math.hypot(x, z), a = Math.toDegrees(Math.atan2(z, x)) + 360;
            if (d < 13.6 || d >= 15.4) return null;
            double door = Math.abs((a + 45) % 90 - 45) * d * Math.PI / 180, window = Math.abs(a % 90 - 45) * d * Math.PI / 180;
            if (door < 2.6 - Math.max(0, y - 3) * 0.9 && y <= 5) return Blocks.AIR;
            if (Math.hypot(window, y - 7) < 2.1) return Math.hypot(window, y - 7) < 1.1 ? Blocks.PINK_STAINED_GLASS : Blocks.MAGENTA_STAINED_GLASS;
            return ModBlocks.FUNGAL_STEM.get();
        });
        // the cap: gills below, spots above
        paint(-24, 11, -24, 24, 22, 24, (x, y, z) -> {
            double d = Math.hypot(x, z), out = Math.sqrt(d * d / (23.0 * 23) + (y - 11) * (y - 11) / (11.0 * 11));
            if (out >= 1) return null;
            if (out > 0.87) return Math.floorMod(x, 9) < 3 && Math.floorMod(z, 9) < 3 ? ModBlocks.CAP_GILLS.get() : ModBlocks.ROSECAP.get();
            if (y == 11) return d < 13.6 ? null : (int) (Math.toDegrees(Math.atan2(z, x)) + 360) % 12 < 5 ? ModBlocks.CAP_GILLS.get() : ModBlocks.ROSECAP.get();
            return Blocks.AIR;
        });
        for (int i = 0; i < 8; i++) {
            int[] p = polar(i * 45 + 22.5, 11.5);
            // young mushrooms along the wall, and lamps that hang from the cap
            if (i % 2 == 0) {
                for (int y = 1; y <= 2; y++) set(p[0], y, p[1], ModBlocks.FUNGAL_STEM.get());
                pillar(p[0], p[1], 3, 3, 1.5, (x, y, z) -> ModBlocks.GLOWCAP.get());
            }
            int[] q = polar(i * 45, 8);
            for (int y = 15; y <= 18; y++) set(q[0], y, q[1], Blocks.CHAIN);
            set(q[0], 14, q[1], ModBlocks.SPORE_LAMP.get());
        }
        chest(random, 12, 1, 3, LOOT_FUNGAL);
    }
}