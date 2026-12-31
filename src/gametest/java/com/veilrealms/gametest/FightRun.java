package com.veilrealms.gametest;

import com.veilrealms.Veilrealms;
import com.veilrealms.block.BossAltarBlock;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.Spell;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.slf4j.Logger;

/**
 * Dev tool: with -Dveilrealms.fights=0,1 the client wakes those bosses in their own lairs, lets a simple bot
 * fight them in survival mode, and saves the picture several times a second under out/<lair>.
 */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
public final class FightRun {
    private static final Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final int[] FIGHTS = Arrays.stream(System.getProperty("veilrealms.fights", "").split(",")).filter(s -> !s.isBlank()).mapToInt(Integer::parseInt).toArray();
    private static final int TRAVEL = 140, LIMIT = 20 * 45, AFTER = 45, WIDTH = 640, HEIGHT = 360;
    /** For somebody who watches live: whole fights, nothing is saved. */
    private static final boolean WATCH = System.getenv("VEILREALMS_WATCH") != null;
    /** Only the mini-game of Pandea (the newer one) or Void, right after the boss has awoken. */
    private static final boolean GAME = System.getenv("VEILREALMS_GAME") != null;
    private static int played;
    private static final int WHOLE = 20 * 240, HURRY = 20 * 110, SHOW = 20 * 440;
    private static final long FRAME_NANOS = 80_000_000L;

