package com.veilrealms.registry;

import com.veilrealms.Veilrealms;
import com.veilrealms.entity.FrozenMob;
import com.veilrealms.entity.FungalMob;
import com.veilrealms.entity.GraveboundKnight;
import com.veilrealms.entity.HollowKing;
import com.veilrealms.entity.IceMissile;
import com.veilrealms.entity.IceSpike;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.MoonBolt;
import com.veilrealms.entity.Shade;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.entity.SkyMob;
import com.veilrealms.entity.boss.BossEcho;
import com.veilrealms.entity.boss.CragColossus;
import com.veilrealms.entity.boss.DarkAngel;
import com.veilrealms.entity.boss.Dragoon;
import com.veilrealms.entity.boss.FrostGhost;
import com.veilrealms.entity.boss.FrozenSorcerer;
import com.veilrealms.entity.boss.Ghastanious;
import com.veilrealms.entity.boss.FallenOne;
import com.veilrealms.entity.boss.HellThrall;
import com.veilrealms.entity.boss.Sanctuary;
import com.veilrealms.entity.boss.IcyMonkey;
import com.veilrealms.entity.boss.BabyDragon;
import com.veilrealms.entity.boss.ExileChain;
import com.veilrealms.entity.boss.Jenivia;
import com.veilrealms.entity.boss.MoonfangAlpha;
import com.veilrealms.entity.boss.PaleSeer;
import com.veilrealms.entity.boss.Pandea;
import com.veilrealms.entity.boss.PowerDevice;
import com.veilrealms.entity.boss.RealmCrystal;
import com.veilrealms.entity.boss.ShadowClone;
import com.veilrealms.entity.boss.SilkMatron;
import com.veilrealms.entity.boss.StormCrystal;
import com.veilrealms.entity.boss.TheVoid;
import com.veilrealms.entity.boss.TornadoWitch;
import com.veilrealms.entity.boss.Vech;
import com.veilrealms.entity.boss.Yeti;
import com.veilrealms.entity.wild.Animals;
import com.veilrealms.entity.wild.Beast;
import com.veilrealms.entity.wild.DragonBreed;
import com.veilrealms.entity.wild.DragonEgg;
import com.veilrealms.entity.wild.Drake;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = Veilrealms.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Veilrealms.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Shade>> SHADE = register("shade",
            EntityType.Builder.of(Shade::new, MobCategory.MONSTER).sized(0.6F, 1.9F).eyeHeight(1.65F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<GraveboundKnight>> GRAVEBOUND_KNIGHT = register("gravebound_knight",
            EntityType.Builder.of(GraveboundKnight::new, MobCategory.MONSTER).sized(0.7F, 2.1F).eyeHeight(1.85F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<FrozenMob.Rimebound>> RIMEBOUND = register("rimebound",
            EntityType.Builder.of(FrozenMob.Rimebound::new, MobCategory.MONSTER).sized(0.7F, 2.0F).eyeHeight(1.75F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<FrozenMob.FrostWraith>> FROST_WRAITH = register("frost_wraith",
            EntityType.Builder.of(FrozenMob.FrostWraith::new, MobCategory.MONSTER).sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<FrozenMob.FrostGiant>> FROST_GIANT = register("frost_giant",
            EntityType.Builder.of(FrozenMob.FrostGiant::new, MobCategory.MONSTER).sized(1.4F, 4.2F).eyeHeight(3.7F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<HollowKing>> HOLLOW_KING = register("hollow_king",
            EntityType.Builder.of(HollowKing::new, MobCategory.MONSTER).sized(1.1F, 3.2F).eyeHeight(2.8F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<MoonfangAlpha>> MOONFANG_ALPHA = register("moonfang_alpha",
            EntityType.Builder.of(MoonfangAlpha::new, MobCategory.MONSTER).sized(1.6F, 2.1F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<SilkMatron>> SILK_MATRON = register("silk_matron",
            EntityType.Builder.of(SilkMatron::new, MobCategory.MONSTER).sized(2.2F, 1.7F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<CragColossus>> CRAG_COLOSSUS = register("crag_colossus",
            EntityType.Builder.of(CragColossus::new, MobCategory.MONSTER).sized(1.8F, 3.5F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<PaleSeer>> PALE_SEER = register("pale_seer",
            EntityType.Builder.of(PaleSeer::new, MobCategory.MONSTER).sized(0.8F, 2.5F).eyeHeight(2.2F).clientTrackingRange(10));
    // the Frozen Underworld, in the order in which they are fought
    public static final DeferredHolder<EntityType<?>, EntityType<IcyMonkey>> ICY_MONKEY = register("icy_monkey",
            EntityType.Builder.of(IcyMonkey::new, MobCategory.MONSTER).sized(1.2F, 1.8F).eyeHeight(1.4F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<FrozenSorcerer>> FROZEN_SORCERER = register("frozen_sorcerer",
            EntityType.Builder.of(FrozenSorcerer::new, MobCategory.MONSTER).sized(0.8F, 2.5F).eyeHeight(2.2F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Yeti>> YETI = register("yeti",
            EntityType.Builder.of(Yeti::new, MobCategory.MONSTER).sized(1.9F, 3.7F).eyeHeight(3.2F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Vech>> VECH = register("vech",
            EntityType.Builder.of(Vech::new, MobCategory.MONSTER).sized(0.7F, 2.2F).eyeHeight(1.95F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<FrostGhost>> FROST_GHOST = register("frost_ghost",
            EntityType.Builder.of(FrostGhost::new, MobCategory.MONSTER).sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(8).noSave());
    public static final DeferredHolder<EntityType<?>, EntityType<IceMissile>> ICE_MISSILE = register("ice_missile",
            EntityType.Builder.<IceMissile>of(IceMissile::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(2));
    public static final DeferredHolder<EntityType<?>, EntityType<IceSpike>> ICE_SPIKE = register("ice_spike",
            EntityType.Builder.<IceSpike>of(IceSpike::new, MobCategory.MISC).sized(0.9F, 1.6F).clientTrackingRange(6).updateInterval(20).noSave().fireImmune());
    // the Sky Islands
    public static final DeferredHolder<EntityType<?>, EntityType<SkyMob.Zephyr>> ZEPHYR = register("zephyr",
            EntityType.Builder.of(SkyMob.Zephyr::new, MobCategory.MONSTER).sized(1.1F, 1.1F).eyeHeight(0.6F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<SkyMob.Stormhawk>> STORMHAWK = register("stormhawk",
            EntityType.Builder.of(SkyMob.Stormhawk::new, MobCategory.MONSTER).sized(1.3F, 0.8F).eyeHeight(0.5F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<SkyMob.TempleSentinel>> TEMPLE_SENTINEL = register("temple_sentinel",
            EntityType.Builder.of(SkyMob.TempleSentinel::new, MobCategory.MONSTER).sized(0.95F, 2.7F).eyeHeight(2.35F).clientTrackingRange(8).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<TornadoWitch>> TORNADO_WITCH = register("tornado_witch",
            EntityType.Builder.of(TornadoWitch::new, MobCategory.MONSTER).sized(0.8F, 2.4F).eyeHeight(2.05F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Ghastanious>> GHASTANIOUS = register("ghastanious",
            EntityType.Builder.of(Ghastanious::new, MobCategory.MONSTER).sized(3.6F, 3.6F).eyeHeight(2.1F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<Dragoon>> DRAGOON = register("dragoon",
            EntityType.Builder.of(Dragoon::new, MobCategory.MONSTER).sized(3.2F, 3.8F).eyeHeight(3.4F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<DarkAngel>> DARK_ANGEL = register("dark_angel",
            EntityType.Builder.of(DarkAngel::new, MobCategory.MONSTER).sized(0.9F, 2.6F).eyeHeight(2.25F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<HellThrall>> HELL_THRALL = register("hell_thrall",
            EntityType.Builder.of(HellThrall::new, MobCategory.MONSTER).sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(8).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<FallenOne>> FALLEN_ONE = register("fallen_one",
            EntityType.Builder.of(FallenOne::new, MobCategory.MONSTER).sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(8).noSave());
    public static final DeferredHolder<EntityType<?>, EntityType<Sanctuary>> SANCTUARY = register("sanctuary",
            EntityType.Builder.of(Sanctuary::new, MobCategory.MISC).sized(1.4F, 2.4F).clientTrackingRange(10).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<BossEcho>> BOSS_ECHO = register("boss_echo",
            EntityType.Builder.of(BossEcho::new, MobCategory.MONSTER).sized(0.8F, 2.4F).eyeHeight(2.1F).clientTrackingRange(8).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<PowerDevice>> POWER_DEVICE = register("power_device",
            EntityType.Builder.<PowerDevice>of(PowerDevice::new, MobCategory.MISC).sized(1.3F, 1.8F).clientTrackingRange(10).updateInterval(20).noSave().fireImmune());
    /** Saved with the world: the pillars keep their crystals while nobody is near. */
    public static final DeferredHolder<EntityType<?>, EntityType<StormCrystal>> STORM_CRYSTAL = register("storm_crystal",
            EntityType.Builder.of(StormCrystal::new, MobCategory.MISC).sized(1.6F, 2.0F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<MagicCircle>> MAGIC_CIRCLE = register("magic_circle",
            EntityType.Builder.<MagicCircle>of(MagicCircle::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(1).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<SkyMissile>> SKY_MISSILE = register("sky_missile",
            EntityType.Builder.<SkyMissile>of(SkyMissile::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(2).noSave().fireImmune());
    // the Fungal Forest
    public static final DeferredHolder<EntityType<?>, EntityType<FungalMob.Sporeling>> SPORELING = register("sporeling",
            EntityType.Builder.of(FungalMob.Sporeling::new, MobCategory.MONSTER).sized(0.7F, 1.0F).eyeHeight(0.5F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<FungalMob.DuskBeetle>> DUSK_BEETLE = register("dusk_beetle",
            EntityType.Builder.of(FungalMob.DuskBeetle::new, MobCategory.MONSTER).sized(1.2F, 0.95F).eyeHeight(0.65F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<FungalMob.Myconid>> MYCONID = register("myconid",
            EntityType.Builder.of(FungalMob.Myconid::new, MobCategory.MONSTER).sized(1.0F, 3.0F).eyeHeight(2.5F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.Magician>> MAGICIAN = register("magician",
            EntityType.Builder.of(com.veilrealms.entity.boss.Magician::new, MobCategory.MONSTER).sized(0.8F, 2.5F).eyeHeight(2.0F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.ShadowShark>> SHADOW_SHARK = register("shadow_shark",
            EntityType.Builder.of(com.veilrealms.entity.boss.ShadowShark::new, MobCategory.MONSTER).sized(2.6F, 2.0F).eyeHeight(1.3F).clientTrackingRange(10).updateInterval(1).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.Hydra>> HYDRA = register("hydra",
            EntityType.Builder.of(com.veilrealms.entity.boss.Hydra::new, MobCategory.MONSTER).sized(4.2F, 3.4F).eyeHeight(3.0F).clientTrackingRange(10).updateInterval(1).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.ForsakenKnight>> FORSAKEN_KNIGHT = register("forsaken_knight",
            EntityType.Builder.of(com.veilrealms.entity.boss.ForsakenKnight::new, MobCategory.MONSTER).sized(1.0F, 2.9F).eyeHeight(2.5F).clientTrackingRange(10).updateInterval(1).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.FallenKnight>> FALLEN_KNIGHT = register("fallen_knight",
            EntityType.Builder.of(com.veilrealms.entity.boss.FallenKnight::new, MobCategory.MONSTER).sized(0.7F, 2.0F).eyeHeight(1.75F).clientTrackingRange(8).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.PhantomGhost>> PHANTOM_GHOST = register("phantom_ghost",
            EntityType.Builder.of(com.veilrealms.entity.boss.PhantomGhost::new, MobCategory.MONSTER).sized(0.8F, 2.3F).eyeHeight(2.0F).clientTrackingRange(8).noSave());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.PhantomMatrix>> PHANTOM_MATRIX = register("phantom_matrix",
            EntityType.Builder.of(com.veilrealms.entity.boss.PhantomMatrix::new, MobCategory.MISC).sized(2.4F, 3.2F).clientTrackingRange(10).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.MagicBox>> MAGIC_BOX = register("magic_box",
            EntityType.Builder.<com.veilrealms.entity.boss.MagicBox>of(com.veilrealms.entity.boss.MagicBox::new, MobCategory.MISC).sized(1.6F, 1.7F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.StageCurtain>> STAGE_CURTAIN = register("stage_curtain",
            EntityType.Builder.<com.veilrealms.entity.boss.StageCurtain>of(com.veilrealms.entity.boss.StageCurtain::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(10).updateInterval(20).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.SharkFin>> SHARK_FIN = register("shark_fin",
            EntityType.Builder.<com.veilrealms.entity.boss.SharkFin>of(com.veilrealms.entity.boss.SharkFin::new, MobCategory.MISC).sized(1.0F, 0.8F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.WildCard>> WILD_CARD = register("wild_card",
            EntityType.Builder.<com.veilrealms.entity.WildCard>of(com.veilrealms.entity.WildCard::new, MobCategory.MISC).sized(0.6F, 0.6F).clientTrackingRange(6).updateInterval(2).noSave().fireImmune());
    // the lords of the other three realms
    /** Stranded people, one for each world, see {@link com.veilrealms.quest.Quest}. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.Traveler>> TRAVELER = register("traveler",
            EntityType.Builder.of(com.veilrealms.entity.Traveler::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(10).fireImmune());
    /** The semi-bosses of the proving grounds, one for each world. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.semi.Elderthorn>> ELDERTHORN = register("elderthorn",
            EntityType.Builder.of(com.veilrealms.entity.semi.Elderthorn::new, MobCategory.MONSTER).sized(2.19F, 4.6F).eyeHeight(3.5F).clientTrackingRange(10).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.semi.Cinderhorn>> CINDERHORN = register("cinderhorn",
            EntityType.Builder.of(com.veilrealms.entity.semi.Cinderhorn::new, MobCategory.MONSTER).sized(2.52F, 3.22F).eyeHeight(1.8F).clientTrackingRange(10).updateInterval(1).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.semi.Starless>> STARLESS = register("starless",
            EntityType.Builder.of(com.veilrealms.entity.semi.Starless::new, MobCategory.MONSTER).sized(1.13F, 4.25F).eyeHeight(3.0F).clientTrackingRange(10).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.semi.LanternKeeper>> LANTERN_KEEPER = register("lantern_keeper",
            EntityType.Builder.of(com.veilrealms.entity.semi.LanternKeeper::new, MobCategory.MONSTER).sized(1.04F, 3.64F).eyeHeight(2.4F).clientTrackingRange(10).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.semi.Rimeclaw>> RIMECLAW = register("rimeclaw",
            EntityType.Builder.of(com.veilrealms.entity.semi.Rimeclaw::new, MobCategory.MONSTER).sized(3.38F, 2.47F).eyeHeight(1.4F).clientTrackingRange(10).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.semi.Skylash>> SKYLASH = register("skylash",
            EntityType.Builder.of(com.veilrealms.entity.semi.Skylash::new, MobCategory.MONSTER).sized(2.61F, 2.03F).eyeHeight(1.0F).clientTrackingRange(10).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.semi.Sporemother>> SPOREMOTHER = register("sporemother",
            EntityType.Builder.of(com.veilrealms.entity.semi.Sporemother::new, MobCategory.MONSTER).sized(2.64F, 3.6F).eyeHeight(1.6F).clientTrackingRange(10).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<Pandea>> PANDEA = register("pandea",
            EntityType.Builder.of(Pandea::new, MobCategory.MONSTER).sized(0.7F, 2.1F).eyeHeight(1.85F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Jenivia>> JENIVIA = register("jenivia",
            EntityType.Builder.of(Jenivia::new, MobCategory.MONSTER).sized(3.4F, 4.0F).eyeHeight(3.6F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<BabyDragon>> BABY_DRAGON = register("baby_dragon",
            EntityType.Builder.of(BabyDragon::new, MobCategory.MONSTER).sized(1.4F, 1.2F).eyeHeight(1.0F).clientTrackingRange(8).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<ExileChain>> EXILE_CHAIN = register("exile_chain",
            EntityType.Builder.<ExileChain>of(ExileChain::new, MobCategory.MISC).sized(1.6F, 1.6F).clientTrackingRange(10).updateInterval(20).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<TheVoid>> VOID = register("void",
            EntityType.Builder.of(TheVoid::new, MobCategory.MONSTER).sized(1.1F, 2.8F).eyeHeight(2.4F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.ShadowMask>> SHADOW_MASK = register("shadow_mask",
            EntityType.Builder.<com.veilrealms.entity.boss.ShadowMask>of(com.veilrealms.entity.boss.ShadowMask::new, MobCategory.MISC).sized(0.9F, 2.2F).eyeHeight(1.85F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.VigilLight>> VIGIL_LIGHT = register("vigil_light",
            EntityType.Builder.<com.veilrealms.entity.boss.VigilLight>of(com.veilrealms.entity.boss.VigilLight::new, MobCategory.MISC).sized(1.0F, 2.0F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.NightStalker>> NIGHT_STALKER = register("night_stalker",
            EntityType.Builder.<com.veilrealms.entity.boss.NightStalker>of(com.veilrealms.entity.boss.NightStalker::new, MobCategory.MISC).sized(0.9F, 2.3F).eyeHeight(2.0F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.boss.LostStar>> LOST_STAR = register("lost_star",
            EntityType.Builder.<com.veilrealms.entity.boss.LostStar>of(com.veilrealms.entity.boss.LostStar::new, MobCategory.MISC).sized(1.2F, 1.2F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<ShadowClone>> SHADOW_CLONE = register("shadow_clone",
            EntityType.Builder.of(ShadowClone::new, MobCategory.MONSTER).sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(8).noSave());
    public static final DeferredHolder<EntityType<?>, EntityType<RealmCrystal>> REALM_CRYSTAL = register("realm_crystal",
            EntityType.Builder.of(RealmCrystal::new, MobCategory.MISC).sized(1.0F, 1.4F).clientTrackingRange(8).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<MoonBolt>> MOON_BOLT = register("moon_bolt",
            EntityType.Builder.<MoonBolt>of(MoonBolt::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(4).updateInterval(5));

    // above all realms
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.astra.Astra>> ASTRA = register("astra",
            EntityType.Builder.of(com.veilrealms.entity.astra.Astra::new, MobCategory.MONSTER).sized(1.0F, 3.1F).eyeHeight(2.6F).clientTrackingRange(12).updateInterval(1).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.astra.Velgria>> VELGRIA = register("velgria",
            EntityType.Builder.of(com.veilrealms.entity.astra.Velgria::new, MobCategory.MONSTER).sized(1.0F, 2.6F).eyeHeight(2.2F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.astra.Ravenna>> RAVENNA = register("ravenna",
            EntityType.Builder.of(com.veilrealms.entity.astra.Ravenna::new, MobCategory.MONSTER).sized(0.8F, 2.3F).eyeHeight(2.0F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.astra.Elysara>> ELYSARA = register("elysara",
            EntityType.Builder.of(com.veilrealms.entity.astra.Elysara::new, MobCategory.MONSTER).sized(0.8F, 2.3F).eyeHeight(2.0F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.astra.Seraphine>> SERAPHINE = register("seraphine",
            EntityType.Builder.of(com.veilrealms.entity.astra.Seraphine::new, MobCategory.MONSTER).sized(0.8F, 2.3F).eyeHeight(2.0F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.astra.AstralObject>> ASTRAL_OBJECT = register("astral_object",
            EntityType.Builder.<com.veilrealms.entity.astra.AstralObject>of(com.veilrealms.entity.astra.AstralObject::new, MobCategory.MISC).sized(1.3F, 1.9F).clientTrackingRange(10).updateInterval(2).noSave().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<com.veilrealms.entity.astra.AstralEcho>> ASTRAL_ECHO = register("astral_echo",
            EntityType.Builder.<com.veilrealms.entity.astra.AstralEcho>of(com.veilrealms.entity.astra.AstralEcho::new, MobCategory.MONSTER).sized(1.0F, 3.1F).eyeHeight(2.6F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune());

    // animals and dragons, see com.veilrealms.entity.wild
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.Mossback>> MOSSBACK = register("mossback",
            EntityType.Builder.of(Animals.Mossback::new, MobCategory.CREATURE).sized(1.3F, 1.2F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.Magpie>> MAGPIE = register("magpie",
            EntityType.Builder.of(Animals.Magpie::new, MobCategory.CREATURE).sized(0.5F, 0.6F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.HighlandElk>> HIGHLAND_ELK = register("highland_elk",
            EntityType.Builder.of(Animals.HighlandElk::new, MobCategory.CREATURE).sized(1.2F, 1.8F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.EmberFox>> EMBER_FOX = register("ember_fox",
            EntityType.Builder.of(Animals.EmberFox::new, MobCategory.CREATURE).sized(0.7F, 0.9F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.MagmaSnail>> MAGMA_SNAIL = register("magma_snail",
            EntityType.Builder.of(Animals.MagmaSnail::new, MobCategory.CREATURE).sized(0.9F, 1.0F).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.VoidRay>> VOID_RAY = register("void_ray",
            EntityType.Builder.of(Animals.VoidRay::new, MobCategory.CREATURE).sized(2.0F, 0.7F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.BlinkGecko>> BLINK_GECKO = register("blink_gecko",
            EntityType.Builder.of(Animals.BlinkGecko::new, MobCategory.CREATURE).sized(0.8F, 0.45F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.MoonHare>> MOON_HARE = register("moon_hare",
            EntityType.Builder.of(Animals.MoonHare::new, MobCategory.CREATURE).sized(0.55F, 0.75F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.LunarOwl>> LUNAR_OWL = register("lunar_owl",
            EntityType.Builder.of(Animals.LunarOwl::new, MobCategory.CREATURE).sized(0.6F, 1.1F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.FrostMammoth>> FROST_MAMMOTH = register("frost_mammoth",
            EntityType.Builder.of(Animals.FrostMammoth::new, MobCategory.CREATURE).sized(2.4F, 3.3F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.Penguin>> PENGUIN = register("penguin",
            EntityType.Builder.of(Animals.Penguin::new, MobCategory.CREATURE).sized(0.6F, 1.05F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.CloudSheep>> CLOUD_SHEEP = register("cloud_sheep",
            EntityType.Builder.of(Animals.CloudSheep::new, MobCategory.CREATURE).sized(1.1F, 1.3F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.SkyWhale>> SKY_WHALE = register("sky_whale",
            EntityType.Builder.of(Animals.SkyWhale::new, MobCategory.CREATURE).sized(3.6F, 3.2F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.BounceToad>> BOUNCE_TOAD = register("bounce_toad",
            EntityType.Builder.of(Animals.BounceToad::new, MobCategory.CREATURE).sized(1.7F, 1.6F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Animals.Glimmerfly>> GLIMMERFLY = register("glimmerfly",
            EntityType.Builder.of(Animals.Glimmerfly::new, MobCategory.CREATURE).sized(0.4F, 0.4F).clientTrackingRange(10));
    public static final Map<DragonBreed, DeferredHolder<EntityType<?>, EntityType<Drake>>> DRAGONS = new EnumMap<>(DragonBreed.class);
    public static final DeferredHolder<EntityType<?>, EntityType<DragonEgg>> DRAGON_EGG = register("dragon_egg",
            EntityType.Builder.<DragonEgg>of(DragonEgg::new, MobCategory.MISC).sized(0.75F, 0.95F).clientTrackingRange(8).updateInterval(4).fireImmune());

    static {
        for (DragonBreed breed : DragonBreed.values()) {
            var type = EntityType.Builder.<Drake>of((t, level) -> new Drake(t, level, breed), MobCategory.CREATURE).sized(2.6F, 2.4F).eyeHeight(2.2F).clientTrackingRange(12).updateInterval(2);
            if (breed == DragonBreed.EMBER) type.fireImmune();
            DRAGONS.put(breed, register(breed.getSerializedName() + "_dragon", type));
        }
    }

    /** All animals and dragons, world by world, the dragon of each world last. */
    public static List<DeferredHolder<EntityType<?>, ? extends EntityType<? extends Beast>>> beasts() {
        return List.of(MOSSBACK, MAGPIE, HIGHLAND_ELK, DRAGONS.get(DragonBreed.VERDANT), EMBER_FOX, MAGMA_SNAIL, DRAGONS.get(DragonBreed.EMBER), VOID_RAY, BLINK_GECKO, DRAGONS.get(DragonBreed.ASTRAL),
                MOON_HARE, LUNAR_OWL, DRAGONS.get(DragonBreed.LUNAR), FROST_MAMMOTH, PENGUIN, DRAGONS.get(DragonBreed.RIME), CLOUD_SHEEP, SKY_WHALE, DRAGONS.get(DragonBreed.STORM), BOUNCE_TOAD, GLIMMERFLY, DRAGONS.get(DragonBreed.SPORE));
    }
    private static <T extends net.minecraft.world.entity.Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(String name, EntityType.Builder<T> builder) {
        return ENTITIES.register(name, () -> builder.build(Veilrealms.id(name).toString()));
    }

    @SubscribeEvent
    static void attributes(EntityAttributeCreationEvent event) {
        event.put(SHADE.get(), Shade.attributes().build());
        event.put(GRAVEBOUND_KNIGHT.get(), GraveboundKnight.attributes().build());
        event.put(RIMEBOUND.get(), FrozenMob.Rimebound.attributes().build());
        event.put(FROST_WRAITH.get(), FrozenMob.FrostWraith.attributes().build());
        event.put(FROST_GIANT.get(), FrozenMob.FrostGiant.attributes().build());
        event.put(ZEPHYR.get(), SkyMob.Zephyr.attributes().build());
        event.put(STORMHAWK.get(), SkyMob.Stormhawk.attributes().build());
        event.put(TEMPLE_SENTINEL.get(), SkyMob.TempleSentinel.attributes().build());
        event.put(SPORELING.get(), FungalMob.Sporeling.attributes().build());
        event.put(DUSK_BEETLE.get(), FungalMob.DuskBeetle.attributes().build());
        event.put(MYCONID.get(), FungalMob.Myconid.attributes().build());
        event.put(HOLLOW_KING.get(), HollowKing.attributes().build());
        event.put(MOONFANG_ALPHA.get(), MoonfangAlpha.attributes().build());
        event.put(SILK_MATRON.get(), SilkMatron.attributes().build());
        event.put(CRAG_COLOSSUS.get(), CragColossus.attributes().build());
        event.put(PALE_SEER.get(), PaleSeer.attributes().build());
        event.put(ICY_MONKEY.get(), IcyMonkey.attributes().build());
        event.put(FROZEN_SORCERER.get(), FrozenSorcerer.attributes().build());
        event.put(YETI.get(), Yeti.attributes().build());
        event.put(VECH.get(), Vech.attributes().build());
        event.put(FROST_GHOST.get(), FrostGhost.attributes().build());
        event.put(TORNADO_WITCH.get(), TornadoWitch.attributes().build());
        event.put(GHASTANIOUS.get(), Ghastanious.attributes().build());
        event.put(DRAGOON.get(), Dragoon.attributes().build());
        event.put(DARK_ANGEL.get(), DarkAngel.attributes().build());
        event.put(HELL_THRALL.get(), HellThrall.attributes().build());
        event.put(FALLEN_ONE.get(), FallenOne.attributes().build());
        event.put(SANCTUARY.get(), Sanctuary.attributes().build());
        event.put(BOSS_ECHO.get(), BossEcho.attributes().build());
        event.put(STORM_CRYSTAL.get(), StormCrystal.attributes().build());
        event.put(MAGICIAN.get(), com.veilrealms.entity.boss.Magician.attributes().build());
        event.put(SHADOW_SHARK.get(), com.veilrealms.entity.boss.ShadowShark.attributes().build());
        event.put(HYDRA.get(), com.veilrealms.entity.boss.Hydra.attributes().build());
        event.put(FORSAKEN_KNIGHT.get(), com.veilrealms.entity.boss.ForsakenKnight.attributes().build());
        event.put(FALLEN_KNIGHT.get(), com.veilrealms.entity.boss.FallenKnight.attributes().build());
        event.put(PHANTOM_GHOST.get(), com.veilrealms.entity.boss.PhantomGhost.attributes().build());
        event.put(PHANTOM_MATRIX.get(), com.veilrealms.entity.boss.PhantomMatrix.attributes().build());
        event.put(TRAVELER.get(), com.veilrealms.entity.Traveler.attributes().build());
        event.put(ELDERTHORN.get(), com.veilrealms.entity.semi.Elderthorn.attributes().build());
        event.put(CINDERHORN.get(), com.veilrealms.entity.semi.Cinderhorn.attributes().build());
        event.put(STARLESS.get(), com.veilrealms.entity.semi.Starless.attributes().build());
        event.put(LANTERN_KEEPER.get(), com.veilrealms.entity.semi.LanternKeeper.attributes().build());
        event.put(RIMECLAW.get(), com.veilrealms.entity.semi.Rimeclaw.attributes().build());
        event.put(SKYLASH.get(), com.veilrealms.entity.semi.Skylash.attributes().build());
        event.put(SPOREMOTHER.get(), com.veilrealms.entity.semi.Sporemother.attributes().build());
        event.put(ASTRA.get(), com.veilrealms.entity.astra.Astra.attributes().build());
        event.put(VELGRIA.get(), com.veilrealms.entity.astra.Velgria.attributes().build());
        event.put(RAVENNA.get(), com.veilrealms.entity.astra.Ravenna.attributes().build());
        event.put(ELYSARA.get(), com.veilrealms.entity.astra.Elysara.attributes().build());
        event.put(SERAPHINE.get(), com.veilrealms.entity.astra.Seraphine.attributes().build());
        event.put(ASTRAL_ECHO.get(), com.veilrealms.entity.astra.AstralEcho.attributes().build());
        event.put(PANDEA.get(), Pandea.attributes().build());
        event.put(JENIVIA.get(), Jenivia.attributes().build());
        event.put(BABY_DRAGON.get(), BabyDragon.attributes().build());
        event.put(VOID.get(), TheVoid.attributes().build());
        event.put(SHADOW_MASK.get(), com.veilrealms.entity.boss.ShadowMask.attributes().build());
        event.put(NIGHT_STALKER.get(), com.veilrealms.entity.boss.NightStalker.attributes().build());
        event.put(SHADOW_CLONE.get(), ShadowClone.attributes().build());
        event.put(REALM_CRYSTAL.get(), RealmCrystal.attributes().build());
        event.put(MOSSBACK.get(), Beast.stats(40, 0.16, 2).build());
        event.put(MAGPIE.get(), Beast.stats(12, 0.25, 1).build());
        event.put(HIGHLAND_ELK.get(), Beast.stats(44, 0.30, 4).build());
        event.put(EMBER_FOX.get(), Beast.stats(32, 0.32, 6).build());
        event.put(MAGMA_SNAIL.get(), Beast.stats(26, 0.11, 1).build());
        event.put(VOID_RAY.get(), Beast.stats(60, 0.2, 2).build());
        event.put(BLINK_GECKO.get(), Beast.stats(16, 0.3, 1).build());
        event.put(MOON_HARE.get(), Beast.stats(12, 0.32, 1).build());
        event.put(LUNAR_OWL.get(), Beast.stats(18, 0.25, 2).build());
        event.put(FROST_MAMMOTH.get(), Beast.stats(140, 0.21, 10).build());
        event.put(PENGUIN.get(), Beast.stats(18, 0.2, 1).build());
        event.put(CLOUD_SHEEP.get(), Beast.stats(18, 0.2, 1).build());
        event.put(SKY_WHALE.get(), Beast.stats(220, 0.2, 4).build());
        event.put(BOUNCE_TOAD.get(), Beast.stats(56, 0.22, 5).build());
        event.put(GLIMMERFLY.get(), Beast.stats(4, 0.2, 1).build());
        DRAGONS.forEach((breed, type) -> event.put(type.get(), Beast.stats(breed.health, 0.27, breed.bite).add(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 4).add(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE, 0.8).build()));
    }

    @SubscribeEvent
    static void placements(RegisterSpawnPlacementsEvent event) {
        for (EntityType<? extends Monster> type : List.of(SHADE.get(), GRAVEBOUND_KNIGHT.get(), RIMEBOUND.get(), FROST_WRAITH.get(), FROST_GIANT.get(), SPORELING.get(), DUSK_BEETLE.get(), MYCONID.get())) {
            event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

    @SubscribeEvent
    static void beastPlacements(RegisterSpawnPlacementsEvent event) {
        for (var type : beasts()) event.register(type.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Beast::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    @SubscribeEvent
    static void skyPlacements(RegisterSpawnPlacementsEvent event) {
        for (EntityType<? extends SkyMob> type : List.of(ZEPHYR.get(), STORMHAWK.get(), TEMPLE_SENTINEL.get())) {
            event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, SkyMob::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

    private ModEntities() {}
}