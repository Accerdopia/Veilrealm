package com.veilrealms.registry;

import com.veilrealms.Veilrealms;
import com.veilrealms.block.BossAltarBlock;
import com.veilrealms.block.CloudBlock;
import com.veilrealms.block.GaleVentBlock;
import com.veilrealms.block.LunarGrassBlock;
import com.veilrealms.block.MoonSealBlock;
import com.veilrealms.block.VeilPortalBlock;
import com.veilrealms.realm.Realm;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TallGrassBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Veilrealms.MODID);

    private static final TreeGrower SILVERWOOD = new TreeGrower("veilrealms:silverwood", Optional.empty(),
            Optional.of(ResourceKey.create(Registries.CONFIGURED_FEATURE, Veilrealms.id("silverwood"))), Optional.empty());

    /** Four saplings grow into the giant one. */
    private static final TreeGrower FROSTPINE = new TreeGrower("veilrealms:frostpine", Optional.of(ResourceKey.create(Registries.CONFIGURED_FEATURE, Veilrealms.id("frostpine_grand"))),
            Optional.of(ResourceKey.create(Registries.CONFIGURED_FEATURE, Veilrealms.id("frostpine"))), Optional.empty());

    private static final TreeGrower GALEWOOD = new TreeGrower("veilrealms:galewood", Optional.empty(), Optional.of(ResourceKey.create(Registries.CONFIGURED_FEATURE, Veilrealms.id("galewood"))), Optional.empty());

    private static final TreeGrower GLOWCAP_GROWER = new TreeGrower("veilrealms:glowcap", Optional.empty(), Optional.of(ResourceKey.create(Registries.CONFIGURED_FEATURE, Veilrealms.id("glowcap_small"))), Optional.empty());

    // terrain
    public static final DeferredBlock<Block> MOONSTONE = stone("moonstone", 1.5F, Block::new);
    public static final DeferredBlock<Block> LUNAR_DIRT = BLOCKS.registerBlock("lunar_dirt", Block::new,
            Properties.of().mapColor(MapColor.TERRACOTTA_PURPLE).strength(0.5F).sound(SoundType.GRAVEL));
    public static final DeferredBlock<Block> LUNAR_GRASS = BLOCKS.registerBlock("lunar_grass", LunarGrassBlock::new,
            Properties.of().mapColor(MapColor.WARPED_NYLIUM).strength(0.6F).sound(SoundType.GRASS).randomTicks());
    public static final DeferredBlock<Block> MOONSILVER_ORE = stone("moonsilver_ore", 3.0F, p -> new DropExperienceBlock(UniformInt.of(1, 4), p));

    // building
    public static final DeferredBlock<Block> MOONSTONE_BRICKS = stone("moonstone_bricks", 2.0F, Block::new);
    public static final DeferredBlock<Block> CRACKED_MOONSTONE_BRICKS = stone("cracked_moonstone_bricks", 2.0F, Block::new);
    public static final DeferredBlock<Block> CHISELED_MOONSTONE = stone("chiseled_moonstone", 2.0F, Block::new);
    public static final DeferredBlock<Block> MOONSTONE_BRICK_STAIRS = stone("moonstone_brick_stairs", 2.0F,
            p -> new StairBlock(MOONSTONE_BRICKS.get().defaultBlockState(), p));
    public static final DeferredBlock<Block> MOONSTONE_BRICK_SLAB = stone("moonstone_brick_slab", 2.0F, SlabBlock::new);
    public static final DeferredBlock<Block> MOONSTONE_BRICK_WALL = stone("moonstone_brick_wall", 2.0F, p -> new WallBlock(p.forceSolidOn()));
    public static final DeferredBlock<Block> MOON_LAMP = BLOCKS.registerBlock("moon_lamp", Block::new,
            Properties.of().mapColor(MapColor.QUARTZ).strength(0.5F).sound(SoundType.GLASS).lightLevel(s -> 15));
    public static final DeferredBlock<Block> MOONSILVER_BLOCK = BLOCKS.registerBlock("moonsilver_block", Block::new,
            Properties.of().mapColor(MapColor.METAL).strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL));

    // ores of the elemental gems: they drop the gem itself, like diamond
    static {
        for (String gem : new String[] {"frostite", "stormite", "sporite"}) {
            BLOCKS.registerBlock(gem + "_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
                    Properties.of().mapColor(MapColor.STONE).strength(3.0F, 3.0F).requiresCorrectToolForDrops().sound(SoundType.STONE));
            BLOCKS.registerBlock("deepslate_" + gem + "_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
                    Properties.of().mapColor(MapColor.DEEPSLATE).strength(4.5F, 3.0F).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE));
            BLOCKS.registerBlock(gem + "_block", Block::new,
                    Properties.of().mapColor(MapColor.DIAMOND).strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(s -> 5));
        }
    }

    // plants
    public static final DeferredBlock<Block> SILVERWOOD_LOG = BLOCKS.registerBlock("silverwood_log", RotatedPillarBlock::new,
            Properties.of().mapColor(MapColor.QUARTZ).strength(2.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<Block> SILVERWOOD_PLANKS = BLOCKS.registerBlock("silverwood_planks", Block::new,
            Properties.of().mapColor(MapColor.QUARTZ).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<Block> SILVERWOOD_LEAVES = BLOCKS.registerBlock("silverwood_leaves", LeavesBlock::new,
            Properties.of().mapColor(MapColor.ICE).strength(0.2F).randomTicks().sound(SoundType.CHERRY_LEAVES).noOcclusion().lightLevel(s -> 3)
                    .isValidSpawn((s, l, p, t) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)
                    .ignitedByLava().pushReaction(PushReaction.DESTROY).isRedstoneConductor((s, l, p) -> false));
    public static final DeferredBlock<Block> SILVERWOOD_SAPLING = BLOCKS.registerBlock("silverwood_sapling", p -> new SaplingBlock(SILVERWOOD, p), plant().randomTicks());
    public static final DeferredBlock<Block> NIGHTBLOOM = BLOCKS.registerBlock("nightbloom", p -> new FlowerBlock(MobEffects.NIGHT_VISION, 8.0F, p), plant().lightLevel(s -> 7));
    public static final DeferredBlock<Block> MOON_GRASS = BLOCKS.registerBlock("moon_grass", TallGrassBlock::new, plant().replaceable());

    // the Frozen Underworld
    public static final DeferredBlock<Block> RIMESTONE = stone("rimestone", 1.5F, Block::new);
    public static final DeferredBlock<Block> RIMESTONE_FROSTITE_ORE = stone("rimestone_frostite_ore", 3.0F, p -> new DropExperienceBlock(UniformInt.of(3, 7), p));
    public static final DeferredBlock<Block> RIMESTONE_BRICKS = stone("rimestone_bricks", 2.0F, Block::new);
    public static final DeferredBlock<Block> CRACKED_RIMESTONE_BRICKS = stone("cracked_rimestone_bricks", 2.0F, Block::new);
    public static final DeferredBlock<Block> CHISELED_RIMESTONE = stone("chiseled_rimestone", 2.0F, Block::new);
    public static final DeferredBlock<Block> RIMESTONE_BRICK_STAIRS = stone("rimestone_brick_stairs", 2.0F, p -> new StairBlock(RIMESTONE_BRICKS.get().defaultBlockState(), p));
    public static final DeferredBlock<Block> RIMESTONE_BRICK_SLAB = stone("rimestone_brick_slab", 2.0F, SlabBlock::new);
    public static final DeferredBlock<Block> RIMESTONE_BRICK_WALL = stone("rimestone_brick_wall", 2.0F, p -> new WallBlock(p.forceSolidOn()));
    public static final DeferredBlock<Block> PERMAFROST = BLOCKS.registerBlock("permafrost", Block::new, Properties.of().mapColor(MapColor.TERRACOTTA_LIGHT_BLUE).strength(0.6F).sound(SoundType.GRAVEL));
    public static final DeferredBlock<Block> FROSTMOSS = BLOCKS.registerBlock("frostmoss", Block::new, Properties.of().mapColor(MapColor.DIAMOND).strength(0.6F).sound(SoundType.MOSS));
    public static final DeferredBlock<Block> FROSTGLOW = BLOCKS.registerBlock("frostglow", Block::new, Properties.of().mapColor(MapColor.ICE).strength(0.4F).sound(SoundType.GLASS).lightLevel(s -> 14));
    public static final DeferredBlock<Block> FROST_LAMP = BLOCKS.registerBlock("frost_lamp", Block::new, Properties.of().mapColor(MapColor.ICE).strength(0.5F).sound(SoundType.GLASS).lightLevel(s -> 15));
    public static final DeferredBlock<Block> FROSTPINE_LOG = BLOCKS.registerBlock("frostpine_log", RotatedPillarBlock::new, Properties.of().mapColor(MapColor.COLOR_BLUE).strength(2.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<Block> FROSTPINE_PLANKS = BLOCKS.registerBlock("frostpine_planks", Block::new, Properties.of().mapColor(MapColor.COLOR_BLUE).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<Block> FROSTPINE_LEAVES = BLOCKS.registerBlock("frostpine_leaves", LeavesBlock::new,
            Properties.of().mapColor(MapColor.ICE).strength(0.2F).randomTicks().sound(SoundType.CHERRY_LEAVES).noOcclusion().isValidSpawn((s, l, p, t) -> false).isSuffocating((s, l, p) -> false)
                    .isViewBlocking((s, l, p) -> false).ignitedByLava().pushReaction(PushReaction.DESTROY).isRedstoneConductor((s, l, p) -> false));
    public static final DeferredBlock<Block> FROSTPINE_SAPLING = BLOCKS.registerBlock("frostpine_sapling", p -> new SaplingBlock(FROSTPINE, p), plant().randomTicks());
    public static final DeferredBlock<Block> SOULBLOOM = BLOCKS.registerBlock("soulbloom", p -> new FlowerBlock(MobEffects.FIRE_RESISTANCE, 6.0F, p) {
        @Override
        protected boolean mayPlaceOn(net.minecraft.world.level.block.state.BlockState ground, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
            return super.mayPlaceOn(ground, level, pos) || ground.is(net.minecraft.tags.BlockTags.SOUL_FIRE_BASE_BLOCKS) || ground.is(net.minecraft.world.level.block.Blocks.CALCITE);
        }
    }, plant().lightLevel(s -> 9));
    public static final DeferredBlock<Block> RIME_FERN = BLOCKS.registerBlock("rime_fern", TallGrassBlock::new, plant().replaceable());

    // the Sky Islands
    public static final DeferredBlock<Block> GALESTONE = stone("galestone", 1.5F, Block::new);
    public static final DeferredBlock<Block> GALESTONE_STORMITE_ORE = stone("galestone_stormite_ore", 3.0F, p -> new DropExperienceBlock(UniformInt.of(3, 7), p));
    public static final DeferredBlock<Block> GALESTONE_BRICKS = stone("galestone_bricks", 2.0F, Block::new);
    public static final DeferredBlock<Block> CRACKED_GALESTONE_BRICKS = stone("cracked_galestone_bricks", 2.0F, Block::new);
    public static final DeferredBlock<Block> CHISELED_GALESTONE = stone("chiseled_galestone", 2.0F, Block::new);
    public static final DeferredBlock<Block> GALESTONE_BRICK_STAIRS = stone("galestone_brick_stairs", 2.0F, p -> new StairBlock(GALESTONE_BRICKS.get().defaultBlockState(), p));
    public static final DeferredBlock<Block> GALESTONE_BRICK_SLAB = stone("galestone_brick_slab", 2.0F, SlabBlock::new);
    public static final DeferredBlock<Block> GALESTONE_BRICK_WALL = stone("galestone_brick_wall", 2.0F, p -> new WallBlock(p.forceSolidOn()));
    public static final DeferredBlock<Block> SKY_SOIL = BLOCKS.registerBlock("sky_soil", Block::new, Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.5F).sound(SoundType.GRAVEL));
    public static final DeferredBlock<Block> SKY_GRASS = BLOCKS.registerBlock("sky_grass", Block::new, Properties.of().mapColor(MapColor.WARPED_STEM).strength(0.6F).sound(SoundType.GRASS));
    public static final DeferredBlock<Block> CLOUD = BLOCKS.registerBlock("cloud", CloudBlock::new, Properties.of().mapColor(MapColor.SNOW).strength(0.2F).sound(SoundType.WOOL));
    public static final DeferredBlock<Block> STORM_CLOUD = BLOCKS.registerBlock("storm_cloud", CloudBlock::new, Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.2F).sound(SoundType.WOOL));
    public static final DeferredBlock<Block> STORMGLASS = BLOCKS.registerBlock("stormglass", Block::new, Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.4F).sound(SoundType.GLASS).lightLevel(s -> 13));
    public static final DeferredBlock<Block> GALE_LAMP = BLOCKS.registerBlock("gale_lamp", Block::new, Properties.of().mapColor(MapColor.GOLD).strength(0.5F).sound(SoundType.GLASS).lightLevel(s -> 15));
    public static final DeferredBlock<Block> GALE_VENT = BLOCKS.registerBlock("gale_vent", GaleVentBlock::new, Properties.of().mapColor(MapColor.METAL).strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.COPPER));
    public static final DeferredBlock<Block> GALEWOOD_LOG = BLOCKS.registerBlock("galewood_log", RotatedPillarBlock::new, Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(2.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<Block> GALEWOOD_PLANKS = BLOCKS.registerBlock("galewood_planks", Block::new, Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<Block> GALEWOOD_LEAVES = BLOCKS.registerBlock("galewood_leaves", LeavesBlock::new,
            Properties.of().mapColor(MapColor.GOLD).strength(0.2F).randomTicks().sound(SoundType.CHERRY_LEAVES).noOcclusion().isValidSpawn((s, l, p, t) -> false).isSuffocating((s, l, p) -> false)
                    .isViewBlocking((s, l, p) -> false).ignitedByLava().pushReaction(PushReaction.DESTROY).isRedstoneConductor((s, l, p) -> false));
    public static final DeferredBlock<Block> GALEWOOD_SAPLING = BLOCKS.registerBlock("galewood_sapling", p -> new SaplingBlock(GALEWOOD, p), plant().randomTicks());
    public static final DeferredBlock<Block> SUNPETAL = BLOCKS.registerBlock("sunpetal", p -> new FlowerBlock(MobEffects.SLOW_FALLING, 8.0F, p), plant().lightLevel(s -> 6));
    public static final DeferredBlock<Block> WIND_REED = BLOCKS.registerBlock("wind_reed", TallGrassBlock::new, plant().replaceable());

    // the Fungal Forest
    public static final DeferredBlock<Block> SPORESTONE = stone("sporestone", 1.5F, Block::new);
    public static final DeferredBlock<Block> SPORESTONE_SPORITE_ORE = stone("sporestone_sporite_ore", 3.0F, p -> new DropExperienceBlock(UniformInt.of(3, 7), p));
    public static final DeferredBlock<Block> SPORESTONE_BRICKS = stone("sporestone_bricks", 2.0F, Block::new);
    public static final DeferredBlock<Block> CRACKED_SPORESTONE_BRICKS = stone("cracked_sporestone_bricks", 2.0F, Block::new);
    public static final DeferredBlock<Block> CHISELED_SPORESTONE = stone("chiseled_sporestone", 2.0F, Block::new);
    public static final DeferredBlock<Block> SPORESTONE_BRICK_STAIRS = stone("sporestone_brick_stairs", 2.0F, p -> new StairBlock(SPORESTONE_BRICKS.get().defaultBlockState(), p));
    public static final DeferredBlock<Block> SPORESTONE_BRICK_SLAB = stone("sporestone_brick_slab", 2.0F, SlabBlock::new);
    public static final DeferredBlock<Block> SPORESTONE_BRICK_WALL = stone("sporestone_brick_wall", 2.0F, p -> new WallBlock(p.forceSolidOn()));
    public static final DeferredBlock<Block> FUNGAL_SOIL = BLOCKS.registerBlock("fungal_soil", Block::new, Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(0.5F).sound(SoundType.ROOTED_DIRT));
    public static final DeferredBlock<Block> SPORE_GRASS = BLOCKS.registerBlock("spore_grass", Block::new, Properties.of().mapColor(MapColor.WARPED_NYLIUM).strength(0.6F).sound(SoundType.NYLIUM));
    /** The caps of the giant mushrooms, one colour for each kind of forest. */
    public static final DeferredBlock<Block> GLOWCAP = fungus("glowcap", MapColor.WARPED_WART_BLOCK, 9);
    public static final DeferredBlock<Block> ROSECAP = fungus("rosecap", MapColor.COLOR_MAGENTA, 9);
    public static final DeferredBlock<Block> MIRECAP = fungus("mirecap", MapColor.COLOR_LIGHT_GREEN, 9);
    public static final DeferredBlock<Block> BLIGHTCAP = fungus("blightcap", MapColor.COLOR_PURPLE, 3);
    public static final DeferredBlock<Block> CAP_GILLS = fungus("cap_gills", MapColor.SAND, 11);
    public static final DeferredBlock<Block> SPORE_LAMP = BLOCKS.registerBlock("spore_lamp", Block::new, Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(0.5F).sound(SoundType.SHROOMLIGHT).lightLevel(s -> 15));
    public static final DeferredBlock<Block> FUNGAL_STEM = BLOCKS.registerBlock("fungal_stem", RotatedPillarBlock::new, Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(2.0F).sound(SoundType.STEM));
    public static final DeferredBlock<Block> FUNGAL_PLANKS = BLOCKS.registerBlock("fungal_planks", Block::new, Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(2.0F, 3.0F).sound(SoundType.NETHER_WOOD));
    /** Grows into a giant mushroom. */
    public static final DeferredBlock<Block> GLOWCAP_SPORE = BLOCKS.registerBlock("glowcap_spore", p -> new SaplingBlock(GLOWCAP_GROWER, p), plant().randomTicks().lightLevel(s -> 5));
    public static final DeferredBlock<Block> GLOWSHROOM = BLOCKS.registerBlock("glowshroom", p -> new FlowerBlock(MobEffects.GLOWING, 8.0F, p), plant().lightLevel(s -> 8));
    public static final DeferredBlock<Block> BELLBLOOM = BLOCKS.registerBlock("bellbloom", p -> new FlowerBlock(MobEffects.REGENERATION, 6.0F, p), plant().lightLevel(s -> 6));
    public static final DeferredBlock<Block> SPORE_FERN = BLOCKS.registerBlock("spore_fern", TallGrassBlock::new, plant().replaceable());

    // dungeon and portal
    public static final DeferredBlock<Block> MOON_SEAL = BLOCKS.registerBlock("moon_seal", MoonSealBlock::new,
            Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F).noLootTable().lightLevel(s -> 6).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<Block> WARD_STONE = BLOCKS.registerBlock("ward_stone", com.veilrealms.block.WardStoneBlock::new,
            Properties.of().mapColor(MapColor.COLOR_MAGENTA).strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.AMETHYST).lightLevel(s -> s.getValue(com.veilrealms.block.WardStoneBlock.BROKEN) ? 0 : 15).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<Block> TRIAL_STONE = BLOCKS.registerBlock("trial_stone", com.veilrealms.block.TrialStoneBlock::new,
            Properties.of().mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.LODESTONE).lightLevel(s -> 14).pushReaction(PushReaction.BLOCK));
    // altars: the number is the boss's place in Realm.bosses
    public static final DeferredBlock<BossAltarBlock> HOWLING_STONE = altar("howling_stone", Realm.MOONLIT, 0);
    public static final DeferredBlock<BossAltarBlock> SILKEN_ALTAR = altar("silken_altar", Realm.MOONLIT, 1);
    public static final DeferredBlock<BossAltarBlock> COLOSSUS_HEARTSTONE = altar("colossus_heartstone", Realm.MOONLIT, 2);
    public static final DeferredBlock<BossAltarBlock> SEEING_STONE = altar("seeing_stone", Realm.MOONLIT, 3);
    public static final DeferredBlock<BossAltarBlock> HOLLOW_THRONE = altar("hollow_throne", Realm.MOONLIT, 4);
    public static final DeferredBlock<Block> MOONLIT_PORTAL = BLOCKS.registerBlock("moonlit_portal", p -> new VeilPortalBlock(Realm.MOONLIT, p),
            Properties.of().mapColor(MapColor.ICE).strength(-1.0F, 3600000.0F).noLootTable().noCollission().lightLevel(s -> 11).pushReaction(PushReaction.BLOCK));

    public static final DeferredBlock<BossAltarBlock> BANANA_IDOL = altar("banana_idol", Realm.FROZEN, 0);
    public static final DeferredBlock<BossAltarBlock> RIME_ALTAR = altar("rime_altar", Realm.FROZEN, 1);
    public static final DeferredBlock<BossAltarBlock> YETI_CAIRN = altar("yeti_cairn", Realm.FROZEN, 2);
    public static final DeferredBlock<BossAltarBlock> BLOODFROST_ALTAR = altar("bloodfrost_altar", Realm.FROZEN, 3);
    public static final DeferredBlock<BossAltarBlock> EMBER_ALTAR = altar("ember_altar", Realm.FROZEN, 4);
    public static final DeferredBlock<Block> FROZEN_PORTAL = BLOCKS.registerBlock("frozen_portal", p -> new VeilPortalBlock(Realm.FROZEN, p),
            Properties.of().mapColor(MapColor.ICE).strength(-1.0F, 3600000.0F).noLootTable().noCollission().lightLevel(s -> 11).pushReaction(PushReaction.BLOCK));

    public static final DeferredBlock<BossAltarBlock> STORM_CAULDRON = altar("storm_cauldron", Realm.SKY, 0);
    public static final DeferredBlock<BossAltarBlock> INFERNAL_BRAZIER = altar("infernal_brazier", Realm.SKY, 1);
    public static final DeferredBlock<BossAltarBlock> DRAGON_BEACON = altar("dragon_beacon", Realm.SKY, 2);
    public static final DeferredBlock<BossAltarBlock> SERAPH_ALTAR = altar("seraph_altar", Realm.SKY, 3);
    public static final DeferredBlock<BossAltarBlock> RIFT_ALTAR = altar("rift_altar", Realm.SKY, 4);
    public static final DeferredBlock<Block> SKY_PORTAL = BLOCKS.registerBlock("sky_portal", p -> new VeilPortalBlock(Realm.SKY, p),
            Properties.of().mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).noLootTable().noCollission().lightLevel(s -> 11).pushReaction(PushReaction.BLOCK));

    public static final DeferredBlock<BossAltarBlock> MAGIC_HAT = altar("magic_hat", Realm.FUNGAL, 0);
    public static final DeferredBlock<BossAltarBlock> SUNKEN_IDOL = altar("sunken_idol", Realm.FUNGAL, 1);
    public static final DeferredBlock<BossAltarBlock> SERPENT_IDOL = altar("serpent_idol", Realm.FUNGAL, 2);
    public static final DeferredBlock<BossAltarBlock> FORSAKEN_ALTAR = altar("forsaken_altar", Realm.FUNGAL, 3);
    public static final DeferredBlock<BossAltarBlock> PLAGUE_ALTAR = altar("plague_altar", Realm.FUNGAL, 4);
    public static final DeferredBlock<Block> FUNGAL_PORTAL = BLOCKS.registerBlock("fungal_portal", p -> new VeilPortalBlock(Realm.FUNGAL, p),
            Properties.of().mapColor(MapColor.WARPED_NYLIUM).strength(-1.0F, 3600000.0F).noLootTable().noCollission().lightLevel(s -> 11).pushReaction(PushReaction.BLOCK));

    private static DeferredBlock<Block> fungus(String name, MapColor color, int light) {
        return BLOCKS.registerBlock(name, Block::new, Properties.of().mapColor(color).strength(0.4F).sound(SoundType.WART_BLOCK).lightLevel(s -> light));
    }

    private static DeferredBlock<BossAltarBlock> altar(String name, Realm realm, int boss) {
        return BLOCKS.registerBlock(name, p -> new BossAltarBlock(realm, boss, p), Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F)
                .noLootTable().pushReaction(PushReaction.BLOCK).lightLevel(s -> s.getValue(BossAltarBlock.SPENT) ? 0 : 10));
    }

    // what the dragons eat
    static {
        for (var breed : com.veilrealms.entity.wild.DragonBreed.values()) {
            int light = switch (breed) { case EMBER, ASTRAL, LUNAR -> 7; case STORM, SPORE -> 4; default -> 0; };
            BLOCKS.registerBlock(breed.fruit + "_bush", p -> new com.veilrealms.block.DragonFruitBush(breed, p), plant().randomTicks().sound(SoundType.SWEET_BERRY_BUSH).lightLevel(s -> s.getValue(com.veilrealms.block.DragonFruitBush.AGE) == com.veilrealms.block.DragonFruitBush.RIPE ? light : 0));
        }
    }

    private static Properties plant() {
        return Properties.of().mapColor(MapColor.WARPED_NYLIUM).noCollission().instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY);
    }

    private static DeferredBlock<Block> stone(String name, float hardness, Function<Properties, Block> factory) {
        return BLOCKS.registerBlock(name, factory, Properties.of().mapColor(MapColor.COLOR_BLUE).strength(hardness, 6.0F).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE_BRICKS));
    }

    private ModBlocks() {}
}