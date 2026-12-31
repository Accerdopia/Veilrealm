package com.veilrealms.registry;

import com.veilrealms.Veilrealms;
import com.veilrealms.accessory.AccessoryItem;
import com.veilrealms.accessory.AccessoryItem.Bonus;
import com.veilrealms.accessory.AccessoryItem.Kind;
import com.veilrealms.item.ManaFlaskItem;
import com.veilrealms.item.RelicArmor;
import com.veilrealms.item.RelicItem;
import com.veilrealms.item.RelicSword;
import com.veilrealms.item.Relics;
import com.veilrealms.item.BananaItem;
import com.veilrealms.item.ElementSwordItem;
import com.veilrealms.item.HollowBladeItem;
import com.veilrealms.item.IcyScytheItem;
import com.veilrealms.item.InfernoDaggerItem;
import com.veilrealms.item.MoonDustItem;
import com.veilrealms.item.BossEncyclopediaItem;
import com.veilrealms.item.MoonweaveStaffItem;
import com.veilrealms.item.RealmKeyItem;
import com.veilrealms.item.SetArmorItem;
import com.veilrealms.item.SkysailItem;
import com.veilrealms.item.SpellTomeItem;
import com.veilrealms.magic.Spell;
import com.veilrealms.realm.Realm;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Veilrealms.MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Veilrealms.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Veilrealms.MODID);

    // materials
    public static final DeferredItem<Item> RAW_MOONSILVER = ITEMS.registerSimpleItem("raw_moonsilver");
    public static final DeferredItem<Item> MOONSILVER_INGOT = ITEMS.registerSimpleItem("moonsilver_ingot");
    public static final DeferredItem<MoonDustItem> MOON_DUST = ITEMS.registerItem("moon_dust", MoonDustItem::new);
    public static final DeferredItem<Item> CRYPT_SIGIL = ITEMS.registerSimpleItem("crypt_sigil", new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> HOLLOW_CROWN_SHARD = ITEMS.registerSimpleItem("hollow_crown_shard", new Item.Properties().rarity(Rarity.EPIC).fireResistant());

    // keys and magic
    public static final DeferredItem<RealmKeyItem> MOONLIT_KEY = ITEMS.registerItem("moonlit_key", p -> new RealmKeyItem(Realm.MOONLIT, p),
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    /** Made from the Hollow King's crown: the way to the next realm leads past the final boss of this one. */
    public static final DeferredItem<RealmKeyItem> FROZEN_KEY = ITEMS.registerItem("frozen_key", p -> new RealmKeyItem(Realm.FROZEN, p),
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<Item> EMBER_HEART = ITEMS.registerSimpleItem("ember_heart", new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    /** Made from the heart of the dragon Jenivia. */
    public static final DeferredItem<RealmKeyItem> SKY_KEY = ITEMS.registerItem("sky_key", p -> new RealmKeyItem(Realm.SKY, p), new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<SkysailItem> SKYSAIL = ITEMS.registerItem("skysail", SkysailItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RIFT_CORE = ITEMS.registerSimpleItem("rift_core", new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    /** Made from the core that kept Void in this world. */
    public static final DeferredItem<RealmKeyItem> FUNGAL_KEY = ITEMS.registerItem("fungal_key", p -> new RealmKeyItem(Realm.FUNGAL, p), new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<Item> PLAGUE_HEART = ITEMS.registerSimpleItem("plague_heart", new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<BananaItem> BANANA = ITEMS.registerItem("banana", BananaItem::new, new Item.Properties().stacksTo(16));
    public static final DeferredItem<IcyScytheItem> ICY_SCYTHE = ITEMS.registerItem("icy_scythe", IcyScytheItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** From the wings of the Dark Angel. */
    public static final DeferredItem<Item> BLACK_FEATHER = ITEMS.registerSimpleItem("black_feather", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<MoonweaveStaffItem> MOONWEAVE_STAFF = ITEMS.registerItem("moonweave_staff", MoonweaveStaffItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<SpellTomeItem> TOME_SHADOW_STEP = ITEMS.registerItem("tome_shadow_step", p -> new SpellTomeItem(Spell.SHADOW_STEP, p),
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<SpellTomeItem> TOME_LUNAR_WARD = ITEMS.registerItem("tome_lunar_ward", p -> new SpellTomeItem(Spell.LUNAR_WARD, p),
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    public static final DeferredItem<BossEncyclopediaItem> BOSS_ENCYCLOPEDIA = ITEMS.registerItem("boss_encyclopedia", BossEncyclopediaItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.veilrealms.item.AstralSigilItem> ASTRAL_SIGIL = ITEMS.registerItem("astral_sigil", com.veilrealms.item.AstralSigilItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    // animals and dragons
    public static final DeferredItem<com.veilrealms.item.BeastJournalItem> BEAST_JOURNAL = ITEMS.registerItem("beast_journal", com.veilrealms.item.BeastJournalItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.veilrealms.item.VeilMapItem> VEIL_MAP = ITEMS.registerItem("veil_map", com.veilrealms.item.VeilMapItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.veilrealms.item.BeastWhistleItem> BEAST_WHISTLE = ITEMS.registerItem("beast_whistle", com.veilrealms.item.BeastWhistleItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> DRAGON_SADDLE = ITEMS.registerSimpleItem("dragon_saddle", new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> DRAGON_SCALE = ITEMS.registerSimpleItem("dragon_scale", new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredItem<com.veilrealms.item.GlimmerBottleItem> GLIMMER_BOTTLE = ITEMS.registerItem("glimmer_bottle", com.veilrealms.item.GlimmerBottleItem::new, new Item.Properties().stacksTo(16));

    static {
        ITEMS.registerItem("iron_dragon_armor", p -> new com.veilrealms.item.DragonArmorItem(0xFFE2E4EA, 8, 0, p));
        ITEMS.registerItem("moonsilver_dragon_armor", p -> new com.veilrealms.item.DragonArmorItem(0xFFA9C6FF, 12, 2, p));
        ITEMS.registerItem("diamond_dragon_armor", p -> new com.veilrealms.item.DragonArmorItem(0xFF5FE8DC, 15, 4, p));
        for (var breed : com.veilrealms.entity.wild.DragonBreed.values()) {
            // whoever eats it feels for a moment what the rider of that dragon feels
            var gift = switch (breed) {
                case VERDANT -> new MobEffectInstance(MobEffects.REGENERATION, 100);
                case EMBER -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400);
                case ASTRAL -> new MobEffectInstance(MobEffects.SLOW_FALLING, 200);
                case LUNAR -> new MobEffectInstance(MobEffects.NIGHT_VISION, 600);
                case RIME -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200);
                case STORM -> new MobEffectInstance(MobEffects.DIG_SPEED, 400);
                case SPORE -> new MobEffectInstance(MobEffects.ABSORPTION, 400);
            };
            ITEMS.registerItem(breed.fruit, p -> new net.minecraft.world.item.ItemNameBlockItem(breed.bush(), p), new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationModifier(0.4F).alwaysEdible().effect(() -> new MobEffectInstance(gift), 1).build()));
            ITEMS.registerItem(breed.getSerializedName() + "_egg", p -> new com.veilrealms.item.DragonEggItem(breed, p), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
        }
    }

    public static final DeferredItem<Item> BLANK_TOME = ITEMS.registerSimpleItem("blank_tome");
    public static final DeferredItem<Item> MOONWEAVE_CLOTH = ITEMS.registerSimpleItem("moonweave_cloth");

    static {
        for (Spell spell : new Spell[] {Spell.GLACIAL_LANCE, Spell.FROST_NOVA, Spell.CHAIN_LIGHTNING, Spell.GALE_LEAP, Spell.SPORE_BURST, Spell.LIFE_BLOOM}) {
            ITEMS.registerItem("tome_" + spell.getSerializedName(), p -> new SpellTomeItem(spell, p), new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
        }
        staff("frostite_staff", Bonus.add(ModAttributes.SPELL_POWER, 0.15), Bonus.add(ModAttributes.MAGIC_PROTECTION, 0.08));
        staff("stormite_staff", Bonus.add(ModAttributes.SPELL_POWER, 0.30));
        staff("sporite_staff", Bonus.add(ModAttributes.SPELL_POWER, 0.15), Bonus.add(ModAttributes.MANA_REGEN, 2));
    }

    // what the semi-bosses leave behind; spells need it to rise (see Mastery)
    static {
        for (String essence : new String[] {"thornheart", "cinder_core", "starless_eye", "keepers_flame", "rimeclaw_shell", "storm_plume", "living_spore"}) {
            ITEMS.registerSimpleItem(essence, new Item.Properties().rarity(Rarity.RARE).fireResistant());
        }
    }

    // the three elemental gems: gear on the level of diamond, each with its own strength (see ArmorStats and SetBonuses)
    public static final GearSet FROSTITE = GearSet.create("frostite", 9, -2.4F, 8, 1700, new int[] {3, 6, 8, 3}, 2.5F, 0.05F,
            (tier, p) -> new ElementSwordItem(tier, () -> new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), p));
    public static final GearSet STORMITE = GearSet.create("stormite", 8, -2.0F, 8.5F, 1850, new int[] {3, 6, 8, 3}, 2.75F, 0.05F, SwordItem::new);
    public static final GearSet SPORITE = GearSet.create("sporite", 10, -2.4F, 9, 2031, new int[] {3, 6, 8, 3}, 3.0F, 0.1F,
            (tier, p) -> new ElementSwordItem(tier, () -> new MobEffectInstance(MobEffects.POISON, 80, 1), p));

    /** The mage's robes: little armour, the most magic. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ARCANE_ARMOR = GearSet.armor("arcane", new String[] {"boots", "leggings", "robe", "hood"},
            new int[] {2, 4, 5, 2}, 0, 0, 24, () -> Ingredient.of(MOONWEAVE_CLOTH.get()));

    static {
        accessory("moonsilver_ring", Kind.RING, Rarity.UNCOMMON, Bonus.add(ModAttributes.MAX_MANA, 25));
        accessory("frostite_ring", Kind.RING, Rarity.RARE, Bonus.add(ModAttributes.MAGIC_PROTECTION, 0.06));
        accessory("stormite_ring", Kind.RING, Rarity.RARE, Bonus.add(ModAttributes.SPELL_POWER, 0.10));
        accessory("sporite_ring", Kind.RING, Rarity.RARE, Bonus.add(Attributes.MAX_HEALTH, 2));
        accessory("moonsilver_amulet", Kind.AMULET, Rarity.UNCOMMON, Bonus.add(ModAttributes.MAX_MANA, 20), Bonus.add(ModAttributes.MANA_REGEN, 1.5));
        accessory("frostite_amulet", Kind.AMULET, Rarity.RARE, Bonus.add(ModAttributes.MAGIC_PROTECTION, 0.10), Bonus.percent(Attributes.BURNING_TIME, -0.5));
        accessory("stormite_amulet", Kind.AMULET, Rarity.RARE, Bonus.add(ModAttributes.SPELL_POWER, 0.15), Bonus.percent(Attributes.ATTACK_SPEED, 0.05));
        accessory("sporite_amulet", Kind.AMULET, Rarity.RARE, Bonus.add(Attributes.MAX_HEALTH, 4), Bonus.add(ModAttributes.MANA_REGEN, 0.5));
        accessory("windstep_charm", Kind.CHARM, Rarity.RARE, Bonus.percent(Attributes.MOVEMENT_SPEED, 0.10), Bonus.add(Attributes.STEP_HEIGHT, 0.5), Bonus.add(Attributes.SAFE_FALL_DISTANCE, 4));
        accessory("stoneheart_charm", Kind.CHARM, Rarity.RARE, Bonus.add(Attributes.ARMOR, 2), Bonus.add(Attributes.KNOCKBACK_RESISTANCE, 0.3));
        accessory("astral_heart", Kind.CHARM, Rarity.EPIC, Bonus.add(ModAttributes.MAX_MANA, 100), Bonus.add(ModAttributes.SPELL_POWER, 0.35), Bonus.add(ModAttributes.MAGIC_PROTECTION, 0.10), Bonus.add(Attributes.MAX_HEALTH, 4));
        accessory("hollow_heart", Kind.CHARM, Rarity.EPIC, Bonus.add(ModAttributes.MAX_MANA, 50), Bonus.add(ModAttributes.SPELL_POWER, 0.20), Bonus.add(ModAttributes.MAGIC_PROTECTION, 0.05));
    }

    // swords by realm: moonsilver 6.5, Hollow Blade 8, frostite 9, stormite 8 but faster, sporite 10, Astra's blade 11
    public static final Tier MOONSILVER = new SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 900, 7.5F, 2.5F, 20, () -> Ingredient.of(MOONSILVER_INGOT.get()));
    public static final Tier HOLLOW = new SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1800, 8.0F, 4.0F, 18, () -> Ingredient.of(MOONSILVER_INGOT.get()));

    public static final DeferredItem<SwordItem> MOONSILVER_SWORD = ITEMS.registerItem("moonsilver_sword",
            p -> new SwordItem(MOONSILVER, p.attributes(SwordItem.createAttributes(MOONSILVER, 3, -2.4F))));
    public static final DeferredItem<PickaxeItem> MOONSILVER_PICKAXE = ITEMS.registerItem("moonsilver_pickaxe",
            p -> new PickaxeItem(MOONSILVER, p.attributes(PickaxeItem.createAttributes(MOONSILVER, 1.0F, -2.8F))));
    public static final DeferredItem<AxeItem> MOONSILVER_AXE = ITEMS.registerItem("moonsilver_axe",
            p -> new AxeItem(MOONSILVER, p.attributes(AxeItem.createAttributes(MOONSILVER, 5.5F, -3.0F))));
    public static final DeferredItem<ShovelItem> MOONSILVER_SHOVEL = ITEMS.registerItem("moonsilver_shovel",
            p -> new ShovelItem(MOONSILVER, p.attributes(ShovelItem.createAttributes(MOONSILVER, 1.5F, -3.0F))));
    public static final DeferredItem<HoeItem> MOONSILVER_HOE = ITEMS.registerItem("moonsilver_hoe",
            p -> new HoeItem(MOONSILVER, p.attributes(HoeItem.createAttributes(MOONSILVER, -2.5F, -0.5F))));
    public static final DeferredItem<HollowBladeItem> HOLLOW_BLADE = ITEMS.registerItem("hollow_blade",
            p -> new HollowBladeItem(HOLLOW, p.rarity(Rarity.EPIC).fireResistant().attributes(SwordItem.createAttributes(HOLLOW, 3, -2.4F))));
    /** For whoever has beaten everything: 11 damage, and the stars. */
    public static final Tier ASTRAL = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2600, 9.0F, 5.0F, 22, () -> Ingredient.of(net.minecraft.world.item.Items.NETHER_STAR));
    public static final DeferredItem<com.veilrealms.item.AstralBladeItem> ASTRAL_BLADE = ITEMS.registerItem("astral_blade",
            p -> new com.veilrealms.item.AstralBladeItem(ASTRAL, p.rarity(Rarity.EPIC).fireResistant().attributes(SwordItem.createAttributes(ASTRAL, 5, -2.4F))));

    // weapons of the lesser bosses: each a little below or above the swords of its realm, each with a power of its own
    static {
        relicSword("moonfang_sabre", 5, 2.0, 1100, Rarity.RARE, Relics::bite, new Relics.Power(25, 300, Relics::howl));
        relicSword("silk_rapier", 5, 2.2, 1000, Rarity.RARE, Relics::stick, new Relics.Power(20, 100, Relics::web), Bonus.add(Attributes.ENTITY_INTERACTION_RANGE, 0.75));
        relicSword("cragbreaker", 13, 0.9, 1600, Rarity.RARE, null, new Relics.Power(25, 80, Relics::slam), Bonus.add(Attributes.ENTITY_INTERACTION_RANGE, 0.5));
        relicSword("avalanche", 11, 1.2, 1800, Rarity.EPIC, Relics::chill, new Relics.Power(25, 80, Relics::roll));
        relicSword("tempest_edge", 6.5, 1.9, 1850, Rarity.EPIC, Relics::spark, new Relics.Power(30, 100, Relics::thunder));
        relicSword("nightwing_blade", 8, 1.8, 1900, Rarity.EPIC, null, new Relics.Power(25, 60, Relics::feathers));
        relicSword("tidefang", 8.5, 1.7, 2000, Rarity.EPIC, Relics::hunt, new Relics.Power(25, 100, Relics::undertow));
        relicSword("forsaken_greatsword", 15, 1.05, 2200, Rarity.EPIC, null, new Relics.Power(30, 70, Relics::wave), Bonus.add(Attributes.ENTITY_INTERACTION_RANGE, 0.75));

        relic("seers_orb", Rarity.RARE, 15, 200, Relics::reveal);
        relic("moon_hourglass", Rarity.EPIC, 0, 900, Relics::rewind);
        relic("storm_fan", Rarity.EPIC, 30, 120, Relics::whirlwind);
        relic("wild_card", Rarity.EPIC, 25, 60, Relics::draw);
        relic("hydra_skull", Rarity.EPIC, 35, 100, Relics::spit);
        relic("pocket_rift", Rarity.EPIC, 40, 200, Relics::rift);
        ITEMS.registerItem("mana_flask", ManaFlaskItem::new, new Item.Properties().stacksTo(16));
    }

    // single pieces of armour from the bosses, about as strong as the gems of their realm; what they add is in ArmorStats
    public static final DeferredItem<RelicArmor> FROSTLEAP_BOOTS = relicArmor("frostleap_boots", RelicArmor.Gift.STATS, ArmorItem.Type.BOOTS, 3, 2.5F, 0.05F, 36);
    public static final DeferredItem<RelicArmor> BLOODFROST_LEGGINGS = relicArmor("bloodfrost_leggings", RelicArmor.Gift.DRAIN, ArmorItem.Type.LEGGINGS, 6, 2.5F, 0.05F, 38);
    public static final DeferredItem<RelicArmor> DRAGONFIRE_CHESTPLATE = relicArmor("dragonfire_chestplate", RelicArmor.Gift.FIRE, ArmorItem.Type.CHESTPLATE, 8, 3, 0.1F, 42);
    public static final DeferredItem<RelicArmor> FALLEN_WINGS = relicArmor("fallen_wings", RelicArmor.Gift.WINGS, ArmorItem.Type.CHESTPLATE, 6, 2, 0, 42);
    public static final DeferredItem<RelicArmor> PANDEAS_MASK = relicArmor("pandeas_mask", RelicArmor.Gift.SHADOW, ArmorItem.Type.HELMET, 3, 3, 0.05F, 44);

    /** Armageddon's own: less damage than the other blades of its level, but twice as fast. */
    public static final DeferredItem<InfernoDaggerItem> INFERNO_DAGGER = ITEMS.registerItem("inferno_dagger",
            p -> new InfernoDaggerItem(HOLLOW, p.rarity(Rarity.EPIC).fireResistant().attributes(SwordItem.createAttributes(HOLLOW, 1, -1.4F))));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> MOONSILVER_ARMOR = ARMOR_MATERIALS.register("moonsilver", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                m.put(ArmorItem.Type.BOOTS, 3);
                m.put(ArmorItem.Type.LEGGINGS, 5);
                m.put(ArmorItem.Type.CHESTPLATE, 7);
                m.put(ArmorItem.Type.HELMET, 3);
                m.put(ArmorItem.Type.BODY, 7);
            }), 20, SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(MOONSILVER_INGOT.get()),
            List.of(new ArmorMaterial.Layer(Veilrealms.id("moonsilver"))), 1.0F, 0.0F));

    public static final DeferredItem<ArmorItem> MOONSILVER_HELMET = armor("moonsilver_helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> MOONSILVER_CHESTPLATE = armor("moonsilver_chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> MOONSILVER_LEGGINGS = armor("moonsilver_leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> MOONSILVER_BOOTS = armor("moonsilver_boots", ArmorItem.Type.BOOTS);

    static {
        for (var holder : ModBlocks.BLOCKS.getEntries()) {
            if (holder.getId().getPath().endsWith("_portal") || holder.getId().getPath().endsWith("_bush")) continue; // a bush is planted with its fruit
            ITEMS.registerSimpleBlockItem((DeferredBlock<? extends Block>) holder);
        }
        ITEMS.registerItem("shade_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.SHADE, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("gravebound_knight_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.GRAVEBOUND_KNIGHT, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("rimebound_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.RIMEBOUND, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("frost_wraith_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.FROST_WRAITH, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("frost_giant_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.FROST_GIANT, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("zephyr_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.ZEPHYR, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("stormhawk_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.STORMHAWK, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("temple_sentinel_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.TEMPLE_SENTINEL, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("sporeling_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.SPORELING, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("dusk_beetle_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.DUSK_BEETLE, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("myconid_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.MYCONID, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("hollow_king_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.HOLLOW_KING, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("moonfang_alpha_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.MOONFANG_ALPHA, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("silk_matron_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.SILK_MATRON, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("crag_colossus_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.CRAG_COLOSSUS, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("pale_seer_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.PALE_SEER, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("icy_monkey_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.ICY_MONKEY, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("frozen_sorcerer_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.FROZEN_SORCERER, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("yeti_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.YETI, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("vech_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.VECH, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("tornado_witch_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.TORNADO_WITCH, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("ghastanious_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.GHASTANIOUS, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("dragoon_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.DRAGOON, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("dark_angel_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.DARK_ANGEL, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("magician_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.MAGICIAN, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("shadow_shark_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.SHADOW_SHARK, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("hydra_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.HYDRA, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("forsaken_knight_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.FORSAKEN_KNIGHT, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("pandea_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.PANDEA, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("jenivia_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.JENIVIA, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("void_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.VOID, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("astra_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.ASTRA, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("velgria_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.VELGRIA, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("ravenna_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.RAVENNA, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("elysara_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.ELYSARA, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("seraphine_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.SERAPHINE, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("traveler_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.TRAVELER, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("elderthorn_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.ELDERTHORN, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("cinderhorn_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.CINDERHORN, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("starless_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.STARLESS, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("lantern_keeper_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.LANTERN_KEEPER, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("rimeclaw_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.RIMECLAW, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("skylash_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.SKYLASH, 0xFFFFFF, 0xFFFFFF, p));
        ITEMS.registerItem("sporemother_spawn_egg", p -> new DeferredSpawnEggItem(ModEntities.SPOREMOTHER, 0xFFFFFF, 0xFFFFFF, p));
        ModEntities.beasts().forEach(type -> ITEMS.registerItem(type.getId().getPath() + "_spawn_egg", p -> new DeferredSpawnEggItem(type, 0xFFFFFF, 0xFFFFFF, p)));
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.veilrealms"))
                .icon(() -> MOONLIT_KEY.get().getDefaultInstance())
                .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get())))
                .build());
    }

    private static void accessory(String name, Kind kind, Rarity rarity, Bonus... bonuses) {
        ITEMS.registerItem(name, p -> new AccessoryItem(kind, List.of(bonuses), p), new Item.Properties().stacksTo(1).rarity(rarity));
    }

    /** @param damage and speed as the tooltip shows them */
    private static void relicSword(String name, double damage, double speed, int durability, Rarity rarity, Relics.Edge edge, Relics.Power power, Bonus... bonuses) {
        Tier tier = new SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, durability, 8, 0, 18, () -> Ingredient.of(MOONSILVER_INGOT.get()));
        ITEMS.registerItem(name, p -> {
            var list = ItemAttributeModifiers.builder()
                    .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                    .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed - 4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            for (Bonus b : bonuses) list.add(b.attribute(), new AttributeModifier(Veilrealms.id("relic"), b.amount(), b.operation()), EquipmentSlotGroup.MAINHAND);
            return new RelicSword(tier, edge, power, p.attributes(list.build()));
        }, new Item.Properties().rarity(rarity).fireResistant());
    }

    private static DeferredItem<RelicArmor> relicArmor(String name, RelicArmor.Gift gift, ArmorItem.Type type, int points, float toughness, float knockback, int durability) {
        var material = ARMOR_MATERIALS.register(name, () -> new ArmorMaterial(Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
            for (ArmorItem.Type t : ArmorItem.Type.values()) m.put(t, points);
        }), 18, gift == RelicArmor.Gift.WINGS ? SoundEvents.ARMOR_EQUIP_ELYTRA : SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(MOONSILVER_INGOT.get()), List.of(new ArmorMaterial.Layer(Veilrealms.id(name))), toughness, knockback));
        return ITEMS.registerItem(name, p -> new RelicArmor(gift, material, type, p.durability(type.getDurability(durability))), new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    }

    private static void relic(String name, Rarity rarity, int cost, int cooldown, Relics.Use use) {
        ITEMS.registerItem(name, p -> new RelicItem(new Relics.Power(cost, cooldown, use), p), new Item.Properties().stacksTo(1).rarity(rarity).fireResistant());
    }

    /** A better staff: its bonuses count while it is held. */
    private static void staff(String name, Bonus... bonuses) {
        ITEMS.registerItem(name, p -> {
            var list = ItemAttributeModifiers.builder();
            for (Bonus b : bonuses) list.add(b.attribute(), new AttributeModifier(Veilrealms.id("staff"), b.amount(), b.operation()), EquipmentSlotGroup.HAND);
            return new MoonweaveStaffItem(p.attributes(list.build()));
        }, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    }

    private static DeferredItem<ArmorItem> armor(String name, ArmorItem.Type type) {
        return ITEMS.registerItem(name, p -> new SetArmorItem("moonsilver", MOONSILVER_ARMOR, type, p.durability(type.getDurability(26))));
    }

    private ModItems() {}
}