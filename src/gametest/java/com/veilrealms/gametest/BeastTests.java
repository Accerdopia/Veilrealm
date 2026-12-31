package com.veilrealms.gametest;

import static com.veilrealms.gametest.VeilrealmsTests.*;

import com.mojang.logging.LogUtils;
import com.veilrealms.Veilrealms;
import com.veilrealms.block.DragonFruitBush;
import com.veilrealms.entity.wild.Animals;
import com.veilrealms.entity.wild.Beast;
import com.veilrealms.entity.wild.BeastFriends;
import com.veilrealms.entity.wild.DragonBreed;
import com.veilrealms.entity.wild.DragonEgg;
import com.veilrealms.entity.wild.Drake;
import com.veilrealms.item.BeastWhistleItem;
import com.veilrealms.realm.Realm;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import com.veilrealms.world.DragonNestFeature;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** Taming, riding, whistling and hatching; and that the animals live where the journal says. */
@GameTestHolder(Veilrealms.MODID)
@PrefixGameTestTemplate(false)
public class BeastTests {
    private static final Logger LOG = LogUtils.getLogger();

    private static void click(ServerPlayer player, Entity on, ItemStack with, boolean sneak) {
        player.setItemInHand(InteractionHand.MAIN_HAND, with);
        player.setShiftKeyDown(sneak);
        player.interactOn(on, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
    }

    private static <T extends Beast> T friend(GameTestHelper t, ServerPlayer player, EntityType<T> type, int x, int z) {
        T beast = t.spawn(type, new BlockPos(x, 2, z));
        beast.befriend(player);
        return beast;
    }

    private static int lying(GameTestHelper t, Item item) {
        return t.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(40), i -> i.getItem().is(item)).stream().mapToInt(i -> i.getItem().getCount()).sum();
    }

