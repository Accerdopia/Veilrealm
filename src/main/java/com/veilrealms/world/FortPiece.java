package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The fortress in front of a boss's arena. Local +x leads out of it: the arena begins at x = -GAP, the great gate stands
 * at x = LONG, and a road goes on from there to the land outside. The floor is at y = 0. Whoever wants to wake the boss
 * has to find the three wards in here and beat their keepers.
 */
public class FortPiece extends BuiltPiece {
    enum Land { FROZEN, SKY, FUNGAL }

    /** Every boss has a building of their own. */
    public enum Theme {
        FROZEN_CANOPY(Land.FROZEN, TreetopPlan::new), RIME_SANCTUM(Land.FROZEN, IceTowerPlan::new), YETI_HOLLOW(Land.FROZEN, MountainPlan::new), BLOODFROST_GRAVES(Land.FROZEN, CryptPlan::new),
        TEMPEST_COVEN(Land.SKY, IsletPlan::new), INFERNO_CRATER(Land.SKY, VolcanoPlan::new), STORM_ROOST(Land.SKY, PyramidPlan::new), FALLEN_CATHEDRAL(Land.SKY, ChurchPlan::new),
        PHANTOM_THEATRE(Land.FUNGAL, CircusPlan::new), ABYSSAL_MIRE(Land.FUNGAL, WreckPlan::new), SERPENT_SANCTUM(Land.FUNGAL, SerpentPlan::new), FORSAKEN_CITADEL(Land.FUNGAL, CastlePlan::new);

        final Land land;
        private final Function<FortPiece, FortPlan> plan;

        Theme(Land land, Function<FortPiece, FortPlan> plan) {
            this.land = land;
            this.plan = plan;
        }
    }
    /** What a fortress is made of, and who lives in it. */
    record Look(Block wall, Block worn, Block trim, Block pillar, Block floor, Block tile, Block roof, Block light, Block glass, Block fence, Block fire,
                        EntityType<? extends Mob> grunt, EntityType<? extends Mob> shooter, EntityType<? extends Mob> keeper) {}

    static final int LONG = 58, HALF = 28, APRON = 14, GAP = 4, HIGH = 36, DEEP = 26, TOP = 46;
    /** The arena stands this far to the side of its chunk, because nothing may reach further than seven chunks from there. */
    static final int ASIDE = 30;

    final Theme theme;
    private Look look;
    /** 1 or -1: which way the road turns first. */
    final int side;
    private FortPlan plan;

    public FortPiece(Theme theme, BlockPos origin, int turn) {
        super(ModWorldgen.FORT_PIECE.get(), origin, turn, new BoundingBox(-GAP, -DEEP, -HALF - APRON, LONG + APRON, TOP, HALF + APRON));
        this.theme = theme;
        this.side = side();
    }

    public FortPiece(CompoundTag tag) {
        super(ModWorldgen.FORT_PIECE.get(), tag);
        this.theme = Theme.valueOf(tag.getString("Theme"));
        this.side = side();
    }

    private int side() {
        return roll(0, 0, 0) < 50 ? 1 : -1;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Theme", theme.name());
    }

    // ---------------------------------------------------------------- where it may stand
    interface Ground {
        /** Height of the ground, or Integer.MIN_VALUE where there is none. */
        int at(int x, int z);
    }

    /** How far the land outside of the gate lies above or below the floor; more than APRON if nobody could walk up to it. */
    private static int gateStep(Ground ground, BlockPos arena, int turn, int radius, int floor, int lowest) {
        int step = 0;
        for (int out = 2; out <= APRON + 2; out += 4) for (int z = -2; z <= 2; z += 2) {
            BlockPos p = toWorld(arena, turn, radius + GAP + LONG + out, 0, z);
            int y = ground.at(p.getX(), p.getZ());
            if (y == Integer.MIN_VALUE || y < lowest) return Integer.MAX_VALUE;
            if (out >= APRON - 2) step = Math.max(step, Math.abs(y - floor));
        }
        return step;
    }

    /** No hill that would bury it, and no hole deeper than its foundations. */
    private static boolean fits(Ground ground, BlockPos arena, int turn, int radius, int floor, boolean needsLand) {
        for (int x = 4; x < LONG; x += 10) for (int z = -24; z <= 24; z += 12) {
            BlockPos p = toWorld(arena, turn, radius + GAP + x, 0, z);
            int y = ground.at(p.getX(), p.getZ());
            if (y == Integer.MIN_VALUE) continue;
            if (y - floor > HIGH - 8 || needsLand && floor - y > DEEP - 4) return false;
        }
        return true;
    }

