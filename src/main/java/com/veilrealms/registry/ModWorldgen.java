package com.veilrealms.registry;

import com.veilrealms.Veilrealms;
import com.veilrealms.world.BlightedCrownPiece;
import com.veilrealms.world.BlightedCrownStructure;
import com.veilrealms.world.BoulderFeature;
import com.veilrealms.world.CastlePiece;
import com.veilrealms.world.CastleStructure;
import com.veilrealms.world.CavernPiece;
import com.veilrealms.world.CavernStructure;
import com.veilrealms.world.CryptPiece;
import com.veilrealms.world.EmberKeepPiece;
import com.veilrealms.world.EmberKeepStructure;
import com.veilrealms.world.ExilePiece;
import com.veilrealms.world.FrozenLairPiece;
import com.veilrealms.world.FrozenLairStructure;
import com.veilrealms.world.FrozenRuinPiece;
import com.veilrealms.world.FrozenRuinStructure;
import com.veilrealms.world.FungalRuinPiece;
import com.veilrealms.world.FungalRuinStructure;
import com.veilrealms.world.GiantHallPiece;
import com.veilrealms.world.GiantHallsStructure;
import com.veilrealms.world.GiantMushroomFeature;
import com.veilrealms.world.HollowCryptStructure;
import com.veilrealms.world.CloudBankFeature;
import com.veilrealms.world.PondFeature;
import com.veilrealms.world.RiftTemplePiece;
import com.veilrealms.world.RiftTempleStructure;
import com.veilrealms.world.SkyLairPiece;
import com.veilrealms.world.SkyLairStructure;
import com.veilrealms.world.SkyRuinPiece;
import com.veilrealms.world.SkyRuinStructure;
import com.veilrealms.world.SpireFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModWorldgen {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Veilrealms.MODID);
    public static final DeferredRegister<net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType<?>> PLACEMENTS = DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, Veilrealms.MODID);
    public static final DeferredHolder<net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType<?>, net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType<com.veilrealms.world.ApartPlacement>> APART =
            PLACEMENTS.register("apart", () -> () -> com.veilrealms.world.ApartPlacement.CODEC);
    public static final DeferredRegister<StructurePieceType> PIECE_TYPES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Veilrealms.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<HollowCryptStructure>> HOLLOW_CRYPT =
            STRUCTURE_TYPES.register("hollow_crypt", () -> () -> HollowCryptStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CRYPT_PIECE =
            PIECE_TYPES.register("crypt_piece", () -> (StructurePieceType.ContextlessType) CryptPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<CavernStructure>> CAVERN =
            STRUCTURE_TYPES.register("cavern", () -> () -> CavernStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CAVERN_PIECE =
            PIECE_TYPES.register("cavern_piece", () -> (StructurePieceType.ContextlessType) CavernPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<GiantHallsStructure>> GIANT_HALLS =
            STRUCTURE_TYPES.register("giant_halls", () -> () -> GiantHallsStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> GIANT_HALL_PIECE =
            PIECE_TYPES.register("giant_hall_piece", () -> (StructurePieceType.ContextlessType) GiantHallPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<CastleStructure>> CASTLE =
            STRUCTURE_TYPES.register("castle", () -> () -> CastleStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CASTLE_PIECE =
            PIECE_TYPES.register("castle_piece", () -> (StructurePieceType.ContextlessType) CastlePiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<EmberKeepStructure>> EMBER_KEEP =
            STRUCTURE_TYPES.register("ember_keep", () -> () -> EmberKeepStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> EMBER_KEEP_PIECE =
            PIECE_TYPES.register("ember_keep_piece", () -> (StructurePieceType.ContextlessType) EmberKeepPiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> EXILE_PIECE =
            PIECE_TYPES.register("exile_piece", () -> (StructurePieceType.ContextlessType) ExilePiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<FrozenRuinStructure>> FROZEN_RUIN =
            STRUCTURE_TYPES.register("frozen_ruin", () -> () -> FrozenRuinStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> FROZEN_RUIN_PIECE =
            PIECE_TYPES.register("frozen_ruin_piece", () -> (StructurePieceType.ContextlessType) FrozenRuinPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<FrozenLairStructure>> FROZEN_LAIR =
            STRUCTURE_TYPES.register("frozen_lair", () -> () -> FrozenLairStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> FROZEN_LAIR_PIECE =
            PIECE_TYPES.register("frozen_lair_piece", () -> (StructurePieceType.ContextlessType) FrozenLairPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<RiftTempleStructure>> RIFT_TEMPLE =
            STRUCTURE_TYPES.register("rift_temple", () -> () -> RiftTempleStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> RIFT_TEMPLE_PIECE =
            PIECE_TYPES.register("rift_temple_piece", () -> (StructurePieceType.ContextlessType) RiftTemplePiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<SkyRuinStructure>> SKY_RUIN =
            STRUCTURE_TYPES.register("sky_ruin", () -> () -> SkyRuinStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> SKY_RUIN_PIECE =
            PIECE_TYPES.register("sky_ruin_piece", () -> (StructurePieceType.ContextlessType) SkyRuinPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<SkyLairStructure>> SKY_LAIR =
            STRUCTURE_TYPES.register("sky_lair", () -> () -> SkyLairStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> SKY_LAIR_PIECE =
            PIECE_TYPES.register("sky_lair_piece", () -> (StructurePieceType.ContextlessType) SkyLairPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<BlightedCrownStructure>> BLIGHTED_CROWN =
            STRUCTURE_TYPES.register("blighted_crown", () -> () -> BlightedCrownStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> BLIGHTED_CROWN_PIECE =
            PIECE_TYPES.register("blighted_crown_piece", () -> (StructurePieceType.ContextlessType) BlightedCrownPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<FungalRuinStructure>> FUNGAL_RUIN =
            STRUCTURE_TYPES.register("fungal_ruin", () -> () -> FungalRuinStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> FUNGAL_RUIN_PIECE =
            PIECE_TYPES.register("fungal_ruin_piece", () -> (StructurePieceType.ContextlessType) FungalRuinPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<com.veilrealms.world.FungalLairStructure>> FUNGAL_LAIR =
            STRUCTURE_TYPES.register("fungal_lair", () -> () -> com.veilrealms.world.FungalLairStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> FUNGAL_LAIR_PIECE =
            PIECE_TYPES.register("fungal_lair_piece", () -> (StructurePieceType.ContextlessType) com.veilrealms.world.FungalLairPiece::new);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> FORT_PIECE =
            PIECE_TYPES.register("fort_piece", () -> (StructurePieceType.ContextlessType) com.veilrealms.world.FortPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<com.veilrealms.world.TrialStructure>> TRIAL =
            STRUCTURE_TYPES.register("trial", () -> () -> com.veilrealms.world.TrialStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> TRIAL_PIECE =
            PIECE_TYPES.register("trial_piece", () -> (StructurePieceType.ContextlessType) com.veilrealms.world.TrialPiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CAMP_PIECE =
            PIECE_TYPES.register("camp_piece", () -> (StructurePieceType.ContextlessType) com.veilrealms.world.CampPiece::new);

    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Veilrealms.MODID);
    public static final DeferredHolder<Feature<?>, SpireFeature> SPIRE = FEATURES.register("spire", SpireFeature::new);

    public static final DeferredHolder<Feature<?>, CloudBankFeature> CLOUD_BANK = FEATURES.register("cloud_bank", () -> new CloudBankFeature(net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, PondFeature> POND = FEATURES.register("pond", PondFeature::new);

    public static final DeferredHolder<Feature<?>, com.veilrealms.world.DragonNestFeature> DRAGON_NEST = FEATURES.register("dragon_nest", com.veilrealms.world.DragonNestFeature::new);
    public static final DeferredHolder<Feature<?>, BoulderFeature> BOULDER = FEATURES.register("boulder", BoulderFeature::new);

    public static final DeferredHolder<Feature<?>, GiantMushroomFeature> GIANT_MUSHROOM = FEATURES.register("giant_mushroom", GiantMushroomFeature::new);

    private ModWorldgen() {}
}