package com.veilrealms.entity.astra;

import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What the arena is made of in each phase. Places are counted from the middle; y = 0 is where the feet are, so the floor is y = -1. */
enum Layout {
    /** Phase 2: a black floor full of stars, with obelisks at its edge. */
    DOMINION {
        @Override
        Block block(int x, int y, int z, double r, double a) {
            if (y == -1) return r > 24.6 ? Blocks.AMETHYST_BLOCK : Math.abs(r - 13) < 0.55 ? Blocks.CRYING_OBSIDIAN : hash(x, z) > 0.972 ? Blocks.SEA_LANTERN : hash(z, x) > 0.8 ? Blocks.OBSIDIAN : Blocks.BLACK_CONCRETE;
            return post(x, z, 8, 22, 0.39) ? y < 5 ? Blocks.POLISHED_BLACKSTONE_BRICKS : y == 5 ? Blocks.SEA_LANTERN : null : null;
        }
    },
    /** Phase 3: the ground itself has waves, pillars lean, and pieces of it hang in the air upside down. */
    DISTORTION {
        @Override
        Block block(int x, int y, int z, double r, double a) {
            int high = Mth.clamp((int) Math.round(1.5 * Math.sin(x * 0.33) + 1.2 * Math.cos(z * 0.29)), 0, 2);
            if (y < high) return Math.floorMod((int) Math.floor(a * 6 / Math.PI + r * 0.4), 3) == 0 ? Blocks.PURPUR_BLOCK : hash(x, z) > 0.75 ? Blocks.PURPLE_CONCRETE : hash(z, x) > 0.4 ? Blocks.END_STONE : Blocks.END_STONE_BRICKS;
            for (int i = 0; i < 6; i++) { // every pillar leans another way
                double t = i * Math.PI / 3 + 0.3, lean = y * 0.45, px = Math.cos(t) * 18 + Math.cos(t + 1.9) * lean, pz = Math.sin(t) * 18 + Math.sin(t + 1.9) * lean;
                if (y < 9 && Math.abs(x - px) < 1.1 && Math.abs(z - pz) < 1.1) return y % 4 == 3 ? Blocks.CRYING_OBSIDIAN : Blocks.PURPUR_PILLAR;
            }
            double hang = Math.hypot(x % 13 - Math.signum(x) * 6, z % 13 - Math.signum(z) * 6); // points down
            return y > 8 && hang < (y - 8) * 0.75 && r > 6 && r < 24 ? y == 12 ? Blocks.END_STONE : Blocks.PURPUR_BLOCK : null;
        }
    },
    /** Phase 4: a chart of the sky. */
    CHART {
        @Override
        Block block(int x, int y, int z, double r, double a) {
            if (y != -1) return null;
            if (r > 24.6 || Math.abs(r - 15) < 0.5) return Blocks.QUARTZ_BLOCK;
            for (int i = 0; i < 6; i++) for (int k = 1; k <= 3; k++) if (toLine(x, z, i * Math.PI / 3, (i + k) * Math.PI / 3, 11) < 0.5) return Blocks.LIGHT_BLUE_CONCRETE;
            return hash(x, z) > 0.96 ? Blocks.SEA_LANTERN : hash(z, x) > 0.7 ? Blocks.LAPIS_BLOCK : Blocks.BLUE_CONCRETE;
        }
    },
    /** Phase 5: the skin of a dying star, burst from the middle outwards. */
    SUPERNOVA {
        @Override
        Block block(int x, int y, int z, double r, double a) {
            double crack = Math.abs(Math.sin(a * 5.5 + Math.sin(r * 0.45) * 0.9));
            if (y == -1) return r < 3.4 ? Blocks.SHROOMLIGHT : crack < 0.10 + 0.5 / r ? Blocks.ORANGE_CONCRETE : crack < 0.22 ? Blocks.RED_NETHER_BRICKS : hash(x, z) > 0.6 ? Blocks.BASALT : Blocks.BLACKSTONE;
            for (int i = 0; i < 9; i++) { // spikes that point away from the middle
                double t = i * Math.PI * 2 / 9 + 0.2, far = 21 + y * 0.35, wide = 1.6 - y * 0.22;
                if (y < 7 && Math.hypot(x - Math.cos(t) * far, z - Math.sin(t) * far) < wide) return y > 4 ? Blocks.SHROOMLIGHT : Blocks.POLISHED_BASALT;
            }
            return null;
        }
    },
    /** Phase 6: the hall of her true form. */
    THRONE {
        @Override
        Block block(int x, int y, int z, double r, double a) {
            if (y == -1) {
                boolean ray = Math.abs(Math.sin(a * 4)) < 1.1 / Math.max(1, r) && r < 20;
                return r > 24.6 || Math.abs(r - 20) < 0.6 || Math.abs(r - 6) < 0.5 || ray ? Blocks.GOLD_BLOCK : (x + z & 1) == 0 ? Blocks.QUARTZ_BLOCK : Blocks.SMOOTH_QUARTZ;
            }
            if (post(x, z, 12, 22, 0.13)) return y == 0 || y == 8 ? Blocks.GOLD_BLOCK : y < 8 ? Blocks.QUARTZ_PILLAR : y == 9 ? Blocks.QUARTZ_BLOCK : null;
            return y == 9 && Math.abs(r - 22.3) < 0.8 ? Blocks.QUARTZ_BLOCK : y == 10 && Math.abs(r - 22.3) < 0.5 ? Blocks.GOLD_BLOCK : null;
        }
    },
    /** Phase 7: nothing but white. */
    PURE {
        @Override
        Block block(int x, int y, int z, double r, double a) {
            return y == -1 ? Blocks.WHITE_CONCRETE : null;
        }
    },
    /** What the Omniversal Collapse leaves. */
    EMPTY {
        @Override
        Block block(int x, int y, int z, double r, double a) {
            return y == -1 ? Blocks.BLACK_CONCRETE : null;
        }
    },
    /** The world that Genesis and Absolute Zero make: a spiral of crystal. */
    GARDEN {
        @Override
        Block block(int x, int y, int z, double r, double a) {
            double arm = Math.floorMod((int) Math.floor((a + Math.log(r + 1) * 2.4) * 8 / Math.PI), 4);
            if (y == -1) return r < 2.5 ? Blocks.SEA_LANTERN : r > 24.6 ? Blocks.PRISMARINE_BRICKS : arm == 0 ? Blocks.LIGHT_BLUE_CONCRETE : arm == 1 ? Blocks.CALCITE : Blocks.SMOOTH_QUARTZ;
            for (int i = 1; i < 9; i++) { // crystals where a sunflower would have its seeds
                double t = i * 2.39996, far = 7.4 * Math.sqrt(i);
                double d = Math.hypot(x - Math.cos(t) * far, z - Math.sin(t) * far);
                int high = 3 + i % 3 * 2;
                if (y < high && d < 1.45 - 1.2 * y / high) return y == 0 ? Blocks.SEA_LANTERN : Blocks.AMETHYST_BLOCK;
            }
            return null;
        }
    };