    /** The middle of an arena at the height of the land around it, and where its fortress lies. */
    record Site(BlockPos arena, int turn) {}

    /**
     * Tries all four directions and takes the one where the road ends closest to the height of the land.
     * @param floor height of the arena at this place, or Integer.MIN_VALUE if it cannot stand there
     */
    @javax.annotation.Nullable
    static Site site(BlockPos chunk, int radius, Ground ground, java.util.function.ToIntFunction<BlockPos> floor, int lowest, boolean needsLand) {
        Site best = null;
        int least = APRON - 1;
        for (int turn = 0; turn < 4; turn++) {
            BlockPos arena = toWorld(chunk, turn, -ASIDE, 0, 0);
            int y = floor.applyAsInt(arena);
            if (y == Integer.MIN_VALUE) continue;
            int step = gateStep(ground, arena, turn, radius, y, lowest);
            if (step >= least || !fits(ground, arena, turn, radius, y, needsLand)) continue;
            least = step;
            best = new Site(arena.atY(y), turn);
        }
        return best;
    }

    static FortPiece of(Theme theme, BlockPos arena, int turn, int radius) {
        return new FortPiece(theme, toWorld(arena, turn, radius + GAP, 0, 0), turn);
    }

    // ---------------------------------------------------------------- looks
    Look look() {
        if (look == null) look = switch (theme) {
            case FROZEN_CANOPY -> new Look(ModBlocks.FROSTPINE_LOG.get(), Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS, ModBlocks.FROSTPINE_LOG.get(), Blocks.SNOW_BLOCK, Blocks.SPRUCE_PLANKS, ModBlocks.FROSTPINE_PLANKS.get(),
                    ModBlocks.FROST_LAMP.get(), Blocks.BLUE_ICE, ModBlocks.RIMESTONE_BRICK_WALL.get(), Blocks.CAMPFIRE, ModEntities.RIMEBOUND.get(), EntityType.STRAY, ModEntities.FROST_GIANT.get());
            case RIME_SANCTUM -> new Look(ModBlocks.RIMESTONE_BRICKS.get(), ModBlocks.CRACKED_RIMESTONE_BRICKS.get(), ModBlocks.CHISELED_RIMESTONE.get(), Blocks.PACKED_ICE, ModBlocks.RIMESTONE_BRICKS.get(), Blocks.POLISHED_DIORITE, Blocks.BLUE_ICE,
                    ModBlocks.FROST_LAMP.get(), Blocks.LIGHT_BLUE_STAINED_GLASS, ModBlocks.RIMESTONE_BRICK_WALL.get(), Blocks.SOUL_CAMPFIRE, ModEntities.RIMEBOUND.get(), ModEntities.FROST_WRAITH.get(), ModEntities.FROST_GIANT.get());
            case YETI_HOLLOW -> new Look(Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_LOG, Blocks.BONE_BLOCK, Blocks.BONE_BLOCK, Blocks.SNOW_BLOCK, Blocks.COBBLED_DEEPSLATE, Blocks.SPRUCE_PLANKS,
                    ModBlocks.FROST_LAMP.get(), Blocks.PACKED_ICE, Blocks.COBBLED_DEEPSLATE_WALL, Blocks.CAMPFIRE, ModEntities.RIMEBOUND.get(), EntityType.STRAY, ModEntities.FROST_GIANT.get());
            case BLOODFROST_GRAVES -> new Look(Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.CHISELED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES,
                    ModBlocks.FROST_LAMP.get(), Blocks.RED_STAINED_GLASS, Blocks.DEEPSLATE_BRICK_WALL, Blocks.SOUL_CAMPFIRE, EntityType.WITHER_SKELETON, ModEntities.FROST_WRAITH.get(), ModEntities.RIMEBOUND.get());
            case TEMPEST_COVEN -> new Look(Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, ModBlocks.GALESTONE_BRICKS.get(), Blocks.DARK_OAK_LOG, Blocks.PACKED_MUD, Blocks.DARK_OAK_PLANKS, Blocks.WARPED_PLANKS,
                    Blocks.SHROOMLIGHT, Blocks.PURPLE_STAINED_GLASS, ModBlocks.GALESTONE_BRICK_WALL.get(), Blocks.SOUL_CAMPFIRE, EntityType.VINDICATOR, EntityType.WITCH, ModEntities.TEMPLE_SENTINEL.get());
            case INFERNO_CRATER -> new Look(Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.GILDED_BLACKSTONE, Blocks.POLISHED_BASALT, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.RED_NETHER_BRICKS,
                    Blocks.SHROOMLIGHT, Blocks.ORANGE_STAINED_GLASS, Blocks.NETHER_BRICK_WALL, Blocks.CAMPFIRE, EntityType.WITHER_SKELETON, EntityType.BLAZE, ModEntities.TEMPLE_SENTINEL.get());
            case STORM_ROOST -> new Look(Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.WAXED_OXIDIZED_CUT_COPPER, Blocks.POLISHED_BASALT, Blocks.SMOOTH_BASALT, Blocks.DEEPSLATE_TILES, Blocks.WAXED_OXIDIZED_COPPER,
                    ModBlocks.GALE_LAMP.get(), ModBlocks.STORMGLASS.get(), Blocks.DEEPSLATE_TILE_WALL, Blocks.SOUL_CAMPFIRE, ModEntities.GRAVEBOUND_KNIGHT.get(), ModEntities.ZEPHYR.get(), ModEntities.TEMPLE_SENTINEL.get());
            case FALLEN_CATHEDRAL -> new Look(ModBlocks.GALESTONE_BRICKS.get(), ModBlocks.CRACKED_GALESTONE_BRICKS.get(), Blocks.CHISELED_QUARTZ_BLOCK, Blocks.QUARTZ_PILLAR, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CALCITE, Blocks.DEEPSLATE_TILES,
                    ModBlocks.GALE_LAMP.get(), Blocks.YELLOW_STAINED_GLASS, ModBlocks.GALESTONE_BRICK_WALL.get(), Blocks.SOUL_CAMPFIRE, ModEntities.GRAVEBOUND_KNIGHT.get(), ModEntities.ZEPHYR.get(), ModEntities.TEMPLE_SENTINEL.get());
            case PHANTOM_THEATRE -> new Look(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACK_CONCRETE, Blocks.GOLD_BLOCK, Blocks.PURPUR_PILLAR, Blocks.SMOOTH_SANDSTONE, Blocks.PURPLE_CONCRETE, Blocks.PURPLE_CONCRETE,
                    Blocks.OCHRE_FROGLIGHT, Blocks.MAGENTA_STAINED_GLASS, Blocks.POLISHED_BLACKSTONE_BRICK_WALL, Blocks.SOUL_CAMPFIRE, EntityType.VINDICATOR, EntityType.WITCH, ModEntities.MYCONID.get());
            case ABYSSAL_MIRE -> new Look(Blocks.MANGROVE_LOG, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.MUD_BRICKS, Blocks.MANGROVE_LOG, Blocks.PACKED_MUD, Blocks.MUD_BRICKS, ModBlocks.MIRECAP.get(),
                    ModBlocks.SPORE_LAMP.get(), Blocks.GREEN_STAINED_GLASS, Blocks.MUD_BRICK_WALL, Blocks.SOUL_CAMPFIRE, ModEntities.SPORELING.get(), EntityType.BOGGED, ModEntities.MYCONID.get());
            case SERPENT_SANCTUM -> new Look(Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.DARK_PRISMARINE,
                    Blocks.VERDANT_FROGLIGHT, Blocks.LIME_STAINED_GLASS, Blocks.PRISMARINE_WALL, Blocks.CAMPFIRE, ModEntities.DUSK_BEETLE.get(), EntityType.BOGGED, ModEntities.MYCONID.get());
            case FORSAKEN_CITADEL -> new Look(Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.POLISHED_BLACKSTONE, Blocks.DEEPSLATE_TILES, Blocks.RED_NETHER_BRICKS, Blocks.POLISHED_DEEPSLATE,
                    Blocks.SHROOMLIGHT, Blocks.RED_STAINED_GLASS, Blocks.POLISHED_BLACKSTONE_BRICK_WALL, Blocks.CAMPFIRE, ModEntities.GRAVEBOUND_KNIGHT.get(), EntityType.SKELETON, ModEntities.GRAVEBOUND_KNIGHT.get());
        };
        return look;
    }

