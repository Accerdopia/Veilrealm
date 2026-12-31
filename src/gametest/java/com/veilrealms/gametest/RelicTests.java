package com.veilrealms.gametest;

import static com.veilrealms.gametest.VeilrealmsTests.*;

import com.mojang.logging.LogUtils;
import com.veilrealms.Veilrealms;
import com.veilrealms.item.Relics;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.Spell;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** The weapons and magic items of the bosses. */
@GameTestHolder(Veilrealms.MODID)
@PrefixGameTestTemplate(false)
public class RelicTests {
    private static final Logger LOG = LogUtils.getLogger();

    private static LivingEntity husk(GameTestHelper t, int x, int z) {
        var husk = t.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(x, 2, z));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        husk.setHealth(500);
        return husk;
    }

    private static void hold(ServerPlayer player, String name) {
        player.setItemInHand(InteractionHand.MAIN_HAND, item(name).getDefaultInstance());
        player.moveTo(player.getX(), player.getY(), player.getZ(), 0, 8);
        player.setDeltaMovement(Vec3.ZERO);
        player.doTick();
    }

    private static boolean use(GameTestHelper t, ServerPlayer player) {
        return player.getMainHandItem().use(t.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction();
    }

    private record Case(String item, int cost, double least) {}

    /** Every power hurts the monster in front, costs its mana, needs its rest and leaves villagers alone. */
    @GameTest(template = "empty", batch = "relics0", timeoutTicks = 800)
    public static void relicPowers(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        var villager = t.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(9, 2, 6));
        var cases = List.of(new Case("silk_rapier", 20, 4), new Case("cragbreaker", 25, 12), new Case("avalanche", 25, 9), new Case("tempest_edge", 30, 13), new Case("nightwing_blade", 25, 4), new Case("tidefang", 25, 4),
                new Case("forsaken_greatsword", 30, 16), new Case("storm_fan", 30, 5), new Case("wild_card", 25, 5), new Case("hydra_skull", 35, 7), new Case("pocket_rift", 40, 12));
        for (int i = 0; i < cases.size(); i++) {
            Case c = cases.get(i);
            LivingEntity[] foe = {null};
            float[] before = {0};
            t.runAfterDelay(5 + i * 50, () -> {
                player.moveTo(t.absoluteVec(new Vec3(8.5, 2, 2.5)));
                foe[0] = husk(t, 8, 6);
                hold(player, c.item);
                Magic.set(player, Magic.get(player).withMana(c.cost - 1));
                t.assertTrue(!use(t, player) && foe[0].getHealth() == 500, c.item + " works without mana");
                Magic.set(player, Magic.get(player).withMana(100));
                t.assertTrue(use(t, player), c.item + " did nothing");
                near(t, c.item + " mana", Magic.get(player).mana(), 100 - c.cost);
                t.assertTrue(player.getCooldowns().isOnCooldown(item(c.item)), c.item + " needs no rest");
                if (c.item.equals("tidefang")) t.assertTrue(foe[0].getDeltaMovement().z < -0.2, "not pulled: " + foe[0].getDeltaMovement());
                if (c.item.equals("cragbreaker")) t.assertTrue(foe[0].getDeltaMovement().y > 0.4, "not thrown up");
                if (c.item.equals("silk_rapier")) t.assertTrue(foe[0].hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "no net");
            });
            t.runAfterDelay(5 + i * 50 + 45, () -> {
                double lost = 500 - foe[0].getHealth();
                LOG.info("[VR] {} did {} damage", c.item, lost);
                t.assertTrue(lost >= c.least, c.item + " did only " + lost);
                foe[0].discard();
                t.assertTrue(villager.getHealth() == villager.getMaxHealth(), c.item + " hurt a villager");
            });
        }
        t.runAfterDelay(cases.size() * 50 + 10, () -> {
            hold(player, "silk_rapier");
            player.getCooldowns().removeCooldown(item("silk_rapier"));
            Magic.set(player, Magic.get(player).withMana(100));
            t.assertTrue(!use(t, player), "a net over nobody");
            near(t, "mana after nothing", Magic.get(player).mana(), 100);
            player.discard();
            clear(t);
            pass(t);
        });
    }

    /** What the blades do on every hit, and that clicking fast does not help. */
    @GameTest(template = "empty", batch = "relics1", timeoutTicks = 400)
    public static void relicEdges(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        LivingEntity foe = husk(t, 8, 4), beside = husk(t, 11, 5);
        float[] seen = {0};
        java.util.function.Consumer<String> strike = name -> player.getMainHandItem().getItem().hurtEnemy(player.getMainHandItem(), foe, player);
        t.runAfterDelay(2, () -> hold(player, "moonfang_sabre"));
        for (int i = 0; i < 6; i++) t.runAfterDelay(4 + i * 10, () -> { strike.accept(""); strike.accept(""); });
        t.runAfterDelay(66, () -> {
            double bites = 500 - foe.getHealth();
            t.assertTrue(bites > 4.5 && bites < 6.1, "two bites after six hits, but " + bites);
            hold(player, "silk_rapier");
            strike.accept("");
            t.assertTrue(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "silk does not stick");
            hold(player, "avalanche");
            for (int i = 0; i < 3; i++) strike.accept("");
            t.assertTrue(foe.hasEffect(ModEffects.FROZEN), "not frozen");
            foe.removeAllEffects();
        });
        t.runAfterDelay(140, () -> { // the row of hits is forgotten by now
            hold(player, "tempest_edge");
            foe.setHealth(500);
        });
        for (int i = 0; i < 4; i++) t.runAfterDelay(142 + i * 10, () -> strike.accept(""));
        t.runAfterDelay(175, () -> {
            near(t, "spark", 500 - foe.getHealth(), 6);
            near(t, "spark on the next", 500 - beside.getHealth(), 6);
            hold(player, "tidefang");
            foe.setHealth(400);
            player.setHealth(10);
        });
        t.runAfterDelay(190, () -> {
            strike.accept("");
            near(t, "hit on somebody healthy", foe.getHealth(), 400);
            foe.setHealth(200);
            seen[0] = player.getHealth();
        });
        t.runAfterDelay(205, () -> {
            strike.accept("");
            t.assertTrue(foe.getHealth() < 198.2 && foe.getHealth() > 197, "wounded: " + foe.getHealth());
            t.assertTrue(player.getHealth() >= seen[0] + 1, "no healing");
            player.discard();
            clear(t);
            pass(t);
        });
    }

    /** The items without damage, all three cards, and bosses that cannot be thrown around. */
    @GameTest(template = "empty", batch = "relics2", timeoutTicks = 400)
    public static void relicMagic(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        LivingEntity foe = husk(t, 8, 6);
        t.runAfterDelay(5, () -> {
            hold(player, "seers_orb");
            Magic.set(player, Magic.get(player).withMana(100));
            t.assertTrue(use(t, player) && foe.hasEffect(MobEffects.GLOWING), "nothing revealed");
            hold(player, "moonfang_sabre");
            t.assertTrue(use(t, player) && player.hasEffect(MobEffects.DIG_SPEED) && player.hasEffect(MobEffects.MOVEMENT_SPEED), "no howl");

            hold(player, "moon_hourglass");
            t.assertTrue(!use(t, player), "an hourglass for nothing");
            long now = t.getLevel().getGameTime();
            Magic.set(player, Magic.get(player).learn(Spell.LIFE_BLOOM).withCooldown(Spell.LIFE_BLOOM, now, 200).withCooldown(Spell.MOON_BOLT, now, 200));
            t.assertTrue(use(t, player) && Magic.get(player).cooldown(Spell.LIFE_BLOOM, now) <= 0 && Magic.get(player).cooldown(Spell.MOON_BOLT, now) <= 0, "spells still rest");
            t.assertTrue(player.getCooldowns().isOnCooldown(item("moon_hourglass")), "the hourglass needs no rest");

            hold(player, "mana_flask");
            Magic.set(player, Magic.get(player).withMana(10));
            var left = player.getMainHandItem().finishUsingItem(t.getLevel(), player);
            near(t, "mana after a flask", Magic.get(player).mana(), 70);
            t.assertTrue(left.is(Items.GLASS_BOTTLE), "left in the hand: " + left);

            Relics.play(t.getLevel(), player, foe, 1, 1);
            t.assertTrue(foe.hasEffect(ModEffects.SPELLBOUND), "the yellow card does not stun");
        });
        t.runAfterDelay(60, () -> {
            t.assertTrue(!foe.hasEffect(ModEffects.SPELLBOUND), "stunned for too long");
            foe.setHealth(500);
            Relics.play(t.getLevel(), player, foe, 0, 1);
        });
        t.runAfterDelay(90, () -> {
            near(t, "red card", 500 - foe.getHealth(), 18);
            player.setHealth(5);
            Relics.play(t.getLevel(), player, foe, 2, 1);
            t.assertTrue(player.getHealth() >= 11, "green card: " + player.getHealth());
            foe.discard();
            var yeti = t.spawn(ModEntities.YETI.get(), new BlockPos(8, 2, 7));
            yeti.setNoAi(true);
            for (String s : List.of("tidefang", "cragbreaker", "storm_fan", "pocket_rift")) {
                hold(player, s);
                Magic.set(player, Magic.get(player).withMana(100));
                yeti.setDeltaMovement(Vec3.ZERO);
                t.assertTrue(use(t, player), s + " fails against a boss");
                t.assertTrue(yeti.getDeltaMovement().length() < 0.2, s + " moves a boss: " + yeti.getDeltaMovement());
            }
            Vec3 post = yeti.position();
            t.runAfterDelay(20, () -> {
                t.assertTrue(yeti.getY() < post.y + 0.5 && yeti.getHealth() < yeti.getMaxHealth(), "the boss was thrown to " + yeti.position());
                player.discard();
                clear(t);
                pass(t);
            });
        });
    }

    private static void wear(ServerPlayer player, EquipmentSlot slot, String name) {
        for (var each : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) player.setItemSlot(each, net.minecraft.world.item.ItemStack.EMPTY);
        player.setItemSlot(slot, item(name).getDefaultInstance());
        player.doTick();
    }

    /** What each single piece of armour does for its wearer. */
    @GameTest(template = "empty", batch = "relics4", timeoutTicks = 300)
    public static void relicArmor(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        LivingEntity foe = husk(t, 8, 5);
        double jump = player.getAttributeValue(Attributes.JUMP_STRENGTH), run = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        t.runAfterDelay(80, () -> { // new players cannot be hurt for three seconds
            wear(player, EquipmentSlot.FEET, "frostleap_boots");
            t.assertTrue(player.getAttributeValue(Attributes.JUMP_STRENGTH) > jump + 0.1 && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > run, "the boots do nothing");
            player.setHealth(20);
            player.causeFallDamage(9, 1, player.damageSources().fall());
            near(t, "health after a fall", player.getHealth(), 20);

            wear(player, EquipmentSlot.LEGS, "bloodfrost_leggings");
            player.setHealth(10);
            foe.hurt(player.damageSources().playerAttack(player), 10);
            t.assertTrue(player.getHealth() > 10.8 && player.getHealth() <= 12.01, "blood drunk: " + player.getHealth());

            var hellfire = com.veilrealms.registry.ModDamage.of(t.getLevel(), com.veilrealms.registry.ModDamage.HELLFIRE, null);
            wear(player, EquipmentSlot.CHEST, "fallen_wings");
            float plain = hit(player, hellfire, 10);
            t.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(player), "the wings do not fly");
            wear(player, EquipmentSlot.CHEST, "dragonfire_chestplate");
            t.assertTrue(!player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(player), "a chestplate that flies");
            float held = hit(player, hellfire, 10);
            t.assertTrue(held < plain * 0.56 && held > 0, "hellfire " + plain + " and with the dragon " + held);
            hit(player, player.damageSources().mobAttack(foe), 6);
            t.assertTrue(foe.isOnFire(), "whoever strikes does not burn");

            wear(player, EquipmentSlot.HEAD, "pandeas_mask");
            near(t, "first blow", hit(player, player.damageSources().mobAttack(foe), 8), 0);
            t.assertTrue(hit(player, player.damageSources().mobAttack(foe), 8) > 4, "the second blow missed as well");
            player.discard();
            clear(t);
            pass(t);
        });
    }

    /** The description of every piece of armour and the stats screen have all their texts, and the numbers of the screen reach the player. */
    @GameTest(template = "empty", batch = "relics6", timeoutTicks = 100)
    public static void armorTexts(GameTestHelper t) {
        var words = net.minecraft.locale.Language.getInstance();
        var keys = new java.util.ArrayList<String>(List.of("set.veilrealms.full", "screen.veilrealms.stats", "screen.veilrealms.stats.none", "key.veilrealms.stats"));
        int sets = 0, single = 0;
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (item instanceof com.veilrealms.item.SetArmorItem set) {
                sets++;
                for (String end : List.of("", ".lore", ".1", ".2")) keys.add("set.veilrealms." + set.set() + end);
            } else if (item instanceof com.veilrealms.item.RelicArmor) {
                single++;
                for (String end : List.of(".lore", ".gift", ".tip1", ".hint1")) keys.add(item.getDescriptionId() + end);
            }
        }
        for (String stat : List.of("health", "armor", "toughness", "knockback", "protection", "mana", "regen", "power", "cost", "jump", "fall", "speed", "damage", "attack_speed", "dps", "reach")) keys.addAll(List.of("stat.veilrealms." + stat, "stat.veilrealms." + stat + ".about"));
        for (String key : keys) t.assertTrue(words.has(key), "no text for " + key);
        t.assertTrue(sets == 20 && single == 5, "armour: " + sets + " pieces of sets, " + single + " trophies");
        for (var a : List.of(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)) t.assertTrue(a.value().isClientSyncable(), a + " is not sent to the players");
        pass(t);
    }

    /** The mod speaks Korean as well: nothing is missing or left over, and every text takes the same numbers and names as the English one. */
    @GameTest(template = "empty", batch = "relics7", timeoutTicks = 100)
    public static void koreanTexts(GameTestHelper t) {
        var english = texts("en_us");
        var korean = texts("ko_kr");
        for (String key : english.keySet()) {
            t.assertTrue(korean.containsKey(key) && !korean.get(key).isBlank(), "no Korean text for " + key);
            t.assertTrue(slots(english.get(key)).equals(slots(korean.get(key))), key + " takes " + slots(english.get(key)) + " but in Korean " + slots(korean.get(key)));
        }
        for (String key : korean.keySet()) t.assertTrue(english.containsKey(key), "Korean text for something that is gone: " + key);
        pass(t);
    }

    private static java.util.Map<String, String> texts(String language) {
        var out = new java.util.TreeMap<String, String>();
        try (var in = com.veilrealms.Veilrealms.class.getResourceAsStream("/assets/veilrealms/lang/" + language + ".json")) {
            var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            json.entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsString()));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out;
    }

    /** Which arguments a text uses, in order of their number: "%s of %s" and "%2$s, %1$s" both use 1 and 2. */
    private static List<String> slots(String text) {
        var out = new java.util.ArrayList<String>();
        var m = java.util.regex.Pattern.compile("%(?:(\\d+)\\$)?([s%])").matcher(text);
        int next = 0;
        while (m.find()) out.add(m.group(2).equals("%") ? "%" : m.group(1) != null ? m.group(1) : String.valueOf(++next));
        java.util.Collections.sort(out);
        return out;
    }

    /** Every boss leaves exactly one piece of equipment, always the same, and no other boss has it. */
    @GameTest(template = "empty", batch = "relics5", timeoutTicks = 200)
    public static void bossTrophies(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        ServerPlayer player = survivor(t);
        var owner = new java.util.HashMap<net.minecraft.world.item.Item, String>();
        for (var realm : com.veilrealms.realm.Realm.values()) for (var each : realm.bosses) {
            var type = each.type().get();
            String id = com.veilrealms.realm.Bestiary.id(type);
            var boss = type.create(level);
            boss.moveTo(t.absoluteVec(new Vec3(8, 2, 8)));
            var table = level.getServer().reloadableRegistries().getLootTable(type.getDefaultLootTable());
            net.minecraft.world.item.Item trophy = null;
            for (int kill = 0; kill < 30; kill++) {
                var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, boss)
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, boss.position()).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DAMAGE_SOURCE, player.damageSources().playerAttack(player))
                        .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ENTITY);
                // equipment does not stack; materials do
                var gear = table.getRandomItems(params).stream().filter(i -> i.getMaxStackSize() == 1).toList();
                t.assertTrue(gear.size() == 1 && gear.get(0).getCount() == 1, id + " leaves " + gear);
                t.assertTrue(trophy == null || trophy == gear.get(0).getItem(), id + " leaves " + trophy + " and " + gear);
                trophy = gear.get(0).getItem();
            }
            String other = owner.put(trophy, id);
            t.assertTrue(other == null, id + " and " + other + " both leave " + trophy);
            t.assertTrue(com.veilrealms.realm.Bestiary.of(type).stacks().get(0).is(trophy), "the encyclopedia of " + id + " does not start with " + trophy);
            var made = trophy;
            t.assertTrue(level.getRecipeManager().getRecipes().stream().noneMatch(r -> r.value().getResultItem(level.registryAccess()).is(made)), trophy + " can be crafted as well");
            LOG.info("[VR] {} always leaves {}", id, trophy);
            boss.discard();
        }
        t.assertTrue(owner.size() == 20, "trophies: " + owner.size());
        player.discard();
        pass(t);
    }

    /** A weapon of a lesser boss is about as strong as the swords of its realm: per second, without its power. */
    @GameTest(template = "empty", batch = "relics3", timeoutTicks = 200)
    public static void relicStrength(GameTestHelper t) {
        String[][] all = {{"moonfang_sabre", "10.4", "12.8", "2"}, {"silk_rapier", "10.4", "12.8", "0"}, {"cragbreaker", "10.4", "12.8", "0"}, {"avalanche", "12.8", "14.4", "0"}, {"tempest_edge", "14.4", "16", "2.85"}, {"nightwing_blade", "14.4", "16", "0"}, {"tidefang", "14.4", "17.6", "2.1"}, {"forsaken_greatsword", "14.4", "17.6", "0"}};
        for (String[] each : all) {
            double[] v = {1, 4};
            item(each[0]).getDefaultInstance().getAttributeModifiers().forEach(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
                if (attribute.is(Attributes.ATTACK_DAMAGE)) v[0] += modifier.amount();
                if (attribute.is(Attributes.ATTACK_SPEED)) v[1] += modifier.amount();
            });
            double second = v[0] * v[1] + Double.parseDouble(each[3]);
            LOG.info("[VR] {} {} damage, {} times a second, {} a second with its edge", each[0], v[0], v[1], second);
            t.assertTrue(second >= Double.parseDouble(each[1]) - 0.01 && second <= Double.parseDouble(each[2]) + 0.01, each[0] + " does not fit its realm: " + second);
        }
        pass(t);
    }
}