    private static int lying(GameTestHelper t) {
        return t.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(40)).size();
    }

    /** All 22: strangers first, friends after enough food; they sit, get up, like to be petted, and survive being saved. */
    @GameTest(template = "empty", batch = "beasttaming", timeoutTicks = 400)
    public static void beastTaming(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        t.runAfterDelay(5, () -> {
            for (var type : ModEntities.beasts()) {
                Beast b = t.spawn(type.get(), new BlockPos(8, 2, 6));
                String name = type.getId().getPath();
                t.assertTrue(!BeastFriends.has(player, type.get()), name + " was a friend before");
                t.assertTrue(!b.food().equals(Items.AIR), name + " eats nothing");
                if (b instanceof Drake d) {
                    ItemStack food = new ItemStack(d.food(), 64);
                    click(player, d, food, false);
                    t.assertTrue(!d.isTame() && food.getCount() == 64, name + " let itself be bribed");
                    for (int i = 0; i < 60 && !d.isExhausted(); i++) {
                        d.invulnerableTime = 0;
                        d.hurt(t.getLevel().damageSources().playerAttack(player), 40);
                    }
                    t.assertTrue(d.isExhausted() && d.isAlive(), name + " did not give up, health " + d.getHealth());
                }
                int meals = 0;
                while (!b.isTame() && meals < 200) {
                    click(player, b, new ItemStack(b.food(), 2), false);
                    meals++;
                }
                t.assertTrue(b.isTame() && b.isOwnedBy(player), name + " is still wild after " + meals + " meals");
                t.assertTrue(BeastFriends.has(player, type.get()), name + " is missing in the journal");
                click(player, b, ItemStack.EMPTY, true);
                t.assertTrue(b.isOrderedToSit(), name + " does not stay");
                click(player, b, ItemStack.EMPTY, true);
                t.assertTrue(!b.isOrderedToSit(), name + " does not get up");
                if (b.seats() == 0) {
                    click(player, b, ItemStack.EMPTY, false);
                    t.assertTrue(b.petted > 0, name + " cannot be petted");
                }
                CompoundTag saved = new CompoundTag();
                t.assertTrue(b.saveAsPassenger(saved), name + " cannot be saved");
                b.discard();
                Beast again = (Beast) EntityType.create(saved, t.getLevel()).orElseThrow();
                t.assertTrue(again.isTame() && player.getUUID().equals(again.getOwnerUUID()), name + " forgot its owner");
            }
            pass(t);
        });
    }

    /** What the animals give: garden, wool, clouds, smelted ore, fish, moon dust, light in a bottle, room in a chest. */
    @GameTest(template = "empty", batch = "beastgifts", timeoutTicks = 1500)
    public static void beastGifts(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        t.setBlock(new BlockPos(2, 1, 13), Blocks.WATER);
        t.runAfterDelay(5, () -> {
            var turtle = friend(t, player, ModEntities.MOSSBACK.get(), 3, 3);
            t.assertTrue(turtle.hasGarden(), "no garden");
            click(player, turtle, new ItemStack(Items.SHEARS), false);
            t.assertTrue(!turtle.hasGarden() && lying(t, Items.MOSS_BLOCK) > 0 && lying(t) >= 3, "the garden gave " + lying(t) + " things");
            click(player, turtle, new ItemStack(Items.BONE_MEAL), false);
            t.assertTrue(turtle.hasGarden(), "bone meal does nothing");

            var sheep = friend(t, player, ModEntities.CLOUD_SHEEP.get(), 6, 3);
            click(player, sheep, new ItemStack(Items.SHEARS), false);
            t.assertTrue(sheep.isSheared() && lying(t, ModBlocks.CLOUD.asItem()) >= 2, "no clouds");

            var mammoth = friend(t, player, ModEntities.FROST_MAMMOTH.get(), 12, 5);
            click(player, mammoth, new ItemStack(Items.SHEARS), false);
            t.assertTrue(lying(t, Items.BROWN_WOOL) >= 3, "no wool");
            click(player, mammoth, new ItemStack(Items.CHEST), false);
            t.assertTrue(mammoth.hasChest(), "it does not take the chest");
            click(player, mammoth, ItemStack.EMPTY, true);
            t.assertTrue(player.containerMenu != player.inventoryMenu, "the chest does not open");
            player.closeContainer();
            mammoth.load().setItem(4, new ItemStack(Items.DIAMOND, 7));
            CompoundTag saved = new CompoundTag();
            mammoth.saveAsPassenger(saved);
            t.assertTrue(((Animals.FrostMammoth) EntityType.create(saved, t.getLevel()).orElseThrow()).load().countItem(Items.DIAMOND) == 7, "it lost its load");
            click(player, mammoth, new ItemStack(Items.SADDLE), false);
            click(player, mammoth, ItemStack.EMPTY, false);
            t.assertTrue(player.getVehicle() == mammoth && mammoth.getControllingPassenger() == player, "nobody rides it");
            player.stopRiding();

            var fly = t.spawn(ModEntities.GLIMMERFLY.get(), new BlockPos(5, 3, 8));
            click(player, fly, new ItemStack(Items.GLASS_BOTTLE), false);
            t.assertTrue(fly.isRemoved() && player.getMainHandItem().is(ModItems.GLIMMER_BOTTLE.get()), "it does not fit into the bottle");
            player.getMainHandItem().use(t.getLevel(), player, InteractionHand.MAIN_HAND);
            t.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION) && t.getLevel().getEntitiesOfClass(Animals.Glimmerfly.class, player.getBoundingBox().inflate(6)).size() == 1, "it stays in the bottle");

            var snail = friend(t, player, ModEntities.MAGMA_SNAIL.get(), 3, 8);
            click(player, snail, new ItemStack(Items.RAW_IRON, 3), false);
            t.assertTrue(player.getMainHandItem().isEmpty() && snail.isWorking(), "the snail is not hungry");
            var magpie = friend(t, player, ModEntities.MAGPIE.get(), 7, 7);
            int before = lying(t);
            click(player, magpie, new ItemStack(Items.GOLD_NUGGET), false);
            t.assertTrue(player.getMainHandItem().isEmpty(), "the magpie does not want gold");
            var hare = friend(t, player, ModEntities.MOON_HARE.get(), 10, 10);
            hare.digSoon();
            var penguin = friend(t, player, ModEntities.PENGUIN.get(), 3, 12);
            penguin.fishSoon();
            player.setInvulnerable(true);
            t.runAfterDelay(260, () -> {
                int fish = lying(t, Items.COD) + lying(t, Items.SALMON) + lying(t, Items.TROPICAL_FISH) + lying(t, Items.PUFFERFISH) + count(player, Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.PUFFERFISH);
                int iron = lying(t, Items.IRON_INGOT) + count(player, Items.IRON_INGOT) + (magpie.getMainHandItem().is(Items.IRON_INGOT) ? magpie.getMainHandItem().getCount() : 0);
                if (penguin.food().equals(magpie.getMainHandItem().getItem()) || magpie.getMainHandItem().is(net.minecraft.tags.ItemTags.FISHES)) fish++;
                LOG.info("[VR] gifts: fish {} iron {} things before {} now {}", fish, iron, before, lying(t));
                t.assertTrue(iron >= 3, "only " + iron + " iron");
                t.assertTrue(fish >= 1, "no fish");
                t.assertTrue(!snail.isWorking(), "the snail does not stop");
                pass(t);
            });
        });
    }

    private static int count(ServerPlayer player, Item... items) {
        int n = 0;
        for (Item i : items) n += player.getInventory().countItem(i);
        return n;
    }

    /** What the animals do for their owner in danger. */
    @GameTest(template = "empty", batch = "beasthelp", timeoutTicks = 1500)
    public static void beastHelp(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        ServerPlayer player = survivor(t);
        t.runAfterDelay(5, () -> {
            // the ray: its owner falls through nothing
            var ray = friend(t, player, ModEntities.VOID_RAY.get(), 8, 8);
            Vec3 high = t.absoluteVec(new Vec3(8.5, 90, 8.5));
            player.moveTo(high);
            player.fallDistance = 20;
            t.runAfterDelay(3, () -> {
                t.assertTrue(player.getVehicle() == ray && player.fallDistance == 0, "the ray did not catch its owner");
                player.stopRiding();
                ray.discard();
                player.moveTo(t.absoluteVec(new Vec3(8.5, 2, 8.5)));

                // the fox keeps the fire away and fights; the owl shows; the toad pulls; the whale heals
                var fox = friend(t, player, ModEntities.EMBER_FOX.get(), 7, 7);
                var owl = friend(t, player, ModEntities.LUNAR_OWL.get(), 9, 7);
                owl.setOrderedToSit(true);
                var husk = t.spawn(EntityType.HUSK, new BlockPos(8, 2, 14));
                husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
                husk.setHealth(400);
                husk.setInvulnerable(false);
                player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                player.setHealth(200);
                husk.hurt(level.damageSources().playerAttack(player), 1);
                player.setLastHurtMob(husk); // a real blow does that
                t.runAfterDelay(160, () -> {
                    t.assertTrue(player.hasEffect(MobEffects.FIRE_RESISTANCE), "the fox does not keep the fire away");
                    t.assertTrue(husk.hasEffect(MobEffects.GLOWING), "the owl does not show the husk");
                    t.assertTrue(husk.getHealth() < 390 && fox.getTarget() == husk, "the fox does not fight, husk at " + husk.getHealth());
                    fox.discard();
                    float left = husk.getHealth();
                    husk.setNoAi(true);
                    husk.moveTo(t.absoluteVec(new Vec3(8.5, 2, 13.5)));
                    var toad = friend(t, player, ModEntities.BOUNCE_TOAD.get(), 8, 7);
                    toad.setOrderedToSit(true);
                    var whale = friend(t, player, ModEntities.SKY_WHALE.get(), 4, 11);
                    click(player, whale, ItemStack.EMPTY, false);
                    t.assertTrue(player.getVehicle() == whale, "the whale takes nobody along");
                    t.runAfterDelay(70, () -> {
                        t.assertTrue(husk.getHealth() < left, "the toad kept its tongue in");
                        t.assertTrue(player.hasEffect(MobEffects.REGENERATION), "the whale does not heal");
                        player.stopRiding();
                        whale.discard();
                        toad.discard();
                        player.removeAllEffects();
                        // the gecko: away from the fight
                        var gecko = friend(t, player, ModEntities.BLINK_GECKO.get(), 8, 8);
                        player.moveTo(t.absoluteVec(new Vec3(8.5, 2, 8.5)));
                        Vec3 before = player.position();
                        player.setHealth(30);
                        player.invulnerableTime = 0;
                        player.hurt(level.damageSources().mobAttack(husk), 4);
                        t.runAfterDelay(4, () -> {
                            LOG.info("[VR] gecko took its owner {} blocks away", player.position().distanceTo(before));
                            t.assertTrue(player.position().distanceTo(before) > 3 && player.hasEffect(MobEffects.REGENERATION), "the gecko did not help");
                            gecko.discard();
                            pass(t);
                        });
                    });
                });
            });
        });
    }

    /** Seven eggs: warm next to what they like, faster than elsewhere; the young ones grow; two grown ones lay an egg; the mother sees thieves. */
    @GameTest(template = "empty", batch = "dragoneggs", timeoutTicks = 6000)
    public static void dragonEggs(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        player.setInvulnerable(true);
        t.runAfterDelay(5, () -> {
            var eggs = new ArrayList<DragonEgg>();
            for (DragonBreed breed : DragonBreed.values()) {
                int i = breed.ordinal();
                BlockPos liked = new BlockPos(1 + i * 2, 1, 13);
                var block = BuiltInRegistries.BLOCK.getTag(breed.comfort).orElseThrow().stream().map(h -> h.value().defaultBlockState()).filter(s -> !s.isRandomlyTicking() && s.isCollisionShapeFullBlock(t.getLevel(), t.absolutePos(liked))).findFirst().orElseThrow();
                t.assertTrue(BuiltInRegistries.BLOCK.getTag(breed.comfort).get().size() >= 4, breed + " likes too little");
                ItemStack item = new ItemStack(breed.egg());
                player.setItemInHand(InteractionHand.MAIN_HAND, item);
                player.moveTo(t.absoluteVec(new Vec3(1.5 + i * 2, 2, 10.5)));
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(t.absolutePos(liked)), net.minecraft.core.Direction.UP, t.absolutePos(liked), false);
                t.assertTrue(item.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction() && item.isEmpty(), breed + " egg cannot be put down");
                DragonEgg egg = t.getLevel().getEntitiesOfClass(DragonEgg.class, new AABB(t.absolutePos(liked.above()))).get(0);
                t.assertTrue(egg.breed() == breed, "a wrong egg");
                if (i > 0) t.setBlock(liked, block); // the first one stays on plain stone
                egg.warm(DragonEgg.NEEDED * 9 / 10);
                eggs.add(egg);
            }
            t.runAfterDelay(20 * 40, () -> {
                t.assertTrue(!eggs.get(0).isRemoved() && eggs.get(0).ready() > 90, "the egg on stone: " + eggs.get(0).ready());
                eggs.get(0).warm(DragonEgg.NEEDED);
                var young = t.getLevel().getEntitiesOfClass(Drake.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(60));
                for (DragonEgg e : eggs) if (!e.isRemoved()) LOG.info("[VR] egg {} at {} ready {} comfortable {} on {}", e.breed(), t.relativePos(e.blockPosition()), e.ready(), e.isComfortable(), t.getLevel().getBlockState(e.blockPosition().below()));
                LOG.info("[VR] hatched {}", young.stream().map(d -> d.breed + " " + d.getAgeScale()).toList());
                t.assertTrue(young.size() == 6, "hatched " + young.size() + " of 6");
                for (Drake d : young) {
                    t.assertTrue(d.isBaby() && d.isOwnedBy(player) && d.getAgeScale() < 0.4 && d.getBbHeight() < 1.1 && !d.mayMount(player), d.breed + " is born grown up");
                    int age = d.getAge();
                    click(player, d, new ItemStack(d.food()), false);
                    t.assertTrue(d.getAge() > age, d.breed + " does not grow from food");
                    d.setAge(0);
                }
                t.runAfterDelay(30, () -> {
                    for (Drake d : young) t.assertTrue(d.getAgeScale() == 1 && d.getBbHeight() > 2.2, d.breed + " stays small: " + d.getAgeScale());
                    young.forEach(Entity::discard);
                    // two of a kind
                    var a = friend(t, player, DragonBreed.RIME.type(), 4, 6);
                    var b = friend(t, player, DragonBreed.RIME.type(), 9, 6);
                    a.setHealth(a.getMaxHealth());
                    b.setHealth(b.getMaxHealth());
                    click(player, a, new ItemStack(a.food()), false);
                    click(player, b, new ItemStack(b.food()), false);
                    t.assertTrue(a.isInLove() && b.isInLove(), "they do not like each other");
                    t.getLevel().getEntitiesOfClass(DragonEgg.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(60)).forEach(Entity::discard);
                    a.spawnChildFromBreeding(t.getLevel(), b);
                    var laid = t.getLevel().getEntitiesOfClass(DragonEgg.class, a.getBoundingBox().inflate(4));
                    t.assertTrue(laid.size() == 1 && laid.get(0).breed() == DragonBreed.RIME, "no egg");
                    a.discard();
                    b.discard();
                    // a nest with its mother
                    var mother = t.spawn(DragonBreed.STORM.type(), new BlockPos(12, 2, 4));
                    mother.guard(t.absolutePos(new BlockPos(5, 2, 5)));
                    DragonEgg wild = DragonEgg.lay(t.getLevel(), t.absoluteVec(new Vec3(5.5, 2, 5.5)), DragonBreed.STORM);
                    click(player, wild, ItemStack.EMPTY, false);
                    t.assertTrue(wild.isRemoved() && player.getMainHandItem().is(DragonBreed.STORM.egg()) || count(player, DragonBreed.STORM.egg()) == 1, "the egg cannot be taken");
                    t.assertTrue(mother.getTarget() == player, "the mother does not care");
                    pass(t);
                });
            });
        });
    }

    /** Each breath hurts enemies, never friends; armor, saddle and scales. */
    @GameTest(template = "empty", batch = "dragonbreath", timeoutTicks = 3000)
    public static void dragonBreath(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        player.setInvulnerable(true);
        breathe(t, player, 0);
    }

    private static void breathe(GameTestHelper t, ServerPlayer player, int i) {
        if (i == DragonBreed.values().length) {
            pass(t);
            return;
        }
        DragonBreed breed = DragonBreed.values()[i];
        player.moveTo(t.absoluteVec(new Vec3(8.5, 2, 3.5)));
        Drake d = friend(t, player, breed.type(), 8, 4);
        d.setHealth(d.getMaxHealth());
        double bare = d.getArmorValue();
        click(player, d, new ItemStack(BuiltInRegistries.ITEM.get(Veilrealms.id("diamond_dragon_armor"))), false);
        click(player, d, new ItemStack(ModItems.DRAGON_SADDLE.get()), false);
        click(player, d, new ItemStack(Items.BRUSH), false);
        t.assertTrue(d.isWearingBodyArmor() && d.isSaddled() && lying(t, ModItems.DRAGON_SCALE.get()) > 0, breed + " armor " + d.isWearingBodyArmor() + " saddle " + d.isSaddled());
        var husk = t.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 12));
        husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        husk.setHealth(100);
        var cow = t.spawnWithNoFreeWill(EntityType.COW, new BlockPos(9, 2, 11));
        var dog = t.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(7, 2, 11));
        dog.tame(player);
        click(player, d, ItemStack.EMPTY, false);
        t.assertTrue(player.getVehicle() == d && d.getControllingPassenger() == player, breed + " carries nobody");
        t.runAfterDelay(3, () -> {
            t.assertTrue(d.getArmorValue() > bare + 10, breed + " armor does nothing: " + d.getArmorValue());
            Vec3 to = husk.position().add(0, 1, 0).subtract(player.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
            player.setYRot(yaw);
            player.setYHeadRot(yaw);
            player.setXRot(pitch);
            d.setYRot(yaw);
            float cowBefore = cow.getHealth(), dogBefore = dog.getHealth();
            new BeastFriends.Reins(true, false).receive(player);
            t.runAfterDelay(50, () -> {
                LOG.info("[VR] {} breath: husk {} cow {} dog {} left {} effects {} fire {}", breed, husk.getHealth(), cow.getHealth(), dog.getHealth(), d.breath(), husk.getActiveEffects().stream().map(e -> e.getEffect().getRegisteredName()).toList(), husk.isOnFire());
                t.assertTrue(husk.getHealth() < 88, breed + " breath does nothing: " + husk.getHealth());
                t.assertTrue(cow.getHealth() == cowBefore && dog.getHealth() == dogBefore, breed + " hurts friends");
                t.assertTrue(d.breath() < 60, breed + " never runs out of breath: " + d.breath());
                t.assertTrue(!player.getActiveEffects().isEmpty(), breed + " gives its rider nothing");
                new BeastFriends.Reins(false, false).receive(player);
                player.stopRiding();
                player.removeAllEffects();
                husk.discard();
                cow.discard();
                dog.discard();
                d.discard();
                for (var i2 : t.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(40))) i2.discard();
                t.runAfterDelay(2, () -> breathe(t, player, i + 1));
            });
        });
    }

    /** Into the whistle, through a portal, out again; not somebody else's; and every mount is afraid of bosses. */
    @GameTest(template = "empty", batch = "beastwhistle", timeoutTicks = 6000)
    public static void beastWhistle(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        t.runAfterDelay(5, () -> {
            var elk = friend(t, player, ModEntities.HIGHLAND_ELK.get(), 8, 6);
            elk.setSaddled(true);
            elk.setHealth(17);
            ItemStack whistle = new ItemStack(ModItems.BEAST_WHISTLE.get());
            click(player, elk, whistle, false);
            t.assertTrue(elk.isRemoved() && BeastWhistleItem.isFull(player.getMainHandItem()), "it does not go in");
            var stranger = t.spawn(ModEntities.HIGHLAND_ELK.get(), new BlockPos(5, 2, 6));
            click(player, stranger, new ItemStack(ModItems.BEAST_WHISTLE.get()), false);
            t.assertTrue(!stranger.isRemoved() && !BeastWhistleItem.isFull(player.getMainHandItem()), "it takes strangers");
            stranger.discard();
            // out again in another world
            ServerLevel moon = t.getLevel().getServer().getLevel(Realm.MOONLIT.dimension);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) moon.setChunkForced(x, z, true);
            moon.getChunk(0, 0);
            int y = moon.getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8);
            player.teleportTo(moon, 8.5, y + 30, 8.5, 0, 0);
            player.setItemInHand(InteractionHand.MAIN_HAND, whistle.isEmpty() ? player.getMainHandItem() : whistle);
            whistle.use(moon, player, InteractionHand.MAIN_HAND);
            whenThere(t, moon, player, 0, () -> {
            var there = moon.getEntitiesOfClass(Animals.HighlandElk.class, player.getBoundingBox().inflate(10));
            t.assertTrue(there.size() == 1 && there.get(0).isSaddled() && there.get(0).isOwnedBy(player) && Math.abs(there.get(0).getHealth() - 17) < 0.1 && !BeastWhistleItem.isFull(whistle), "what came out: " + there);
            there.get(0).discard();
            player.teleportTo(t.getLevel(), t.absoluteVec(new Vec3(8.5, 2, 2.5)).x, t.absoluteVec(new Vec3(8.5, 2, 2.5)).y, t.absoluteVec(new Vec3(8.5, 2, 2.5)).z, 0, 0);

                afraid(t, player);
            });
        });
    }

    /** Far land needs a while on a busy computer. */
    private static void whenThere(GameTestHelper t, ServerLevel level, ServerPlayer player, int tries, Runnable then) {
        if (tries > 500 || !level.getEntitiesOfClass(Beast.class, player.getBoundingBox().inflate(10)).isEmpty()) then.run();
        else t.runAfterDelay(10, () -> whenThere(t, level, player, tries + 1, then));
    }

    private static void afraid(GameTestHelper t, ServerPlayer player) {
            Drake d = friend(t, player, DragonBreed.LUNAR.type(), 8, 5);
            d.setSaddled(true);
            click(player, d, ItemStack.EMPTY, false);
            t.assertTrue(player.getVehicle() == d, "nobody rides");
            t.runAfterDelay(30, () -> {
                t.assertTrue(player.getVehicle() == d, "it throws its rider off for no reason");
                player.setInvulnerable(true);
                var yeti = t.spawn(ModEntities.YETI.get(), new BlockPos(8, 2, 13));
                yeti.setTarget(player);
                t.runAfterDelay(15, () -> {
                    t.assertTrue(player.getVehicle() == null && player.hasEffect(MobEffects.SLOW_FALLING), "it is not afraid of the yeti, target " + yeti.getTarget());
                    yeti.discard();
                    pass(t);
                });
            });
    }

    /** Each breed has its own fruit: it grows, is picked, grows again and can be planted; only it wins a tired dragon. */
    @GameTest(template = "empty", batch = "dragonfruit", timeoutTicks = 800)
    public static void dragonFruit(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        player.setInvulnerable(true);
        t.runAfterDelay(5, () -> {
            var level = t.getLevel();
            var all = new java.util.HashSet<Item>();
            for (DragonBreed breed : DragonBreed.values()) {
                Item fruit = breed.food();
                t.assertTrue(fruit != Items.AIR && all.add(fruit) && fruit.components().has(net.minecraft.core.component.DataComponents.FOOD), breed + " has no fruit of its own");
                BlockPos ground = new BlockPos(1 + breed.ordinal() * 2, 1, 12), at = ground.above();
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(t.absolutePos(ground)), net.minecraft.core.Direction.UP, t.absolutePos(ground), false);
                player.moveTo(t.absoluteVec(new Vec3(1.5 + breed.ordinal() * 2, 2, 9.5)));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(fruit, 2));
                t.setBlock(ground, Blocks.STONE_BRICKS);
                player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                t.assertTrue(t.getBlockState(at).isAir(), fruit + " grows on a wall");
                t.setBlock(ground, Blocks.GRASS_BLOCK);
                player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                t.assertTrue(t.getBlockState(at).is(breed.bush()) && t.getBlockState(at).getValue(DragonFruitBush.AGE) == 0, fruit + " cannot be planted: " + t.getBlockState(at));
                for (int i = 0; i < 400 && t.getBlockState(at).getValue(DragonFruitBush.AGE) < 1; i++) t.getBlockState(at).randomTick(level, t.absolutePos(at), level.random);
                net.minecraft.world.item.BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, t.absolutePos(at));
                t.assertTrue(t.getBlockState(at).getValue(DragonFruitBush.AGE) == 2, breed + " bush does not ripen");
                int before = lying(t, fruit);
                t.getBlockState(at).useWithoutItem(level, player, hit.withPosition(t.absolutePos(at)));
                int picked = lying(t, fruit) - before;
                t.assertTrue(picked >= 1 && picked <= 3 && t.getBlockState(at).getValue(DragonFruitBush.AGE) == 1, breed + " bush gave " + picked);
                // what other dragons like is of no use
                var wild = t.spawn(breed.type(), new BlockPos(8, 2, 5));
                click(player, wild, new ItemStack(fruit, 8), false);
                t.assertTrue(!wild.isTame() && player.getMainHandItem().getCount() == 8, breed + " eats although it is not tired");
                while (!wild.isExhausted() && wild.isAlive()) {
                    wild.invulnerableTime = 0;
                    wild.hurt(level.damageSources().playerAttack(player), 20);
                }
                t.assertTrue(wild.isAlive() && wild.getTarget() == null, breed + " died instead of giving up");
                Item other = DragonBreed.values()[(breed.ordinal() + 1) % 7].food();
                for (int i = 0; i < 20; i++) click(player, wild, new ItemStack(other), false);
                t.assertTrue(!wild.isTame(), breed + " eats the fruit of another");
                int eaten = 0;
                for (; eaten < 60 && !wild.isTame(); eaten++) click(player, wild, new ItemStack(fruit), false);
                t.assertTrue(wild.isTame() && wild.isOwnedBy(player), breed + " does not like its fruit");
                wild.discard();
            }
            // hit it, and it fights
            player.setInvulnerable(false);
            var angry = t.spawn(DragonBreed.EMBER.type(), new BlockPos(8, 2, 6));
            player.moveTo(t.absoluteVec(new Vec3(8.5, 2, 2.5)));
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var victim = dummy(t);
            t.runAfterDelay(10, () -> {
                t.assertTrue(angry.getTarget() == null, "it attacks for no reason");
                angry.hurt(level.damageSources().mobAttack(victim), 5);
                t.runAfterDelay(10, () -> t.assertTrue(angry.getTarget() == victim, "it does not mind being hit: " + angry.getTarget()));
                t.runAfterDelay(200, () -> {
                    LOG.info("[VR] angry dragon: did {} damage in ten seconds", 1000 - victim.getHealth());
                    t.assertTrue(victim.getHealth() < 970, "it does not fight back, its foe has " + victim.getHealth());
                    angry.discard();
                    victim.discard();
                    pass(t);
                });
            });
        });
    }

    // ---------------------------------------------------------------- where they live
    /** Each animal is really in the biomes, and a nest fits on enough places of each world. */
    @GameTest(template = "empty", batch = "beasthomes", timeoutTicks = 3000)
    public static void beastHomes(GameTestHelper t) {
        homes(t, DragonBreed.EMBER, DragonBreed.ASTRAL, DragonBreed.LUNAR);
    }

    @GameTest(template = "empty", batch = "beasthomesfar", timeoutTicks = 3000)
    public static void beastHomesFar(GameTestHelper t) {
        homes(t, DragonBreed.RIME, DragonBreed.STORM, DragonBreed.SPORE);
    }

    /** On the server with an ordinary overworld. */
    @GameTest(template = "empty", batch = "beasthomeswild", timeoutTicks = 3000)
    public static void beastHomesWild(GameTestHelper t) {
        homes(t, DragonBreed.VERDANT);
    }

    private static void homes(GameTestHelper t, DragonBreed... breeds) {
        var server = t.getLevel().getServer();
        var biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
        for (var type : ModEntities.beasts()) {
            if (type.getId().getPath().endsWith("_dragon")) continue;
            long where = biomes.stream().filter(b -> b.getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream().anyMatch(s -> s.type == type.get())).count();
            t.assertTrue(where >= 2, type.getId() + " lives in " + where + " biomes");
        }
        for (DragonBreed breed : breeds) {
            ServerLevel level = server.getLevel(breed.world().dimension);
            var tag = net.minecraft.tags.TagKey.create(Registries.BIOME, Veilrealms.id("has_nest/" + breed.getSerializedName()));
            var feature = server.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).get(Veilrealms.id("nest_" + breed.getSerializedName()));
            t.assertTrue(feature != null, "no nest for " + breed);
            for (var b : biomes.getTag(tag).orElseThrow()) t.assertTrue(b.value().getGenerationSettings().hasFeature(feature), breed + " has no nest in " + b.getRegisteredName());
            var orchard = server.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).get(Veilrealms.id("fruit_" + breed.getSerializedName()));
            for (var b : biomes.getTag(tag).orElseThrow()) t.assertTrue(orchard != null && b.value().getGenerationSettings().hasFeature(orchard), breed + " finds no fruit in " + b.getRegisteredName());
            boolean roof = level.dimensionType().hasCeiling();
            int tries = 0, fits = 0, mothers = 0, eggs = 0;
            var random = RandomSource.create(5);
            // around land, some way from the middle
            BlockPos middle = breed == DragonBreed.ASTRAL ? new BlockPos(1600, 64, 0) : new BlockPos(400, 64, 400);
            var near = level.findClosestBiome3d(b -> b.is(tag), middle, 3200, 64, 64);
            t.assertTrue(near != null, "nowhere for " + breed);
            middle = near.getFirst();
            BlockPos built = null;
            for (int i = 0; i < 90; i++) {
                BlockPos p = middle.offset(random.nextInt(96) - 48, 0, random.nextInt(96) - 48);
                level.getChunk(p);
                var floors = new ArrayList<BlockPos>();
                if (!roof) floors.add(level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, p));
                else for (int y = level.dimensionType().logicalHeight() + level.getMinBuildHeight() - 20; y > level.getMinBuildHeight() + 8; y--) if (level.isEmptyBlock(p.atY(y)) && !level.isEmptyBlock(p.atY(y - 1))) floors.add(p.atY(y));
                for (BlockPos f : floors) {
                    tries++;
                    if (!DragonNestFeature.fits(level, f)) continue;
                    fits++;
                    if (built != null) continue;
                    var configured = server.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(Veilrealms.id("nest_" + breed.getSerializedName()));
                    t.assertTrue(configured.place(level, level.getChunkSource().getGenerator(), random, f), breed + " did not build");
                    built = f;
                    var room = new AABB(f).inflate(9, 14, 9);
                    mothers = level.getEntitiesOfClass(Drake.class, room, d -> d.breed == breed && d.nest() != null && !d.isTame()).size();
                    eggs = level.getEntitiesOfClass(DragonEgg.class, room, e -> e.breed() == breed).size();
                    for (Drake d : level.getEntitiesOfClass(Drake.class, room)) {
                        t.assertTrue(level.noCollision(d, d.getBoundingBox().deflate(0.05)), breed + " mother stands in a wall at " + d.position() + ", nest " + f);
                        t.assertTrue(level.getEntitiesOfClass(DragonEgg.class, room, e -> e.isComfortable()).size() == eggs, breed + " eggs do not like their nest");
                    }
                }
            }
            t.assertTrue(built != null, "no nest for " + breed);
            int bushes = 0, wild = 0, land = 0;
            for (BlockPos p : BlockPos.betweenClosed(built.offset(-9, -6, -9), built.offset(9, 6, 9))) if (level.getBlockState(p).is(breed.bush())) bushes++;
            for (int cx = -5; cx <= 5; cx++) for (int cz = -5; cz <= 5; cz++, land++) {
                var chunk = level.getChunk((middle.getX() >> 4) + cx, (middle.getZ() >> 4) + cz);
                for (var section : chunk.getSections()) if (section.maybeHas(b -> b.is(breed.bush()))) for (int k = 0; k < 4096; k++) if (section.getBlockState(k & 15, k >> 8, k >> 4 & 15).is(breed.bush())) wild++;
            }
            LOG.info("[VR] {} fruit: {} bushes at the nest, {} in {} chunks", breed, bushes, wild, land);
            t.assertTrue(bushes >= 1, breed + " finds nothing to eat at its nest");
            LOG.info("[VR] {} nest: {} of {} floors fit, near {}, built {}, mothers {}, eggs {}", breed, fits, tries, middle, built, mothers, eggs);
            t.assertTrue(built != null && mothers == 1 && eggs >= 1, breed + " nest: mothers " + mothers + " eggs " + eggs);
        }
        pass(t);
    }

    /** A tame dragon without a rider comes down and lands; a wild one goes up and comes back to its nest. */
    @GameTest(template = "empty", batch = "dragonflight", timeoutTicks = 4000)
    public static void dragonFlight(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        player.setInvulnerable(true);
        Drake tame = friend(t, player, DragonBreed.EMBER.type(), 8, 8);
        tame.moveTo(t.absoluteVec(new Vec3(8.5, 24, 14.5)));
        tame.setFlying(true);
        Drake wild = t.spawn(DragonBreed.STORM.type(), new BlockPos(8, 2, 4));
        wild.guard(t.absolutePos(new BlockPos(8, 2, 4)));
        double[] top = {0};
        boolean[] back = {false};
        BooleanSupplier over = () -> back[0] && !tame.isFlying() && tame.onGround();
        t.onEachTick(() -> {
            top[0] = Math.max(top[0], wild.getY() - t.absolutePos(BlockPos.ZERO).getY());
            if (top[0] > 6 && wild.onGround() && !wild.isFlying()) back[0] = true;
            if (!over.getAsBoolean()) return;
            LOG.info("[VR] wild one rose to {} and landed {} blocks from its nest", top[0], Math.sqrt(wild.blockPosition().distSqr(wild.nest())));
            t.assertTrue(wild.blockPosition().closerThan(wild.nest(), 24), "it is lost at " + wild.position());
            over(t, tame, wild);
        });
    }

    private static boolean told;

    private static void over(GameTestHelper t, Drake... dragons) {
        if (told) return;
        told = true;
        for (Drake d : dragons) d.discard();
        pass(t);
    }
}