    Block grass() {
        return switch (theme.land) {
            case FROZEN -> Blocks.SNOW_BLOCK;
            case SKY -> ModBlocks.SKY_GRASS.get();
            case FUNGAL -> ModBlocks.SPORE_GRASS.get();
        };
    }

    Block soil() {
        return switch (theme.land) {
            case FROZEN -> ModBlocks.RIMESTONE.get();
            case SKY -> ModBlocks.SKY_SOIL.get();
            case FUNGAL -> ModBlocks.FUNGAL_SOIL.get();
        };
    }

    ResourceKey<LootTable> loot(boolean hoard) {
        return switch (theme.land) {
            case FROZEN -> hoard ? LOOT_FROZEN_HOARD : LOOT_FROZEN;
            case SKY -> hoard ? LOOT_SKY_HOARD : LOOT_SKY;
            case FUNGAL -> hoard ? LOOT_FUNGAL_HOARD : LOOT_FUNGAL;
        };
    }

    @Override
    protected Block masonry(int x, int y, int z) {
        return roll(x, y, z) < 25 ? look().worn : look().wall;
    }

    Block paving(int x, int y, int z) {
        return Math.floorMod(x, 7) == 0 || Math.floorMod(z, 7) == 0 || roll(x, 0, z) < 12 ? look().tile : look().floor;
    }