    private static final ExecutorService WRITER = Executors.newFixedThreadPool(3);
    private static boolean started;
    private static int total, index = -1, clock, over;
    private static volatile BlockPos altar;
    private static volatile net.minecraft.server.level.ServerLevel arena;
    private static RealmBoss boss;
    private static long nextFrame;
    private static int frame;
    private static boolean recording;
    private static String skill = "";

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (FIGHTS.length == 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (++total > (WATCH ? 20 * 270 * FIGHTS.length + (Arrays.stream(FIGHTS).anyMatch(i -> i > 14) ? 20 * 220 : 0) : 0) + 20 * (50 + 60 * FIGHTS.length + 30 * (int) Arrays.stream(FIGHTS).filter(i -> i == 13).count() + 90 * (int) Arrays.stream(FIGHTS).filter(i -> i == 9 || i == 14 || i > 14).count())) Runtime.getRuntime().halt(2); // never leave a stuck window behind
        if (!started) {
            if (!(mc.screen instanceof TitleScreen title) || mc.getOverlay() != null) return;
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.gamma().set(1.0);
            ScreenshotRun.createWorld(mc, title);
            return;
        }
        LocalPlayer player = mc.player;
        MinecraftServer server = mc.getSingleplayerServer();
        if (player == null || mc.level == null || server == null) return;
        if (index < 0) {
            next(mc, server);
            return;
        }
        if (altar == null) return; // the server is still looking for the lair
        clock++;
        mc.getToasts().clear();
        mc.gui.getChat().clearMessages(false);
        if (clock == TRAVEL) {
            follow(player);
            recording = true;
            frame = 0;
            server.execute(() -> {
                var level = arena;
                BlockState state = level.getBlockState(altar);
                ((BossAltarBlock) state.getBlock()).awaken(level, altar, state);
            });
        }
        if (clock <= TRAVEL) return;
        if (boss == null) {
            for (var e : mc.level.entitiesForRendering()) if (e instanceof RealmBoss b && b.distanceTo(player) < 60) boss = b;
        }
        follow(player);
        if (boss != null && WATCH && clock % 40 == 0) {
            int id = boss.getId();
            Vec3 p = player.position().subtract(Vec3.atBottomCenterOf(altar)), b = boss.position().subtract(Vec3.atBottomCenterOf(altar));
            String at = String.format("%d s frame %d player %.0f %.0f %.0f boss %.0f %.0f %.0f health %.0f", (clock - TRAVEL) / 20, frame, p.x, p.y, p.z, b.x, b.y, b.z, boss.getHealth());
            server.execute(() -> LOG.info("[VR] watch {} target {}", at, arena.getEntity(id) instanceof RealmBoss real ? real.getTarget() == null ? "NONE" : "yes" : "gone"));
        }
        if (GAME && boss != null) {
            int id = boss.getId(), now = clock;
            server.execute(() -> {
                var trial = arena.getEntity(id) instanceof com.veilrealms.entity.boss.Pandea p ? p.vigil() : null;
                if (now == TRAVEL + 56 && arena.getEntity(id) instanceof com.veilrealms.entity.boss.Magician m) m.curtain().begin(arena);
                var stars = arena.getEntity(id) instanceof com.veilrealms.entity.boss.TheVoid lord ? lord.starfall() : null;
                boolean active = arena.getEntity(id) instanceof com.veilrealms.entity.boss.Magician m ? m.curtain().isActive() : trial != null ? trial.isActive() : stars != null && stars.isActive();
                if (now == TRAVEL + 56) {
                    if (trial != null) trial.begin(arena);
                    if (stars != null) stars.begin(arena);
                } else if (now > TRAVEL + 60 && !active && played == 0) played = now;
                if (now % 10 == 0 && active) played = 0;
            });
            if (played > 0 && clock > played + 30) {
                played = 0;
                next(mc, server);
                return;
            }
        }
        if (gentle() && boss != null) pace(server, player);
        if (boss != null && boss.isAlive()) fight(mc, player);
        else release(mc.options);
        if (boss != null && !boss.isAlive()) over++;
        if (WATCH && clock == TRAVEL + (gentle() ? 20 * 370 : HURRY)) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "effect give @p minecraft:strength 1000 40 true")); // so that every fight comes to its end
        if (clock > TRAVEL + (gentle() ? SHOW : WATCH ? WHOLE : FIGHTS[index] == 9 || FIGHTS[index] > 13 ? 20 * 75 : FIGHTS[index] == 13 ? 20 * 55 : FIGHTS[index] == 14 || FIGHTS[index] == 11 ? 20 * 60 : LIMIT) || over > (WATCH ? 100 : AFTER)) {
            LOG.info("[VR] fight {} frames {} boss health {} player health {}", ScreenshotRun.boss("" + FIGHTS[index]).lair(), frame, boss == null ? -1 : boss.getHealth(), player.getHealth());
            next(mc, server);
        }
    }

    private static void next(Minecraft mc, MinecraftServer server) {
        recording = false;
        release(mc.options);
        if (++index >= FIGHTS.length) {
            WRITER.shutdown();
            try {
                WRITER.awaitTermination(20, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            mc.stop();
            return;
        }
        clock = over = played = 0;
        budget = spent = 0;
        healthBefore = -1;
        captions.clear();
        boss = null;
        altar = null;
        eye = look = null;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc.options.hideGui = false;
        server.execute(() -> {
            var lair = ScreenshotRun.Lair.find(server, ScreenshotRun.boss("" + FIGHTS[index]));
            for (var p : server.getPlayerList().getPlayers()) for (Spell s : List.of(Spell.GLACIAL_LANCE, Spell.CHAIN_LIGHTNING, Spell.FROST_NOVA)) Magic.set(p, Magic.get(p).learn(s).withMana(100));
            arena = lair.level();
            String in = "execute in " + arena.dimension().location() + " run ";
            BlockPos a = lair.altar();
            BlockPos stand = lair.away(10);
            float yaw = (float) Math.toDegrees(Math.atan2(-(a.getX() - stand.getX()), a.getZ() - stand.getZ()));
            List<String> commands = new ArrayList<>(List.of("gamerule sendCommandFeedback false", "gamerule doMobSpawning false", "gamerule announceAdvancements false", "gamemode survival @p", "effect clear @p",
                    "effect give @p minecraft:resistance 1000 2 true", "effect give @p minecraft:regeneration 1000 2 true", "effect give @p minecraft:strength 1000 " + (gentle() ? 2 : FIGHTS[index] > 13 || FIGHTS[index] == 9 ? 20 : FIGHTS[index] > 9 ? 13 : FIGHTS[index] == 6 ? 30 : FIGHTS[index] > 4 ? 14 : 5) + " true", "effect give @p minecraft:saturation 1000 0 true",
                    "item replace entity @p weapon.mainhand with veilrealms:hollow_blade", "item replace entity @p weapon.offhand with veilrealms:stormite_staff", "item replace entity @p hotbar.1 with bow[enchantments={levels:{\"minecraft:power\":12}}]", "item replace entity @p hotbar.2 with arrow 64",
                    "item replace entity @p armor.head with veilrealms:stormite_helmet", "item replace entity @p armor.chest with veilrealms:stormite_chestplate", "item replace entity @p armor.legs with veilrealms:stormite_leggings", "item replace entity @p armor.feet with veilrealms:stormite_boots",
                    in + "tp @p " + (stand.getX() + 0.5) + " " + stand.getY() + " " + (stand.getZ() + 0.5) + " " + yaw + " 5",
                    in + "kill @e[type=!player,type=!item,distance=..60,x=" + a.getX() + ",y=" + a.getY() + ",z=" + a.getZ() + "]"));
            for (String c : commands) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
            altar = a;
        });
    }

    // ---------------------------------------------------------------- the bot
    private static void fight(Minecraft mc, LocalPlayer player) {
        if (boss instanceof com.veilrealms.entity.boss.Jenivia && pullChains(mc, player)) return;
        if (boss instanceof com.veilrealms.entity.boss.Pandea && (findHer(mc, player) || carryLight(mc, player))) return;
        if (boss instanceof com.veilrealms.entity.boss.TheVoid && playStars(mc, player)) return;
        if (boss instanceof com.veilrealms.entity.boss.Magician && breakBoxes(mc, player)) return;
        if (boss instanceof com.veilrealms.entity.boss.Hydra hydra && clock > TRAVEL + 55 && fightHydra(mc, player, hydra)) return;
        if (boss instanceof com.veilrealms.entity.boss.Dragoon && clock > TRAVEL + 55 && shootCrystals(mc, player)) return;
        var shrine = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.Sanctuary.class, player.getBoundingBox().inflate(70), e -> e.state() == com.veilrealms.entity.boss.Sanctuary.State.ATTACKED).stream().findFirst().orElse(null);
        net.minecraft.world.entity.LivingEntity foe = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.FallenOne.class, player.getBoundingBox().inflate(40), e -> e.isAlive() && !e.isRising()).stream()
                .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(shrine == null ? player : shrine))).map(e -> (net.minecraft.world.entity.LivingEntity) e).orElse(boss);
        if (boss instanceof com.veilrealms.entity.boss.Jenivia) foe = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.BabyDragon.class, player.getBoundingBox().inflate(5), net.minecraft.world.entity.LivingEntity::isAlive).stream()
                .min(java.util.Comparator.comparingDouble(player::distanceToSqr)).map(e -> (net.minecraft.world.entity.LivingEntity) e).orElse(foe);
        // a ghost that is too close, then the walls that they come out of
        if (boss instanceof com.veilrealms.entity.boss.Magician) foe = player.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, player.getBoundingBox().inflate(40), e -> e.isAlive() && (e instanceof com.veilrealms.entity.boss.PhantomMatrix && e.tickCount > 260 || e instanceof com.veilrealms.entity.boss.PhantomGhost && e.distanceTo(player) < 4)).stream()
                .min(java.util.Comparator.comparingDouble(player::distanceToSqr)).map(e -> (net.minecraft.world.entity.LivingEntity) e).orElse(foe);
        // her realm is shown for a while, then its crystals are broken
        if (gentle()) foe = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.RealmCrystal.class, player.getBoundingBox().inflate(40), e -> e.isAlive() && e.tickCount > 240).stream()
                .min(java.util.Comparator.comparingDouble(player::distanceToSqr)).map(e -> (net.minecraft.world.entity.LivingEntity) e).orElse(foe);
        Vec3 to = foe.position().add(0, foe.getBbHeight() * 0.55, 0).subtract(player.getEyePosition());
        double flat = Math.hypot(to.x, to.z), reach = 2.6 + foe.getBbWidth() / 2;
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, flat));
        player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - player.getYRot()) * 0.35F, -25, 25));
        player.setXRot(Mth.clamp(player.getXRot() + (pitch - player.getXRot()) * 0.3F, -35, 35));

        Options keys = mc.options;
        boolean awake = clock > TRAVEL + 55;
        if (boss instanceof com.veilrealms.entity.boss.TheVoid lord) {
            String now = lord.forceSign() < 0 ? "sign" : lord.forceSign() > 0 ? "force" : lord.isPulling() ? "hole" : lord.shieldsUnbreakable() ? "bow" : "";
            if (!now.equals(skill) && !now.isEmpty()) LOG.info("[VR] frame {}: {}", frame, now);
            skill = now;
            keys.keyUse.setDown(false);
            player.getInventory().selected = lord.shieldsUnbreakable() ? 1 : 0;
            if (lord.forceSign() != 0) { // away from him, but around the arena instead of over its edge
                Vec3 away = player.position().subtract(boss.position()).multiply(1, 0, 1).normalize(), out = player.position().subtract(Vec3.atBottomCenterOf(altar)).multiply(1, 0, 1);
                if (out.length() > 15) {
                    Vec3 side = new Vec3(-out.z, 0, out.x).normalize();
                    away = side.scale(side.dot(away) < 0 ? -1 : 1).add(out.normalize().scale(-0.35));
                }
                float turn = (float) Math.toDegrees(Math.atan2(-away.x, away.z));
                player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(turn - player.getYRot()) * 0.6F, -60, 60));
                release(keys);
                keys.keyUp.setDown(true);
                keys.keySprint.setDown(true);
                keys.keyJump.setDown(player.horizontalCollision);
                keys.keyLeft.setDown(player.horizontalCollision);
                return;
            }
            if (lord.shieldsUnbreakable()) {
                release(keys);
                keys.keyDown.setDown(flat < 6);
                keys.keyUp.setDown(flat > 13);
                keys.keyUse.setDown(!player.isUsingItem() || player.getTicksUsingItem() < 22);
                return;
            }
        }
        var signs = player.level().getEntitiesOfClass(com.veilrealms.entity.MagicCircle.class, player.getBoundingBox().inflate(40), c -> dangerous(c));
        Vec3 goal = null;
        if (awake && signs.stream().anyMatch(c -> covers(c, player.position()))) {
            // out of every circle, to the nearest free place
            for (double r = 1; r < 16 && goal == null; r += 1) for (int k = 0; k < 24 && goal == null; k++) {
                Vec3 p = player.position().add(Math.cos(k * Math.PI / 12) * r, 0, Math.sin(k * Math.PI / 12) * r);
                if (signs.stream().noneMatch(c -> covers(c, p)) && p.distanceTo(Vec3.atBottomCenterOf(altar)) < 34) goal = p;
            }
        }
        if (awake && goal == null) for (var device : player.level().getEntitiesOfClass(com.veilrealms.entity.boss.PowerDevice.class, player.getBoundingBox().inflate(60), d -> !d.isRunning())) {
            if (goal == null || device.distanceTo(player) < goal.distanceTo(player.position())) goal = device.position();
            if (device.distanceTo(player) < 3) mc.gameMode.interact(player, device, InteractionHand.MAIN_HAND);
        }
        if (awake && goal == null && shrine != null && shrine.distanceTo(player) > 7) goal = shrine.position(); // stay with it while it is attacked
        if (goal != null) {
            Vec3 way = goal.subtract(player.position());
            float turn = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(turn - player.getYRot()) * 0.7F, -70, 70));
            release(keys);
            keys.keyUp.setDown(Math.abs(Mth.wrapDegrees(turn - player.getYRot())) < 50);
            keys.keySprint.setDown(true);
            keys.keyJump.setDown(player.horizontalCollision);
            keys.keyLeft.setDown(player.horizontalCollision);
            return;
        }
        boolean high = awake && !gentle() && foe.getY() - player.getY() > 3.2;
        player.getInventory().selected = high ? 1 : 0;
        keys.keyUse.setDown(high && (!player.isUsingItem() || player.getTicksUsingItem() < 22));
        if (high) {
            player.setXRot(Mth.clamp(pitch, -80, 35));
            keys.keyUp.setDown(false);
            keys.keyDown.setDown(false);
            keys.keyJump.setDown(false);
            return;
        }
        // step back from a wind-up, otherwise close in and circle
        boolean danger = awake && foe == boss && boss.isCasting() && flat < 9;
        keys.keyUp.setDown(awake && !danger && flat > reach);
        keys.keyDown.setDown(danger);
        keys.keySprint.setDown(awake && !danger && flat > 6);
        boolean left = clock / 30 % 2 == 0;
        keys.keyLeft.setDown(awake && left);
        keys.keyRight.setDown(awake && !left);
        // no step over the edge
        for (KeyMapping k : List.of(keys.keyUp, keys.keyDown, keys.keyLeft, keys.keyRight)) {
            double turn = Math.toRadians(player.getYRot() + (k == keys.keyUp ? 0 : k == keys.keyDown ? 180 : k == keys.keyLeft ? -90 : 90));
            BlockPos ahead = BlockPos.containing(player.getX() - Math.sin(turn) * 3, player.getY() - 0.5, player.getZ() + Math.cos(turn) * 3);
            if (IntStream.range(0, 3).allMatch(i -> player.level().getBlockState(ahead.below(i)).getCollisionShape(player.level(), ahead).isEmpty())) k.setDown(false);
        }
        keys.keyJump.setDown(awake && (danger && clock % 14 == 0 || player.horizontalCollision));
        if (!awake || gentle() && foe == boss && spent > budget && !exposed()) return;
        if (flat < reach + 0.4 && player.getAttackStrengthScale(0) >= 1 && player.hasLineOfSight(foe)) {
            mc.gameMode.attack(player, foe);
            player.swing(InteractionHand.MAIN_HAND);
        } else if (clock % 35 == 0) {
            int slot = 1 + clock / 35 % 3;
            Spell spell = Magic.get(player).slots().get(slot).orElse(null);
            if (spell == null || Magic.get(player).mana() < Magic.cost(player, spell)) return;
            KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(new int[] {'R', 'G', 'V', 'B'}[slot]));
        }
    }

    // ---------------------------------------------------------------- Pandea for somebody who wants to see all of her skills
    private static double budget, spent;
    private static float healthBefore = -1;
    private static Vec3 bossBefore = Vec3.ZERO;
    private static int clonesBefore;
    /** What she is doing, and until when it is written on the screen. */
    private static final java.util.Map<String, Integer> captions = new java.util.LinkedHashMap<>();

    private static boolean gentle() {
        return WATCH && index >= 0 && index < FIGHTS.length && FIGHTS[index] == 19;
    }

    private static boolean exposed() {
        return arena.getEntity(boss.getId()) instanceof com.veilrealms.entity.boss.Pandea real && real.isHelpless();
    }

    private static void caption(String text, int ticks) {
        if (!captions.containsKey(text)) LOG.info("[VR] show at {} s, health {}: {}", (clock - TRAVEL) / 20, boss.getHealth(), text);
        captions.put(text, clock + ticks);
    }

    /** The bot may only take a few hearts a second from her, and more in her second life. Reads from the world which skill she uses. */
    private static void pace(MinecraftServer server, LocalPlayer player) {
        boolean second = boss.getMaxHealth() > 1300, masks = !player.level().getEntitiesOfClass(com.veilrealms.entity.boss.ShadowMask.class, player.getBoundingBox().inflate(60), e -> true).isEmpty();
        if (healthBefore >= 0 && boss.getHealth() < healthBefore && !exposed()) spent += healthBefore - boss.getHealth();
        if (healthBefore >= 0 && boss.getHealth() > healthBefore + 500) {
            caption("PANDEA'S RESURRECTION", 120);
            spent = budget = 0;
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "effect give @p minecraft:strength 1000 12 true"));
        }
        healthBefore = boss.getHealth();
        if (!masks && clock > TRAVEL + 55) budget += (second ? 32 : 4.5) / 20;
        var real = arena.getEntity(boss.getId());
        Vec3 now = real == null ? boss.position() : real.position();
        int clones = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.ShadowClone.class, player.getBoundingBox().inflate(60), e -> e.isAlive()).size();
        if (clones > clonesBefore) caption("SHADOW CLONE", 60);
        clonesBefore = clones;
        boolean candles = !player.level().getEntitiesOfClass(com.veilrealms.entity.boss.VigilLight.class, player.getBoundingBox().inflate(60), e -> true).isEmpty();
        if (candles) caption("THE LAST LIGHT (mini-game)", 5);
        if (masks) caption("SHADOW MASQUERADE (mini-game)", 5);
        else if (!candles && clock > TRAVEL + 60 && !exposed() && now.distanceTo(bossBefore) > 1.8) caption("SHADOW WALKER", 40);
        bossBefore = now;
        if (boss.isCasting()) caption("PANDEMIC HORROR", 40);
        if (!player.level().getEntitiesOfClass(com.veilrealms.entity.boss.RealmCrystal.class, player.getBoundingBox().inflate(60), e -> e.isAlive()).isEmpty()) caption("REALM EXPANSION", 5);
        if (player.hasEffect(com.veilrealms.registry.ModEffects.SHADOW_MARK)) caption("SHADOW ASSASSINATION", 5);
        captions.values().removeIf(until -> until < clock);
    }

    /** The bot of the show is not allowed to die. */
    @SubscribeEvent
    static void undying(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (!gentle() || !(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)) return;
        LOG.info("[VR] the bot would have died: {}", event.getSource().getMsgId());
        event.setCanceled(true);
        p.setHealth(p.getMaxHealth());
    }

    @SubscribeEvent
    static void captions(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
        if (!recording || !gentle()) return;
        var gui = event.getGuiGraphics();
        int y = gui.guiHeight() / 2 - 20;
        for (String text : List.copyOf(captions.keySet())) {
            gui.pose().pushPose();
            gui.pose().translate(8, y, 0);
            gui.pose().scale(1.5F, 1.5F, 1);
            gui.drawString(Minecraft.getInstance().font, text, 0, 0, text.startsWith("PANDEA") ? 0xFFFF5A5A : 0xFF9CFF5A);
            gui.pose().popPose();
            y += 17;
        }
    }

    private static int locked = -1;

    private static int broodSeen;

    /** Chains of Exile: to the nearest free chain, take it, walk away from her while it is green, sneak while it is red. */
    private static boolean pullChains(Minecraft mc, LocalPlayer player) {
        int brood = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.BabyDragon.class, player.getBoundingBox().inflate(60), net.minecraft.world.entity.LivingEntity::isAlive).size();
        if (brood != broodSeen) LOG.info("[VR] frame {} at {} s: {} babies", frame, (clock - TRAVEL) / 20, brood);
        broodSeen = brood;
        var chains = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.ExileChain.class, player.getBoundingBox().inflate(60), c -> true);
        int now = chains.isEmpty() ? -1 : (int) chains.stream().filter(com.veilrealms.entity.boss.ExileChain::isLocked).count();
        if (now != locked) LOG.info("[VR] frame {} at {} s: {} chains locked of {}", frame, (clock - TRAVEL) / 20, now, chains.size());
        locked = now;
        if (chains.isEmpty() || now == chains.size()) return false;
        release(mc.options);
        if (clock % 20 == 0) LOG.info("[VR] chainbot at {} s: at {} ground {} wall {} lava {} held {} nearest {}", (clock - TRAVEL) / 20, player.position().subtract(chains.get(0).position()).toString(), player.onGround(), player.horizontalCollision, player.isInLava(), chains.stream().filter(c -> c.holder() == player).count(), chains.stream().filter(c -> !c.isLocked() && c.holder() == null).map(c -> String.format("%.1f %.1f %.1f", c.getX() - player.getX(), c.getY() - player.getY(), c.getZ() - player.getZ())).toList());
        var mine = chains.stream().filter(c -> c.holder() == player).findFirst().orElse(null);
        Vec3 middle = Vec3.ZERO;
        for (var c : chains) middle = middle.add(c.position().scale(1.0 / chains.size()));
        if (mine == null) {
            var free = chains.stream().filter(c -> !c.isLocked() && c.holder() == null).min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
            if (free == null) return true;
            Vec3 way = free.position().subtract(player.position()), out = player.position().subtract(middle).multiply(1, 0, 1);
            if (free.distanceTo(player) < 2.8) {
                if (clock % 5 == 0) mc.gameMode.interact(player, free, InteractionHand.MAIN_HAND);
                return true;
            }
            if (way.normalize().dot(out.normalize()) < -0.3) { // around the pool, not through it
                Vec3 side = new Vec3(-out.z, 0, out.x).normalize();
                way = side.scale(side.dot(way) < 0 ? -1 : 1).add(out.normalize().scale(out.length() < 13 ? 0.4 : -0.1));
            }
            walk(mc, player, way);
            mc.options.keySprint.setDown(true);
            return true;
        }
        Vec3 out = player.position().subtract(middle).multiply(1, 0, 1);
        boolean brace = mine.signal() == com.veilrealms.entity.boss.ExileChain.Signal.BRACE;
        mc.options.keyShift.setDown(brace);
        if (!brace && out.length() < 21) walk(mc, player, out);
        if (player.getAttackStrengthScale(0) > 0.95F) player.level().getEntitiesOfClass(com.veilrealms.entity.boss.BabyDragon.class, player.getBoundingBox().inflate(2.8), net.minecraft.world.entity.LivingEntity::isAlive).stream().findFirst().ifPresent(b -> {
            mc.gameMode.attack(player, b);
            player.swing(InteractionHand.MAIN_HAND);
        });
        return true;
    }

    private static com.veilrealms.entity.boss.ShadowMask.Mood mood;

    /** Shadow Masquerade: watches from the middle, out of the way of every curse, and then goes to the right one. It asks the server which one that is. */
    private static boolean findHer(Minecraft mc, LocalPlayer player) {
        var masks = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.ShadowMask.class, player.getBoundingBox().inflate(60), e -> true);
        var now = masks.isEmpty() ? null : masks.get(0).mood();
        if (now != mood) LOG.info("[VR] frame {} at {} s: {} figures {}", frame, (clock - TRAVEL) / 20, masks.size(), mood = now);
        if (masks.isEmpty()) return false;
        release(mc.options);
        Vec3 goal = Vec3.atBottomCenterOf(altar).add(3, 0, 0);
        var truth = arena.getEntity(boss.getId()) instanceof com.veilrealms.entity.boss.Pandea real ? real.masquerade().truth() : null;
        var her = truth == null ? null : player.level().getEntity(truth.getId());
        if (now == com.veilrealms.entity.boss.ShadowMask.Mood.GUESS && her != null) {
            goal = her.position();
            if (her.distanceTo(player) < 2.8 && clock % 10 == 0) {
                mc.gameMode.attack(player, her);
                player.swing(InteractionHand.MAIN_HAND);
            }
        }
        var signs = player.level().getEntitiesOfClass(com.veilrealms.entity.MagicCircle.class, player.getBoundingBox().inflate(40), c -> dangerous(c));
        if (signs.stream().anyMatch(c -> covers(c, player.position()))) {
            var sign = signs.stream().filter(c -> covers(c, player.position())).findFirst().orElseThrow();
            Vec3 away = player.position().subtract(sign.position()).multiply(1, 0, 1);
            walk(mc, player, away.length() < 0.1 ? new Vec3(1, 0, 0.3) : away);
        } else if (goal.distanceTo(player.position()) > 1.6) walk(mc, player, goal.subtract(player.position()));
        else if (her != null) player.setYRot((float) Math.toDegrees(Math.atan2(player.getX() - her.getX(), her.getZ() - player.getZ())));
        return true;
    }

    private static int candlesLit = -1;

    /** The Last Light: to the nearest fire for a flame, to the nearest dead candle with it, never running, and strikes at the shadows that come close. */
    private static boolean carryLight(Minecraft mc, LocalPlayer player) {
        var lights = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.VigilLight.class, player.getBoundingBox().inflate(60), e -> true);
        if (lights.isEmpty()) return false;
        int lit = (int) lights.stream().filter(l -> l.kind() == com.veilrealms.entity.boss.VigilLight.Kind.CANDLE && l.isLit()).count();
        if (lit != candlesLit) LOG.info("[VR] frame {} at {} s: {} candles lit", frame, (clock - TRAVEL) / 20, candlesLit = lit);
        release(mc.options);
        player.setXRot(8);
        boolean flame = lights.stream().anyMatch(l -> l.kind() == com.veilrealms.entity.boss.VigilLight.Kind.FLAME && l.carrier() == player);
        var close = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.NightStalker.class, player.getBoundingBox().inflate(3.2), e -> true).stream().min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        if (close != null && player.getAttackStrengthScale(0) > 0.95F) {
            Vec3 to = close.position().subtract(player.position());
            float turn = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - player.getYRot());
            player.setYRot(player.getYRot() + Mth.clamp(turn, -35, 35));
            if (Math.abs(turn) < 40) {
                mc.gameMode.attack(player, close);
                player.swing(InteractionHand.MAIN_HAND);
            }
            return true;
        }
        lights.stream().filter(l -> l.kind() != com.veilrealms.entity.boss.VigilLight.Kind.FLAME && l.isLit() != flame).min(java.util.Comparator.comparingDouble(player::distanceToSqr)).ifPresent(l -> walk(mc, player, l.position().subtract(player.position())));
        return true;
    }

    private static int starsFed = -1;

    /** Feed the Black Hole: behind the nearest star, look through it at the hole, strike. */
    private static boolean playStars(Minecraft mc, LocalPlayer player) {
        var stars = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.LostStar.class, player.getBoundingBox().inflate(60), e -> true);
        if (stars.isEmpty()) return false;
        int fed = arena.getEntity(boss.getId()) instanceof com.veilrealms.entity.boss.TheVoid real ? real.starfall().fed() : 0;
        if (fed != starsFed) LOG.info("[VR] frame {} at {} s: {} stars in the hole", frame, (clock - TRAVEL) / 20, starsFed = fed);
        release(mc.options);
        Vec3 hole = arena.getEntity(boss.getId()) instanceof com.veilrealms.entity.boss.TheVoid real ? VeilrealmsTests.lead(real.starfall(), player.position()) : stars.get(0).hole();
        var star = stars.stream().min(java.util.Comparator.comparingDouble(e -> behind(e, hole).distanceToSqr(player.position()))).orElseThrow();
        Vec3 way = behind(star, hole).subtract(player.position()).multiply(1, 0, 1), out = player.position().subtract(hole).multiply(1, 0, 1);
        if (way.length() > 0.8) {
            if (out.length() < 8 && way.normalize().dot(out.normalize()) < 0) { // around the hole, not into it
                Vec3 side = new Vec3(-out.z, 0, out.x).normalize();
                way = side.scale(side.dot(way) < 0 ? -1 : 1).add(out.normalize().scale(0.5));
            }
            walk(mc, player, way);
            mc.options.keySprint.setDown(way.length() > 5);
            return true;
        }
        Vec3 to = hole.subtract(player.position());
        float turn = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(turn - player.getYRot()) * 0.7F, -60, 60));
        player.setXRot(20);
        boolean moment = !(arena.getEntity(boss.getId()) instanceof com.veilrealms.entity.boss.TheVoid lord) || lord.starfall().isLow((int) VeilrealmsTests.flight(star.position(), hole));
        if (Math.abs(Mth.wrapDegrees(turn - player.getYRot())) < 4 && moment && clock % 3 == 0) {
            mc.gameMode.attack(player, star);
            player.swing(InteractionHand.MAIN_HAND);
        }
        return true;
    }

    private static Vec3 behind(com.veilrealms.entity.boss.LostStar star, Vec3 hole) {
        Vec3 out = star.position().subtract(hole).multiply(1, 0, 1).normalize();
        return new Vec3(star.getX() + out.x * 1.9, altar.getY(), star.getZ() + out.z * 1.9);
    }

    private static void walk(Minecraft mc, LocalPlayer player, Vec3 way) {
        float turn = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(turn - player.getYRot()) * 0.6F, -60, 60));
        mc.options.keyUp.setDown(Math.abs(Mth.wrapDegrees(turn - player.getYRot())) < 50);
        mc.options.keyJump.setDown(player.horizontalCollision);
    }

    private static int crystalsLeft = -1, steady;
    private static Vec3 stood = Vec3.ZERO;

    /** The Dragoon's crystals first: stands still and takes them down with the bow, the nearest one before the others. */
    private static boolean shootCrystals(Minecraft mc, LocalPlayer player) {
        var all = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.StormCrystal.class, player.getBoundingBox().inflate(90), net.minecraft.world.entity.LivingEntity::isAlive);
        if (all.size() != crystalsLeft) LOG.info("[VR] {} crystals left after {} s, dragon health {}", crystalsLeft = all.size(), (clock - TRAVEL) / 20, boss.getHealth());
        if (clock > TRAVEL + 20 * 90) return false;
        if (player.level().getEntitiesOfClass(com.veilrealms.entity.MagicCircle.class, player.getBoundingBox().inflate(40), c -> dangerous(c)).stream().anyMatch(c -> covers(c, player.position()))) return false;
        var crystal = all.stream().filter(player::hasLineOfSight).min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        if (crystal == null) return false;
        Vec3 to = crystal.getBoundingBox().getCenter().subtract(player.getEyePosition().subtract(0, 0.1, 0));
        double time = Math.log(1 - Math.min(250, to.length()) / 300) / Math.log(0.99), flat = Math.hypot(to.x, to.z); // speed 3, one percent lost in every tick
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y + 0.025 * time * time, flat));
        release(mc.options);
        player.getInventory().selected = 1;
        player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - player.getYRot()) * 0.5F, -30, 30));
        player.setXRot(player.getXRot() + Mth.clamp((pitch - player.getXRot()) * 0.5F, -30, 30));
        // the server knows where the bot looked one tick ago, and an arrow takes the speed of its archer along
        boolean aimed = Math.abs(Mth.wrapDegrees(yaw - player.getYRot())) < 0.4 && Math.abs(pitch - player.getXRot()) < 0.4 && stood.distanceTo(player.position()) < 0.03 && boss.getBoundingBox().inflate(0.5).clip(player.getEyePosition(), crystal.getBoundingBox().getCenter()).isEmpty();
        stood = player.position();
        steady = aimed ? steady + 1 : 0;
        mc.options.keyUse.setDown(!player.isUsingItem() || player.getTicksUsingItem() < 21 || steady < 3);
        return true;
    }

    private static final java.util.Set<com.veilrealms.entity.MagicCircle.Kind> DANGEROUS = java.util.EnumSet.of(com.veilrealms.entity.MagicCircle.Kind.THUNDER, com.veilrealms.entity.MagicCircle.Kind.JUDGEMENT, com.veilrealms.entity.MagicCircle.Kind.SIGIL,
            com.veilrealms.entity.MagicCircle.Kind.FIELD, com.veilrealms.entity.MagicCircle.Kind.FIRE, com.veilrealms.entity.MagicCircle.Kind.METEOR, com.veilrealms.entity.MagicCircle.Kind.BOMB, com.veilrealms.entity.MagicCircle.Kind.TILE, com.veilrealms.entity.MagicCircle.Kind.CARD, com.veilrealms.entity.MagicCircle.Kind.BURST, com.veilrealms.entity.MagicCircle.Kind.TOXIC, com.veilrealms.entity.MagicCircle.Kind.SWORD);

    private static String heads = "";

    /** Out of every sign, with a gap of the great wheel, fetches fire when there is a stump, and otherwise strikes at the lowest head. */
    private static boolean fightHydra(Minecraft mc, LocalPlayer player, com.veilrealms.entity.boss.Hydra hydra) {
        var states = com.veilrealms.entity.boss.Hydra.State.values();
        String now = hydra.move() + " " + Arrays.stream(states).map(s -> s + " " + hydra.count(s)).toList() + (hydra.isHelpless() ? " helpless" : "");
        if (!now.equals(heads)) LOG.info("[VR] frame {} at {} s: {} health {}", frame, (clock - TRAVEL) / 20, heads = now, boss.getHealth());
        release(mc.options);
        var real = arena.getEntity(hydra.getId()) instanceof com.veilrealms.entity.boss.Hydra r ? r : null;
        if (real != null && hydra.move() == com.veilrealms.entity.boss.Hydra.Move.WRATH && real.spokeCount() > 0) {
            Vec3 out = player.position().subtract(hydra.position());
            double part = 2 * Math.PI / real.spokeCount(), mine = Math.atan2(out.z, out.x), gap = real.spokeAngle() + (Math.floor((mine - real.spokeAngle()) / part) + 0.5) * part;
            Vec3 goal = hydra.position().add(Math.cos(gap) * 4.6, 0, Math.sin(gap) * 4.6);
            if (goal.distanceTo(player.position()) > 0.7) {
                walk(mc, player, goal.subtract(player.position()));
                mc.options.keySprint.setDown(true);
            }
            return true;
        }
        var signs = player.level().getEntitiesOfClass(com.veilrealms.entity.MagicCircle.class, player.getBoundingBox().inflate(40), c -> dangerous(c) || c.kind() == com.veilrealms.entity.MagicCircle.Kind.SEAL || c.kind() == com.veilrealms.entity.MagicCircle.Kind.CONE || c.kind() == com.veilrealms.entity.MagicCircle.Kind.FAN);
        if (signs.stream().anyMatch(c -> reaches(c, player.position()))) for (double r = 1; r < 16; r += 1) for (int k = 0; k < 24; k++) {
            Vec3 p = player.position().add(Math.cos(k * Math.PI / 12) * r, 0, Math.sin(k * Math.PI / 12) * r);
            if (signs.stream().anyMatch(c -> reaches(c, p)) || p.distanceTo(Vec3.atBottomCenterOf(altar)) > 31 || hydra.getBoundingBox().inflate(0.6).contains(p.add(0, 1, 0))) continue;
            walk(mc, player, p.subtract(player.position()));
            mc.options.keySprint.setDown(true);
            return true;
        }
        int stump = -1, low = -1;
        for (int i = 0; i < com.veilrealms.entity.boss.Hydra.MOST; i++) {
            if (hydra.state(i) == com.veilrealms.entity.boss.Hydra.State.STUMP && (stump < 0 || hydra.head(i).distanceToSqr(player) < hydra.head(stump).distanceToSqr(player))) stump = i;
            if (hydra.state(i) == com.veilrealms.entity.boss.Hydra.State.ALIVE && hydra.head(i).getY() - player.getY() < 2.9 && (low < 0 || hydra.head(i).distanceToSqr(player) < hydra.head(low).distanceToSqr(player))) low = i;
        }
        var self = arena.getPlayerByUUID(player.getUUID());
        if (stump >= 0 && real != null && self != null && !real.carriesFire(self)) {
            BlockPos fire = null;
            for (int i = 0; i < 6; i++) for (int turn = 0; turn < 2; turn++) {
                double a = Math.toRadians(30 + i * 60 + turn * 30);
                BlockPos p = altar.offset((int) Math.round(Math.cos(a) * 25), 0, (int) Math.round(Math.sin(a) * 25));
                if (net.minecraft.world.level.block.CampfireBlock.isLitCampfire(player.level().getBlockState(p)) && (fire == null || p.distToCenterSqr(player.position()) < fire.distToCenterSqr(player.position()))) fire = p;
            }
            if (fire != null) {
                walk(mc, player, Vec3.atBottomCenterOf(fire).subtract(player.position()));
                mc.options.keySprint.setDown(true);
                return true;
            }
        }
        net.minecraft.world.entity.Entity foe = stump >= 0 ? hydra.head(stump) : low >= 0 ? hydra.head(low) : hydra;
        Vec3 to = foe.getBoundingBox().getCenter().subtract(player.getEyePosition());
        double flat = Math.hypot(to.x, to.z);
        if (flat > 2.1 + foe.getBbWidth() / 2) {
            walk(mc, player, to);
            mc.options.keySprint.setDown(flat > 7);
        } else player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - player.getYRot()), -40, 40));
        player.setXRot(Mth.clamp((float) -Math.toDegrees(Math.atan2(to.y, flat)), -80, 40));
        if (player.getAttackStrengthScale(0) >= 1 && player.canInteractWithEntity(foe.getBoundingBox(), 0) && !hydra.isUnder()) {
            mc.gameMode.attack(player, foe);
            player.swing(InteractionHand.MAIN_HAND);
        }
        return true;
    }

    /** Like covers, but knows the wedges of a breath and of the tail. */
    private static boolean reaches(com.veilrealms.entity.MagicCircle c, Vec3 p) {
        boolean cone = c.kind() == com.veilrealms.entity.MagicCircle.Kind.CONE;
        if (!cone && c.kind() != com.veilrealms.entity.MagicCircle.Kind.FAN) return covers(c, p);
        Vec3 to = p.subtract(c.position()).multiply(1, 0, 1);
        double off = Math.abs(Math.IEEEremainder(Math.atan2(to.x, to.z) - c.turn(), 2 * Math.PI));
        return to.length() < c.radius() + 0.6 && (to.length() < 1.5 || off < Math.toRadians(cone ? 30 : 84));
    }

    /** Where the shark comes up there is only a sign that does no harm by itself. */
    private static boolean dangerous(com.veilrealms.entity.MagicCircle c) {
        return DANGEROUS.contains(c.kind()) || boss instanceof com.veilrealms.entity.boss.ShadowShark && c.kind() == com.veilrealms.entity.MagicCircle.Kind.SEAL;
    }

    /** Curtain Call: to the nearest box, and blow after blow. */
    private static boolean breakBoxes(Minecraft mc, LocalPlayer player) {
        var boxes = player.level().getEntitiesOfClass(com.veilrealms.entity.boss.MagicBox.class, player.getBoundingBox().inflate(50), e -> true);
        if (boxes.size() != boxesLeft) LOG.info("[VR] frame {} at {} s: {} boxes left", frame, (clock - TRAVEL) / 20, boxesLeft = boxes.size());
        if (boxes.isEmpty()) return false;
        var signs = player.level().getEntitiesOfClass(com.veilrealms.entity.MagicCircle.class, player.getBoundingBox().inflate(40), c -> dangerous(c) && covers(c, player.position()));
        if (clock % 20 == 0) LOG.info("[VR] boxes {} signs {} effects {}", boxes.stream().map(x -> String.format("%.1f:%.1f", x.distanceTo(player), x.whole())).toList(), signs.size(), player.getActiveEffects().stream().map(e -> e.getEffect().getRegisteredName()).filter(e -> e.startsWith("veil")).toList());
        release(mc.options);
        if (!signs.isEmpty()) {
            Vec3 away = player.position().subtract(signs.get(0).position()).multiply(1, 0, 1);
            walk(mc, player, away.length() < 0.1 ? new Vec3(1, 0, 0.3) : away);
            return true;
        }
        var box = boxes.stream().min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElseThrow();
        Vec3 way = box.position().subtract(player.position());
        if (way.length() > 2.4) walk(mc, player, way);
        else {
            player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
            player.setXRot(20);
            if (clock % 9 == 0) {
                mc.gameMode.attack(player, box);
                player.swing(InteractionHand.MAIN_HAND);
            }
        }
        return true;
    }
    private static int boxesLeft;

    private static boolean covers(com.veilrealms.entity.MagicCircle c, Vec3 p) {
        double x = Math.abs(p.x - c.getX()), z = Math.abs(p.z - c.getZ());
        return c.kind() == com.veilrealms.entity.MagicCircle.Kind.TILE ? Math.max(x, z) < c.radius() + 0.5 : Math.hypot(x, z) < c.radius() + 0.6;
    }

    private static void release(Options keys) {
        for (KeyMapping k : List.of(keys.keyUp, keys.keyDown, keys.keyLeft, keys.keyRight, keys.keyJump, keys.keySprint, keys.keyUse, keys.keyShift)) k.setDown(false);
    }

    // ---------------------------------------------------------------- the camera
    private static Vec3 eye, eyeBefore, look, lookBefore;
    private static double angle;

    /** Films both fighters from the side, turning with them, and never from behind a wall. */
    private static void follow(LocalPlayer player) {
        Vec3 a = player.position(), b = boss != null ? boss.position() : Vec3.atBottomCenterOf(altar);
        double gap = Math.min(16, a.distanceTo(b)), tall = boss == null ? 3 : boss.getBbHeight();
        Vec3 middle = a.add(b).scale(0.5).add(0, 1 + tall * 0.25, 0);
        double side = Math.toDegrees(Math.atan2(b.z - a.z, b.x - a.x)) + 90;
        if (eye == null) angle = side - 25;
        double turn = Mth.wrapDegrees(side - angle);
        if (Math.abs(turn) > 90) turn -= Math.signum(turn) * 180; // either side will do
        angle += Mth.clamp(turn * 0.05, -2, 2);
        double r = Math.toRadians(angle), far = 5 + gap * 0.55 + tall * 0.6;
        Vec3 wanted = middle.add(Math.cos(r) * far, 1.6 + tall * 0.35, Math.sin(r) * far);
        var hit = player.level().clip(new net.minecraft.world.level.ClipContext(middle, wanted, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) wanted = middle.add(hit.getLocation().subtract(middle).scale(0.9));
        eyeBefore = eye == null ? wanted : eye;
        lookBefore = look == null ? middle : look;
        eye = eyeBefore.lerp(wanted, 0.18);
        look = lookBefore.lerp(middle, 0.25);
    }

    @SubscribeEvent
    static void camera(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        if (!recording || eye == null) return;
        float part = (float) event.getPartialTick();
        Vec3 to = lookBefore.lerp(look, part).subtract(eyeBefore.lerp(eye, part));
        event.setYaw((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        event.setPitch((float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))));
    }

    /** The game moves the camera back to the player after the angles were asked for; this is the first event after that. */
    @SubscribeEvent
    static void place(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov event) {
        if (!recording || eye == null) return;
        try {
            var move = net.minecraft.client.Camera.class.getDeclaredMethod("setPosition", Vec3.class);
            move.setAccessible(true);
            move.invoke(event.getCamera(), eyeBefore.lerp(eye, (float) event.getPartialTick()));
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    @SubscribeEvent
    static void rendered(RenderFrameEvent.Post event) {
        if (!recording || WATCH && System.getenv("VEILREALMS_FILM") == null) return;
        long now = System.nanoTime();
        if (now < nextFrame) return;
        nextFrame = now - nextFrame > FRAME_NANOS ? now + FRAME_NANOS : nextFrame + FRAME_NANOS;
        var image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
        File file = new File(Minecraft.getInstance().gameDirectory, "out/" + ScreenshotRun.boss("" + FIGHTS[index]).lair() + "/" + String.format("%04d.png", frame++));
        WRITER.execute(() -> {
            try (image) {
                BufferedImage full = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
                for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                    int abgr = image.getPixelRGBA(x, y);
                    full.setRGB(x, y, (abgr & 0xFF) << 16 | abgr & 0xFF00 | abgr >> 16 & 0xFF);
                }
                BufferedImage small = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
                var g = small.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(full, 0, 0, WIDTH, HEIGHT, null);
                g.dispose();
                file.getParentFile().mkdirs();
                ImageIO.write(small, "png", file);
            } catch (Exception e) {
                LOG.error("frame not saved", e);
            }
        });
    }

    private FightRun() {}
}
