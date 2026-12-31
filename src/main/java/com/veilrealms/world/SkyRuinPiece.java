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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Both places need their vent: it carries players onto the roof of the shrine and through the hatch of the ship. The origin is the ground in the middle. */
public class SkyRuinPiece extends BuiltPiece {
    public enum Kind implements StringRepresentable {
        SHRINE, SHIP;

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Height of the ship's deck. A vent lifts players 26 blocks. */
    static final int DECK = 18;

    private final Kind kind;

    public SkyRuinPiece(Kind kind, BlockPos origin, int turn) {
        super(ModWorldgen.SKY_RUIN_PIECE.get(), origin, turn, kind == Kind.SHRINE ? new BoundingBox(-11, -10, -11, 11, 16, 11) : new BoundingBox(-17, -8, -10, 17, DECK + 18, 10));
        this.kind = kind;
    }

    public SkyRuinPiece(CompoundTag tag) {
        super(ModWorldgen.SKY_RUIN_PIECE.get(), tag);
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

    @Override
    protected void build(RandomSource random) {
        if (kind == Kind.SHRINE) shrine(random);
        else ship(random);
    }

    // ---------------------------------------------------------------- the shrine
    private void shrine(RandomSource random) {
        round(0, 0, 1, 16, 10.6, (x, y, z) -> Blocks.AIR);
        round(0, 0, 0, 0, 10.6, this::masonry);
        round(0, 0, 1, 1, 8.6, (x, y, z) -> Math.abs(Math.hypot(x, z) - 3) < 0.6 ? ModBlocks.CHISELED_GALESTONE.get() : masonry(x, y, z));
        for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) if (Math.hypot(x, z) < 10.6) foundation(x, -1, z, 9, ModBlocks.GALESTONE_BRICKS.get());
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int x = (int) Math.round(Math.cos(a) * 7), z = (int) Math.round(Math.sin(a) * 7);
            boolean broken = i == 1;
            for (int y = 2; y <= (broken ? 4 : 7); y++) set(x, y, z, y == 2 || y == 7 ? ModBlocks.CHISELED_GALESTONE.get() : masonry(x, y, z));
            if (broken) set(x, 5, z, ModBlocks.GALE_LAMP.get());
        }
        paint(-9, 8, -9, 9, 9, 9, (x, y, z) -> {
            double r = Math.hypot(x, z);
            boolean gap = x > 2 && z > 2 && x < 8; // above the broken column
            return gap || (y == 8 ? r < 5.8 || r > 8.5 : r < 5 || r > 7) ? null : masonry(x, y, z);
        });
        set(0, 1, 0, ModBlocks.GALE_VENT.get());
        set(-4, 2, 4, ModBlocks.GALE_LAMP.get());
        chest(random, -5, 2, 0, LOOT_SKY);
        chest(random, 0, 9, -8, LOOT_SKY_HOARD);
        guard(ModEntities.TEMPLE_SENTINEL.get(), 4, 2, -3);
    }

    // ---------------------------------------------------------------- the ship
    /** Half the width of the hull, y counted down from the deck. */
    private static double hull(int x, int below) {
        double end = Math.abs(x) / 16.0, t = below / 7.0;
        return 5.2 * Math.sqrt(Math.max(0, 1 - (x > 0 ? end * end : end * end * end * end))) * (1 - 0.7 * t * t);
    }

    private static boolean shaft(int x, int z) {
        return Math.abs(x) <= 1 && Math.abs(z) <= 1;
    }

    private void ship(RandomSource random) {
        // the landing below, wide enough to keep trees out of the wind
        round(0, 0, 0, 0, 4.6, this::masonry);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (Math.hypot(x, z) < 4.6) foundation(x, -1, z, 7, ModBlocks.GALESTONE_BRICKS.get());
        round(0, 0, 1, DECK - 10, 4.6, (x, y, z) -> Blocks.AIR);
        // a cloud carries the hull
        paint(-16, DECK - 10, -9, 16, DECK - 4, 9, (x, y, z) -> {
            double d = Math.hypot(Math.hypot(x / 14.0, z / 7.5), (y - DECK + 7) / 3.0);
            return d < 0.8 + roll(x, y / 2, z) * 0.0025 ? roll(x, y, z) < 25 ? ModBlocks.STORM_CLOUD.get() : ModBlocks.CLOUD.get() : null;
        });
        paint(-16, DECK - 7, -6, 16, DECK + 1, 6, (x, y, z) -> {
            int below = Math.max(0, DECK - y);
            double half = hull(x, below), width = Math.abs(z);
            if (width > half) return null;
            boolean skin = width > half - 1 || Math.abs(x) >= 14 || below == 7;
            if (y == DECK + 1) return skin ? ModBlocks.GALEWOOD_LOG.get() : Blocks.AIR;
            if (skin || y == DECK || below == 4) return below == 7 || below == 5 ? ModBlocks.GALEWOOD_LOG.get() : ModBlocks.GALEWOOD_PLANKS.get();
            return below > 4 ? ModBlocks.GALEWOOD_PLANKS.get() : Blocks.AIR;
        });
        paint(-1, 1, -1, 1, DECK, 1, (x, y, z) -> Blocks.AIR);
        set(0, 0, 0, ModBlocks.GALE_VENT.get());

        for (int mast : new int[] {8, -5}) {
            fill(mast, DECK + 1, 0, mast, DECK + 16, 0, ModBlocks.GALEWOOD_LOG.get());
            paint(mast + 1, DECK + 5, -7, mast + 4, DECK + 14, 7, (x, y, z) -> {
                int up = y - DECK - 5;
                if (Math.abs(z) > 7 - up * 0.35 || roll(x, y, z) < 7) return null; // torn
                return x - mast - 1 == (int) Math.round(2.4 * Math.sin(Math.PI * up / 9)) ? up == 4 ? Blocks.LIGHT_BLUE_WOOL : Blocks.WHITE_WOOL : null;
            });
        }
        // the captain's cabin
        paint(-14, DECK + 1, -4, -9, DECK + 5, 4, (x, y, z) -> {
            if (Math.abs(z) > hull(x, 0)) return null;
            boolean wall = x == -14 || x == -9 || Math.abs(z) > hull(x, 0) - 1 || y == DECK + 5;
            if (x == -9 && z == 0 && y <= DECK + 2) return Blocks.AIR;
            return !wall ? Blocks.AIR : y == DECK + 3 && x > -14 && x < -9 ? Blocks.LIGHT_BLUE_STAINED_GLASS : ModBlocks.GALEWOOD_PLANKS.get();
        });
        set(-12, DECK + 4, 0, ModBlocks.GALE_LAMP.get());
        set(12, DECK + 2, 0, ModBlocks.GALE_LAMP.get());
        fill(12, DECK + 1, 0, 12, DECK + 1, 0, ModBlocks.GALEWOOD_LOG.get());
        set(5, DECK - 1, 0, ModBlocks.GALE_LAMP.get());
        chest(random, -12, DECK + 1, 1, LOOT_SKY_HOARD);
        chest(random, 7, DECK - 3, 0, LOOT_SKY);
        chest(random, -6, DECK - 3, 1, LOOT_SKY);
        guard(ModEntities.TEMPLE_SENTINEL.get(), 4, DECK + 1, 1);
        guard(ModEntities.STORMHAWK.get(), 0, DECK + 10, 5);
        guard(ModEntities.STORMHAWK.get(), 2, DECK + 12, -6);
    }
}