    // ---------------------------------------------------------------- wards
    private FortPlan plan() {
        if (plan == null) plan = theme.plan.apply(this);
        return plan;
    }

    @Override
    public List<BlockPos> wards() {
        return Arrays.stream(plan().wards()).map(w -> at(w[0], w[1] + 3, w[2])).toList();
    }

    @Override
    public EntityType<? extends Mob> keeperType() {
        return look().keeper;
    }

    @Override
    protected void build(RandomSource random) {
        ground();
        plan().build(random);
        for (int[] w : plan().wards()) wardStand(w[0], w[1], w[2], w[3], w[4], look().trim, look().light);
    }
    // ---------------------------------------------------------------- the ground
    private void ground() {
        paint(-GAP, 1, -4, -1, 12, 4, (x, y, z) -> Blocks.AIR); // from here on it is the arena
        paint(-GAP, 0, -4, -1, 0, 4, this::paving);
        paint(-GAP, -3, -4, -1, -1, 4, this::masonry);
        for (int x = Math.max(0, part.minX()); x <= Math.min(LONG + APRON, part.maxX()); x++) for (int z = Math.max(-HALF - APRON, part.minZ()); z <= Math.min(HALF + APRON, part.maxZ()); z++) {
            double away = plan().edge(x, z);
            int d = (int) Math.ceil(Math.max(0, away));
            if (d > APRON) continue;
            boolean buried = get(x, d + 1, z).isSolid();
            for (int y = d + 1; y <= HIGH; y++) if (!get(x, y, z).isAir()) set(x, y, z, Blocks.AIR);
            if (d > 0) {
                slope(x, z, d, buried);
                continue;
            }
            boolean wild = plan().wild();
            set(x, 0, z, wild ? grass() : paving(x, 0, z));
            if (theme.land != Land.SKY) {
                foundation(x, -1, z, DEEP - 1, wild ? soil() : look().wall);
                continue;
            }
            int depth = 3 + (int) (-away * 0.75) + roll(x, 3, z) % 3;
            for (int y = -1; y >= -Math.min(depth, DEEP); y--) {
                if (get(x, y, z).isSolidRender(level, at(x, y, z))) break;
                set(x, y, z, y > -3 ? wild ? soil() : masonry(x, y, z) : ModBlocks.GALESTONE.get());
            }
        }
    }

    /** Beside it the land is cut and raised so that its walls can be seen; in front of the gate there is a road. */
    private void slope(int x, int z, int d, boolean buried) {
        boolean road = x >= LONG && Math.abs(z) <= 3;
        int top = d;
        while (top > -DEEP && !get(x, top, z).isSolid()) top--;
        if (buried) set(x, d, z, grass());
        boolean sky = theme.land == Land.SKY && top <= -DEEP;
        if (sky && !road) return; // never made out of nothing
        if (sky) top = -d - 3;
        for (int y = top + 1; y <= -d; y++) set(x, y, z, y == -d ? grass() : soil());
        if (road) set(x, Math.max(top, -d), z, paving(x, 0, z));
    }
}