    /** From here to here above the feet everything is laid out anew. */
    static final int TOP = 13;

    @Nullable
    abstract Block block(int x, int y, int z, double r, double a);

    /** How bright it is here, whatever the time of day. */
    private int glow() {
        return switch (this) {
            case DOMINION, SUPERNOVA -> 9;
            case DISTORTION, EMPTY -> 11;
            default -> 15;
        };
    }

    final BlockState at(int x, int y, int z) {
        Block block = block(x, Math.max(y, -1), z, Math.sqrt(x * x + z * z), Math.atan2(z, x));
        if (block == null && y == 3 && x % 5 == 0 && z % 5 == 0) return Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, glow());
        return (block == null ? Blocks.AIR : block).defaultBlockState();
    }

    private static double hash(int x, int z) {
        long n = x * 73428767L ^ z * 912931L;
        n = (n ^ n >>> 13) * 1274126177L;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535.0;
    }

    /** One of these many posts of two by two at this distance. */
    private static boolean post(int x, int z, int count, double far, double turn) {
        for (int i = 0; i < count; i++) {
            double t = i * 2 * Math.PI / count + turn;
            if (Math.abs(x - Math.cos(t) * far) < 1.01 && Math.abs(z - Math.sin(t) * far) < 1.01) return true;
        }
        return false;
    }

    private static double toLine(double x, double z, double a, double b, double r) {
        double ax = Math.cos(a) * r, az = Math.sin(a) * r, bx = Math.cos(b) * r - ax, bz = Math.sin(b) * r - az;
        double t = Mth.clamp(((x - ax) * bx + (z - az) * bz) / Math.max(1, bx * bx + bz * bz), 0, 1);
        return Math.hypot(x - ax - bx * t, z - az - bz * t);
    }
}