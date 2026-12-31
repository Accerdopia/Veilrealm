package com.veilrealms.world;

import com.veilrealms.entity.Traveler;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Where the traveler of a world is stranded: a shelter on the side of local -x, and open ground on the other side, where
 * the traveler stands and where the enemies will come. Every world has a shelter of its own.
 */
public class CampPiece extends SitePiece {
    private static final int REACH = 20, DEEP = 10, HIGH = 19, RADIUS = 12;
    /** Where the traveler stands. */
    private static final int X = 3;
    private final TrialWorld world;

    public CampPiece(TrialWorld world, BlockPos origin, int turn) {
        super(ModWorldgen.CAMP_PIECE.get(), origin, turn, REACH, DEEP, HIGH);
        this.world = world;
    }

    public CampPiece(CompoundTag tag) {
        super(ModWorldgen.CAMP_PIECE.get(), tag, REACH, DEEP);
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
            case OVERWORLD -> hut(random);
            case NETHER -> dugout(random);
            case END -> dome(random);
            case MOONLIT -> rest(random);
            case FROZEN -> igloo(random);
            case SKY -> airship(random);
            case FUNGAL -> tents(random);
        }
        BlockPos p = at(X, 1, 0);
        if (!part.isInside(X, 1, 0)) return;
        Traveler traveler = ModEntities.TRAVELER.get().create(level.getLevel());
        if (traveler == null) return;
        traveler.of(world).setPersistenceRequired();
        traveler.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, -90 + 90 * turn, 0);
        traveler.setYBodyRot(traveler.getYRot());
        traveler.setYHeadRot(traveler.getYRot());
        level.addFreshEntity(traveler);
    }

    private static BlockState stairs(Block block, Direction facing) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing);
    }

    private void barrel(int x, int y, int z) {
        set(x, y, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
    }

    // ---------------------------------------------------------------- Overworld: a hut with a herb garden
    private void hut(RandomSource random) {
        ground(RADIUS, 12, Blocks.DIRT, (x, y, z) -> Math.abs(z - Math.round(Math.sin(x * 0.5) * 0.8)) <= 1 && x > -4 ? roll(x, y, z) < 60 ? Blocks.DIRT_PATH : Blocks.GRAVEL : roll(x, y, z) < 85 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK);
        // walls: stone below, planks above, trunks at the corners
        paint(-10, 0, -4, -4, 4, 4, (x, y, z) -> {
            boolean side = x == -10 || x == -4, end = Math.abs(z) == 4;
            if (y == 0) return Blocks.SPRUCE_PLANKS;
            if (!side && !end) return Blocks.AIR;
            if (side && end) return Blocks.OAK_LOG;
            if (x == -4 && z == 0 && y <= 2) return Blocks.AIR;
            if (y >= 2 && y <= 3 && (x == -4 && Math.abs(z) == 2 || end && (x == -8 || x == -6))) return Blocks.GLASS_PANE;
            return y == 1 ? roll(x, y, z) < 40 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE : Blocks.STRIPPED_OAK_WOOD;
        });
        // a steep roof that hangs over on every side
        for (int k = 0; k <= 5; k++) for (int x = -11; x <= -3; x++) {
            int y = 4 + k;
            if (k < 5) {
                set(x, y, -5 + k, stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
                set(x, y, 5 - k, stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH));
                if (x == -10 || x == -4) paint(x, y, -4 + k, x, y, 4 - k, (a, b, c) -> Blocks.STRIPPED_OAK_WOOD);
            } else set(x, y, 0, Blocks.DARK_OAK_SLAB);
        }
        for (int y = 1; y <= 10; y++) set(-9, y, 2, Blocks.COBBLESTONE); // the chimney
        set(-9, 11, 2, Blocks.COBBLESTONE_WALL);
        // inside
        set(-9, 1, 1, Blocks.SMOKER);
        set(-9, 1, -3, Blocks.BREWING_STAND);
        set(-8, 1, -3, Blocks.BOOKSHELF);
        chest(random, -9, 1, -1, LOOT_COMMON);
        set(-7, 4, 0, hanging(Blocks.LANTERN));
        set(-3, 3, 3, hanging(Blocks.LANTERN));
        // beds of herbs behind low fences
        for (int side = -1; side <= 1; side += 2) for (int x = -1; x <= 7; x++) for (int w = 5; w <= 8; w++) {
            int z = side * w;
            boolean edge = x == -1 || x == 7 || w == 8;
            if (edge) set(x, 1, z, Blocks.SPRUCE_FENCE);
            else {
                set(x, 0, z, Blocks.GRASS_BLOCK);
                int r = roll(x, 1, z);
                set(x, 1, z, side > 0 ? r < 30 ? Blocks.ALLIUM : r < 60 ? Blocks.OXEYE_DAISY : r < 80 ? Blocks.CORNFLOWER : Blocks.FERN : r < 35 ? Blocks.POPPY : r < 70 ? Blocks.AZURE_BLUET : Blocks.LILY_OF_THE_VALLEY);
            }
        }
        set(-2, 1, -3, Blocks.COMPOSTER);
        barrel(-2, 1, 4);
        set(9, 1, 3, Blocks.OAK_FENCE);
        set(9, 2, 3, Blocks.OAK_FENCE);
        set(9, 3, 3, Blocks.LANTERN);
    }

    // ---------------------------------------------------------------- Nether: the mouth of a mine that came down
    private void dugout(RandomSource random) {
        Paint rubble = (x, y, z) -> roll(x, y, z) < 12 ? Blocks.NETHER_GOLD_ORE : roll(x, y, z) < 20 ? Blocks.NETHER_QUARTZ_ORE : roll(x, y, z) < 45 ? Blocks.BLACKSTONE : Blocks.NETHERRACK;
        ground(RADIUS, 11, Blocks.NETHERRACK, (x, y, z) -> z == 0 && x < 8 ? Blocks.CRIMSON_PLANKS : roll(x, y, z) < 40 ? Blocks.GRAVEL : roll(x, y, z) < 75 ? Blocks.NETHERRACK : Blocks.BLACKSTONE);
        // the hill it goes into
        paint(-14, 1, -9, -4, 9, 9, (x, y, z) -> {
            double d = Math.pow((x + 10) / 6.5, 2) + Math.pow(z / 8.5, 2) + Math.pow(y / 8.5, 2);
            if (d >= 1 + roll(x, y, z) % 10 * 0.012) return null;
            if (Math.abs(z) <= 1 && y <= 3 && x > -11) return x < -8 && roll(x, y, z) < 55 ? rubble.at(x, y, z) : Blocks.AIR;
            return rubble.at(x, y, z);
        });
        // frames of crimson stems, outside as well; the last one leans
        for (int x : new int[] {-8, -5, -2}) for (int z : new int[] {-2, 2}) {
            for (int y = 1; y <= 3; y++) set(x, y, z, log(Blocks.STRIPPED_CRIMSON_STEM, Direction.Axis.Y));
            for (int w = -2; w <= 2; w++) set(x, 4, w, log(Blocks.STRIPPED_CRIMSON_STEM, Direction.Axis.Z));
            set(x, 3, 0, hanging(Blocks.SOUL_LANTERN));
        }
        for (int x = -7; x <= 7; x++) if (x != X && roll(x, 1, 0) < 85) set(x, 1, 0, Blocks.RAIL.defaultBlockState().setValue(net.minecraft.world.level.block.RailBlock.SHAPE, net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST));
        // a low wall in a half circle, with gaps, against whatever comes
        for (int k = 0; k < 40; k++) {
            int[] p = polar(k * 9 / 2.0 - 88, 9);
            if (k % 8 > 4) continue;
            set(p[0], 1, p[1], Blocks.POLISHED_BLACKSTONE_BRICKS);
            if (k % 8 != 0) set(p[0], 2, p[1], Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        }
        // what was saved from the mine
        barrel(-1, 1, 5);
        barrel(0, 1, 5);
        barrel(0, 2, 5);
        set(-2, 1, -5, Blocks.RAW_GOLD_BLOCK);
        set(-3, 1, -5, Blocks.ANCIENT_DEBRIS);
        set(-2, 2, -5, Blocks.GILDED_BLACKSTONE);
        set(1, 1, -5, Blocks.ANVIL);
        set(4, 1, 5, Blocks.SOUL_CAMPFIRE);
        chest(random, -1, 1, -6, LOOT_COMMON);
    }

    // ---------------------------------------------------------------- End: half of a dome of glass
    private void dome(RandomSource random) {
        ground(RADIUS, 16, Blocks.END_STONE, (x, y, z) -> {
            double d = Math.hypot(x + 3, z);
            return d < 8.5 && d > 7.4 ? Blocks.PURPUR_PILLAR : d <= 7.4 ? ((x + 40) / 2 + (z + 40) / 2) % 2 == 0 ? Blocks.PURPUR_BLOCK : Blocks.END_STONE_BRICKS : roll(x, y, z) < 70 ? Blocks.END_STONE : Blocks.END_STONE_BRICKS;
        });
        paint(-12, 1, -9, 6, 9, 9, (x, y, z) -> {
            double d = Math.sqrt((x + 3) * (x + 3) + z * z + y * y * 0.95);
            if (d < 7.5 || d >= 8.5) return null;
            double a = Math.toDegrees(Math.atan2(z, x + 3));
            if (Math.abs(a) < 62 - y * 4 + roll(x, y, z) % 12) return null; // this side has come down
            boolean rib = Math.floorMod((int) Math.round(a), 45) < 7 || Math.floorMod((int) Math.round(a), 45) > 39 || y == 1;
            return rib ? Blocks.PURPUR_BLOCK : roll(x, y, z) < 15 ? null : roll(x, y, z) < 55 ? Blocks.PURPLE_STAINED_GLASS : Blocks.MAGENTA_STAINED_GLASS;
        });
        // shards on the ground
        for (int i = 0; i < 9; i++) {
            int[] p = polar(i * 17 - 70, 8 + i % 3);
            if (Math.abs(p[1]) > 1) set(p[0], 1, p[1], i % 3 == 0 ? Blocks.PURPUR_SLAB : i % 3 == 1 ? Blocks.PURPLE_STAINED_GLASS_PANE : Blocks.PURPUR_BLOCK);
        }
        // the telescope: a tripod, and a tube that points at the sky
        for (int y = 1; y <= 2; y++) set(-5, y, 0, Blocks.OBSIDIAN);
        for (int k = 0; k < 5; k++) {
            set(-6 + k, 3 + k, 0, k == 4 ? Blocks.TINTED_GLASS : Blocks.COPPER_BLOCK);
            set(-5 + k, 3 + k, 0, k == 4 ? Blocks.TINTED_GLASS : Blocks.CUT_COPPER);
        }
        set(-7, 3, 0, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(net.minecraft.world.level.block.LightningRodBlock.FACING, Direction.WEST));
        // charts and books
        for (int z = -4; z <= 4; z++) if (Math.abs(z) > 1) for (int y = 1; y <= 2; y++) set(-9, y, z, roll(-9, y, z) < 75 ? Blocks.BOOKSHELF : Blocks.CHISELED_BOOKSHELF);
        set(-4, 1, 4, Blocks.CARTOGRAPHY_TABLE);
        set(-3, 1, 4, Blocks.LECTERN);
        for (int[] c : new int[][] {{-6, -5}, {-6, 5}, {0, -6}, {0, 6}}) {
            set(c[0], 1, c[1], Blocks.PURPUR_PILLAR);
            set(c[0], 2, c[1], Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
        }
        chest(random, -8, 1, 0, LOOT_LIBRARY);
    }

    // ---------------------------------------------------------------- Moonlit: a place to rest beside the way
    private void rest(RandomSource random) {
        Paint path = (x, y, z) -> roll(x, y, z) < 60 ? ModBlocks.MOONSTONE_BRICKS.get() : roll(x, y, z) < 85 ? ModBlocks.CRACKED_MOONSTONE_BRICKS.get() : ModBlocks.LUNAR_GRASS.get();
        ground(RADIUS, 13, ModBlocks.LUNAR_DIRT.get(), (x, y, z) -> Math.abs(z) <= 1 && x > -2 ? path.at(x, y, z) : ModBlocks.LUNAR_GRASS.get());
        // a platform with steps, and a roof in two tiers on silver trunks
        paint(-10, 1, -5, -1, 1, 5, (x, y, z) -> x == -1 ? null : ModBlocks.SILVERWOOD_PLANKS.get());
        for (int z = -2; z <= 2; z++) set(-1, 1, z, stairs(ModBlocks.MOONSTONE_BRICK_STAIRS.get(), Direction.WEST));
        for (int x : new int[] {-10, -2}) for (int z : new int[] {-5, 5}) for (int y = 1; y <= 5; y++) set(x, y, z, log(ModBlocks.SILVERWOOD_LOG.get(), Direction.Axis.Y));
        for (int tier = 0; tier < 2; tier++) {
            int big = tier == 0 ? 7 : 4, base = tier == 0 ? 6 : 9;
            for (int k = 0; k < (tier == 0 ? 3 : 4); k++) {
                int r = big - k, y = base + k;
                paint(-6 - r, y, -r, -6 + r, y, r, (x, h, z) -> {
                    int far = Math.max(Math.abs(x + 6), Math.abs(z));
                    return far == r ? far >= big ? Blocks.DARK_PRISMARINE_SLAB : Blocks.DARK_PRISMARINE : far < r && r > 1 && h == base ? ModBlocks.SILVERWOOD_PLANKS.get() : null;
                });
            }
        }
        set(-6, 13, 0, ModBlocks.MOON_LAMP.get());
        for (int x : new int[] {-13, 1}) for (int z : new int[] {-7, 7}) { set(x, 7, z, ModBlocks.MOONSTONE_BRICK_WALL.get()); if (x == 1) set(x, 6, z, hanging(Blocks.LANTERN)); }
        // the small shrine inside: a moon of lamps on a stone, offerings before it
        paint(-9, 2, -1, -9, 2, 1, (x, y, z) -> ModBlocks.CHISELED_MOONSTONE.get());
        set(-9, 3, 0, ModBlocks.MOON_LAMP.get());
        set(-9, 3, -1, Blocks.WHITE_CANDLE);
        set(-9, 3, 1, Blocks.WHITE_CANDLE);
        chest(random, -8, 2, -4, LOOT_COMMON);
        set(-5, 2, 4, Blocks.BLUE_CARPET);
        set(-4, 2, 4, Blocks.BLUE_CARPET);
        // posts along the way; their lamps are gone
        for (int x : new int[] {2, 6, 10}) for (int z : new int[] {-3, 3}) {
            for (int y = 1; y <= 3; y++) set(x, y, z, ModBlocks.MOONSTONE_BRICK_WALL.get());
            if (x == 6 && z == 3) set(x, 4, z, ModBlocks.MOON_LAMP.get());
        }
        for (int i = 0; i < 14; i++) {
            int[] p = polar(i * 25.7, 8.5 + i % 3);
            if (p[0] > 0 && Math.abs(p[1]) > 4) set(p[0], 1, p[1], ModBlocks.NIGHTBLOOM.get());
        }
    }

    // ---------------------------------------------------------------- Frozen: a house of snow and a broken sled
    private void igloo(RandomSource random) {
        ground(RADIUS, 12, ModBlocks.RIMESTONE.get(), (x, y, z) -> roll(x, y, z) < 80 ? Blocks.SNOW_BLOCK : Blocks.PACKED_ICE);
        paint(-13, 1, -6, 0, 7, 6, (x, y, z) -> {
            double d = Math.sqrt(Math.pow(x + 7, 2) + z * z + Math.pow(y * 1.05, 2));
            boolean tunnel = x > -4 && x <= -1 && Math.abs(z) <= 2 && y <= 3;
            if (Math.abs(z) <= 0 && y <= 2 && x > -4 && x <= -1) return Blocks.AIR;
            if (d < 4.6) return Blocks.AIR;
            if (d < 5.7) return Math.abs(z) <= 0 && y <= 2 && x > -4 ? Blocks.AIR : (y * 5 + Math.round(Math.toDegrees(Math.atan2(z, x + 7)) / 12)) % 4 == 0 ? Blocks.POLISHED_DIORITE : Blocks.SNOW_BLOCK;
            return tunnel && Math.hypot(z, y - 0.5) < 2.4 ? Blocks.SNOW_BLOCK : null;
        });
        // inside: furs, a fire that went out
        paint(-10, 0, -3, -5, 0, 3, (x, y, z) -> Math.hypot(x + 7, z) < 4 ? Blocks.SPRUCE_PLANKS : null);
        for (int[] c : new int[][] {{-9, -2}, {-8, -2}, {-9, 2}, {-8, 2}}) set(c[0], 1, c[1], c[1] < 0 ? Blocks.BROWN_CARPET : Blocks.WHITE_CARPET);
        set(-7, 1, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        set(-10, 2, 0, ModBlocks.FROST_LAMP.get());
        chest(random, -10, 1, 0, LOOT_FROZEN);
        // the sled, one runner in the air
        for (int x = 0; x <= 6; x++) for (int z = 5; z <= 7; z++) {
            int y = x > 4 ? 2 : 1;
            set(x, y, z, z == 6 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
        }
        barrel(1, 2, 6);
        set(2, 2, 6, Blocks.HAY_BLOCK);
        set(3, 2, 6, Blocks.RED_WOOL);
        set(7, 3, 5, Blocks.SPRUCE_FENCE);
        set(7, 3, 7, Blocks.SPRUCE_FENCE);
        // a flag, so that somebody would find this place
        for (int y = 1; y <= 9; y++) set(5, y, -6, Blocks.SPRUCE_FENCE);
        paint(6, 7, -6, 9, 9, -6, (x, y, z) -> x == 9 && y == 8 ? null : y == 8 ? Blocks.WHITE_WOOL : Blocks.RED_WOOL);
        // blocks of ice and drifts
        for (int[] c : new int[][] {{8, 4, 2}, {9, 5, 3}, {1, -8, 2}, {-2, -8, 3}, {-3, 8, 2}}) for (int y = 1; y <= c[2]; y++) set(c[0], y, c[1], y == c[2] ? Blocks.BLUE_ICE : Blocks.PACKED_ICE);
        set(8, 1, -4, ModBlocks.FROST_LAMP.get());
    }

    // ---------------------------------------------------------------- Sky: a small airship that came down hard
    private void airship(RandomSource random) {
        ground(RADIUS, 6, ModBlocks.GALESTONE.get(), (x, y, z) -> x < 1 && Math.abs(z) < 3 + roll(x, y, z) % 2 ? Blocks.COARSE_DIRT : ModBlocks.SKY_GRASS.get());
        // the hull lies across, its bow to local -z, sunk into the ground a little and with a hole in its side
        paint(-9, 0, -9, -1, 4, 8, (x, y, z) -> {
            double half = 3.4 * Math.sqrt(Math.max(0, 1 - Math.pow(Math.max(0, -z - 1) / 8.5, 2))) - (y < 2 ? (2 - y) * 0.7 : 0), d = Math.abs(x + 5);
            if (z > 7 || d > half || half <= 0) return null;
            boolean shell = d > half - 1 || y == 0 || z == 7 || z <= -8;
            if (shell && x > -5 && z >= -1 && z <= 2 && y >= 1 && y <= 3 && Math.hypot(z - 0.5, y - 1.5) < 2.2) return Blocks.AIR;
            if (shell) return y == 4 ? Blocks.STRIPPED_SPRUCE_WOOD : roll(x, y, z) < 12 ? Blocks.SPRUCE_WOOD : (y & 1) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS;
            return Blocks.AIR;
        });
        paint(-7, 1, 4, -3, 4, 6, (x, y, z) -> y == 4 ? Blocks.SPRUCE_PLANKS : z == 4 && y < 3 && Math.abs(x + 5) == 2 ? Blocks.SPRUCE_FENCE : null); // the stern deck
        set(-5, 5, 6, Blocks.SPRUCE_FENCE);
        set(-5, 6, 6, Blocks.LANTERN);
        // the balloon still holds, leaning to one side
        paint(-13, 7, -12, 2, 18, 11, (x, y, z) -> {
            double cx = -5.5 - (y - 12) * 0.25, d = Math.pow((x - cx) / 5.2, 2) + Math.pow((y - 13) / 4.6, 2) + Math.pow(z / 9.6, 2);
            if (d >= 1) return null;
            if (d < 0.68) return Blocks.AIR;
            if (x > cx + 1 && y > 12 && Math.hypot(z - 3, y - 14) < 2.4 - roll(x, y, z) % 10 * 0.08) return Blocks.AIR; // torn
            return Math.floorMod(z + 40, 6) < 3 ? Blocks.ORANGE_WOOL : Blocks.WHITE_WOOL;
        });
        for (int z : new int[] {-5, 0, 5}) for (int x : new int[] {-7, -3}) for (int y = 4; y <= 9; y++) {
            if (z == 0 && x == -3 && y < 5) continue;
            set(x, y, z, Blocks.CHAIN);
        }
        // cargo that fell out
        barrel(1, 1, -5);
        barrel(2, 1, -6);
        set(1, 2, -5, Blocks.HAY_BLOCK);
        set(5, 1, 6, Blocks.WHITE_WOOL);
        set(6, 1, 6, Blocks.ORANGE_WOOL);
        set(6, 1, 7, Blocks.ORANGE_WOOL);
        set(8, 1, -4, Blocks.CRAFTING_TABLE);
        for (int i = 0; i < 4; i++) set(1 + i, 1, 7 - i % 2, log(ModBlocks.GALEWOOD_LOG.get(), Direction.Axis.X));
        set(7, 1, 3, Blocks.OAK_FENCE);
        set(7, 2, 3, ModBlocks.GALE_LAMP.get());
        chest(random, -5, 1, -5, LOOT_SKY);
    }

    // ---------------------------------------------------------------- Fungal: two tents around a pot
    private void tents(RandomSource random) {
        ground(RADIUS, 11, ModBlocks.FUNGAL_SOIL.get(), (x, y, z) -> Math.hypot(x, z) < 4 ? roll(x, y, z) < 60 ? ModBlocks.FUNGAL_SOIL.get() : Blocks.PODZOL : ModBlocks.SPORE_GRASS.get());
        tent(-7, -5, 4, Blocks.MAGENTA_WOOL, Blocks.PINK_WOOL);
        tent(-6, 5, 3, Blocks.CYAN_WOOL, Blocks.LIGHT_BLUE_WOOL);
        chest(random, -9, 1, -5, LOOT_FUNGAL);
        set(-8, 1, 5, Blocks.WHITE_CARPET);
        // a pot over the fire, logs to sit on
        set(-2, 0, 0, Blocks.NETHERRACK);
        set(-2, 1, 0, Blocks.CAMPFIRE);
        for (int z : new int[] {-2, 2}) for (int y = 1; y <= 3; y++) set(-2, y, z, Blocks.OAK_FENCE);
        for (int z = -2; z <= 2; z++) set(-2, 4, z, log(ModBlocks.FUNGAL_STEM.get(), Direction.Axis.Z));
        set(-2, 3, 0, Blocks.CHAIN);
        for (int k = -1; k <= 1; k++) {
            set(1, 1, 5 + k / 2, k == 0 ? log(ModBlocks.FUNGAL_STEM.get(), Direction.Axis.X) : Blocks.AIR.defaultBlockState());
            set(-2 + k, 1, -5, log(ModBlocks.FUNGAL_STEM.get(), Direction.Axis.X));
            set(-2 + k, 1, 5, log(ModBlocks.FUNGAL_STEM.get(), Direction.Axis.X));
        }
        // a rack where mushrooms dry
        for (int x : new int[] {3, 8}) for (int y = 1; y <= 4; y++) set(x, y, -7, Blocks.OAK_FENCE);
        for (int x = 3; x <= 8; x++) {
            set(x, 5, -7, ModBlocks.FUNGAL_PLANKS.get());
            if (x > 3 && x < 8) {
                set(x, 4, -7, Blocks.CHAIN);
                set(x, 3, -7, x % 2 == 0 ? ModBlocks.ROSECAP.get() : ModBlocks.GLOWCAP.get());
            }
        }
        // the harvest
        for (int[] c : new int[][] {{5, 6}, {6, 7}, {7, 5}, {4, 8}, {8, 7}}) set(c[0], 1, c[1], (c[0] & 1) == 0 ? ModBlocks.GLOWSHROOM.get() : ModBlocks.BELLBLOOM.get());
        barrel(2, 1, 7);
        barrel(3, 1, 7);
        set(9, 1, 2, ModBlocks.FUNGAL_STEM.get());
        set(9, 2, 2, ModBlocks.SPORE_LAMP.get());
    }

    /** A tent like an A, open towards local +x. */
    private void tent(int cx, int cz, int high, Block cloth, Block trim) {
        for (int x = cx - 3; x <= cx + 3; x++) for (int k = 0; k <= high; k++) {
            Block block = x == cx + 3 || k == high ? trim : cloth;
            set(x, 1 + k, cz - high + k, block);
            set(x, 1 + k, cz + high - k, block);
            if (x == cx - 3) for (int z = cz - high + k + 1; z < cz + high - k; z++) set(x, 1 + k, z, cloth);
            else for (int z = cz - high + k + 1; z < cz + high - k; z++) set(x, 1 + k, z, Blocks.AIR);
        }
        set(cx, high - 1, cz, hanging(Blocks.LANTERN));
        set(cx, high, cz, Blocks.CHAIN);
    }
}