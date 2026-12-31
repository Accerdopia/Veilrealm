package com.veilrealms.gametest;

import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.astra.Astra;
import com.veilrealms.entity.astra.AstralObject;
import com.veilrealms.entity.astra.Skill;
import com.veilrealms.entity.astra.Witch;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.Mastery;
import com.veilrealms.magic.Spell;
import com.veilrealms.registry.ModEntities;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.slf4j.Logger;

/**
 * Dev tool: with -Dveilrealms.astra=astra a bot fights Astra through all seven phases, with =coven the Four Witches, and with
 * VEILREALMS_FILM everything is saved as pictures under out, named after the millisecond. The bot cannot die, and it holds back
 * so that every phase can be seen.
 */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
public final class AstraRun {
    private static final Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final String WHAT = System.getProperty("veilrealms.astra", "");
    private static final boolean FILM = System.getenv("VEILREALMS_FILM") != null, QUICK = System.getenv("VEILREALMS_QUICK") != null, COVEN = WHAT.startsWith("coven");
    /** astra5: begins with the fifth phase. */
    private static final int FROM = WHAT.matches("astra\\d") ? WHAT.charAt(5) - '0' : 1;
    private static final BlockPos MIDDLE = new BlockPos(1000, -60, 0);
    private static final Vec3 CENTRE = Vec3.atBottomCenterOf(MIDDLE);
    private static final int BEGINS = 160, LONGEST = 20 * 600;
    private static final long FRAME_NANOS = 50_000_000L;
    /** Health a second that the bot may take from Astra in each phase. */
    private static final double[] PACE = {0, 15, 15, 12, 40, 13, 10, 9};
    private static final Set<MagicCircle.Kind> DANGEROUS = EnumSet.of(MagicCircle.Kind.STARFALL, MagicCircle.Kind.ANNIHILATION, MagicCircle.Kind.GRAVITY, MagicCircle.Kind.VERDICT, MagicCircle.Kind.NOVA, MagicCircle.Kind.BOMB, MagicCircle.Kind.JUDGEMENT, MagicCircle.Kind.METEOR,
            MagicCircle.Kind.THUNDER, MagicCircle.Kind.BURST, MagicCircle.Kind.TOXIC);

    private static final ExecutorService WRITER = Executors.newFixedThreadPool(6);
    private static final AtomicInteger waiting = new AtomicInteger();
    private static boolean started, recording;
    private static int clock, over, total;
    private static double budget, spent;
    private static int stage;
    private static float before = -1;
    private static Astra astra;
    private static String now = "";

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (WHAT.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (++total > LONGEST + 20 * 60) Runtime.getRuntime().halt(2);
        if (!started) {
            if (!(mc.screen instanceof TitleScreen title) || mc.getOverlay() != null) return;
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.gamma().set(0.6);
            ScreenshotRun.createWorld(mc, title);
            return;
        }
        LocalPlayer player = mc.player;
        MinecraftServer server = mc.getSingleplayerServer();
        if (player == null || mc.level == null || server == null) return;
        clock++;
        mc.getToasts().clear();
        mc.gui.getChat().clearMessages(false);
        if (clock == 5) prepare(mc, server);
        if (clock < BEGINS) return;
        if (clock == BEGINS) {
            recording = true;
            server.execute(() -> {
                ServerLevel level = server.overworld();
                if (COVEN) Witch.call(level, CENTRE);
                else {
                    Astra boss = ModEntities.ASTRA.get().create(level);
                    boss.moveTo(CENTRE.x, CENTRE.y, CENTRE.z, 180, 0);
                    boss.beginAwakening(MIDDLE);
                    level.addFreshEntity(boss);
                }
            });
        }
        if (astra == null) for (Entity e : mc.level.entitiesForRendering()) if (e instanceof Astra a) astra = a;
        follow(player);
        report(player);
        release(mc.options);
        if (clock > BEGINS + 52) {
            if (COVEN) coven(mc, player);
            else if (astra != null && astra.isAlive()) fight(mc, player, server);
        }
        boolean ends = COVEN ? astra != null && clock > BEGINS + 100 : astra != null && !astra.isAlive();
        if (ends) over++;
        if (over > 110 || clock > LONGEST) {
            LOG.info("[VR] film over after {} s, {}", (clock - BEGINS) / 20, astra == null ? "no Astra" : "Astra health " + astra.getHealth());
            recording = false;
            WRITER.shutdown();
            try {
                WRITER.awaitTermination(60, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            mc.stop();
        }
    }

    private static void prepare(Minecraft mc, MinecraftServer server) {
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc.options.hideGui = false;
        server.execute(() -> {
            for (var p : server.getPlayerList().getPlayers()) for (Spell s : List.of(Spell.GLACIAL_LANCE, Spell.CHAIN_LIGHTNING)) Magic.set(p, Magic.get(p).learn(s).withRank(s, Mastery.values().length - 1).withMana(100));
            for (String c : List.of("gamerule sendCommandFeedback false", "gamerule doMobSpawning false", "gamerule announceAdvancements false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "weather clear", COVEN ? "time set 12750" : "time set 18000", "gamemode survival @p", "effect clear @p",
                    "effect give @p minecraft:resistance 10000 2 true", "effect give @p minecraft:regeneration 10000 2 true", "effect give @p minecraft:speed 10000 " + (COVEN ? 2 : 0) + " true", "effect give @p minecraft:strength 10000 " + (COVEN ? 45 : QUICK ? 60 : 35) + " true", "effect give @p minecraft:saturation 10000 0 true",
                    "item replace entity @p weapon.mainhand with veilrealms:hollow_blade", "item replace entity @p weapon.offhand with veilrealms:stormite_staff", "item replace entity @p hotbar.1 with bow[enchantments={levels:{\"minecraft:power\":12,\"minecraft:infinity\":1}}]", "item replace entity @p hotbar.2 with arrow 64",
                    "item replace entity @p armor.head with veilrealms:stormite_helmet", "item replace entity @p armor.chest with veilrealms:stormite_chestplate", "item replace entity @p armor.legs with veilrealms:stormite_leggings", "item replace entity @p armor.feet with veilrealms:stormite_boots",
                    "tp @p " + CENTRE.x + " -60 " + (CENTRE.z - 11) + " 0 0", "fill 960 -60 -40 1040 -50 40 air", "kill @e[type=!player]")) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
        });
    }

    private static void report(LocalPlayer player) {
        String text = astra == null ? "" : astra.stage() + " " + astra.scene() + " " + (astra.greatSkill() != null ? astra.greatSkill() : astra.skill());
        if (COVEN) text = player.level().getEntitiesOfClass(Witch.class, player.getBoundingBox().inflate(60), LivingEntity::isAlive).stream().map(w -> w.order() + " " + java.util.Arrays.stream(Witch.Ward.values()).filter(w::has).toList() + " " + (int) w.getHealth()).sorted().toList().toString();
        if (COVEN ? clock % 60 == 0 : !text.equals(now)) LOG.info("[VR] film {} s: {} health {}", (clock - BEGINS) / 20, now = text, astra == null ? "-" : astra.getHealth());
    }

    // ---------------------------------------------------------------- the bot against Astra
    private static Astra real(MinecraftServer server) {
        return server.overworld().getEntity(astra.getId()) instanceof Astra a ? a : null;
    }

    private static void fight(Minecraft mc, LocalPlayer player, MinecraftServer server) {
        Astra real = real(server);
        if (real == null) return;
        if (before >= 0 && astra.getHealth() < before) spent += before - astra.getHealth();
        before = astra.getHealth();
        if (astra.stage() != stage) { // every phase has its own time
            stage = astra.stage();
            budget = spent;
        }
        if (astra.greatSkill() == null) budget += PACE[Math.min(7, astra.stage())] * (astra.isWeak() ? 1.7 : 1) * (QUICK ? 6 : 1) / 20;
        if (real.stage() < FROM) {
            before = -1;
            spent = 0;
            server.execute(() -> skip(real));
            return;
        }
        Skill great = astra.greatSkill();
        float t = astra.sinceGreat(0);
        if (astra.scene() == Astra.Scene.FRACTURE) {
            platforms(mc, player);
            return;
        }
        if (great == Skill.STAR_ALIGNMENT || great == Skill.FINAL_EQUATION) {
            AstralObject wanted = real.wanted();
            Entity it = wanted == null ? null : player.level().getEntity(wanted.getId());
            Vec3 to = it == null ? CENTRE : it.position();
            if (it != null && it.distanceTo(player) < 2.6) {
                if (clock % 6 == 0) {
                    mc.gameMode.interact(player, it, InteractionHand.MAIN_HAND);
                    player.swing(InteractionHand.MAIN_HAND);
                }
            } else if (to.distanceTo(player.position()) > 1.5) walk(mc, player, to.subtract(player.position()), it != null);
            return;
        }
        if (great == Skill.STILLNESS) return;
        boolean may = spent <= budget || clock > BEGINS + 20 * 480;
        if (may && great == null) strike(mc, player, astra);
        if (great == Skill.GENESIS && t > 35 && t < 64) {
            Vec3 away = player.position().subtract(astra.position());
            player.setYRot((float) Math.toDegrees(Math.atan2(-away.x, away.z)));
            return;
        }
        if (great == Skill.ETERNAL_ECLIPSE) {
            var haven = player.level().getEntitiesOfClass(MagicCircle.class, player.getBoundingBox().inflate(60), c -> c.kind() == MagicCircle.Kind.HAVEN).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
            if (haven != null) {
                if (haven.distanceTo(player) > 1) walk(mc, player, haven.position().subtract(player.position()), haven.distanceTo(player) > 5);
                return;
            }
        }
        if (great == Skill.OMNIVERSAL_COLLAPSE && t > 225 && t < 300) {
            Vec3 out = player.position().subtract(CENTRE).multiply(1, 0, 1);
            if (out.length() < 23) walk(mc, player, out.length() < 0.5 ? new Vec3(1, 0, 0) : out, true);
            return;
        }
        if (great == Skill.ASTRAL_OVERFLOW) { // between two beams, and around with them
            int arms = astra.overflowArms();
            Vec3 out = player.position().subtract(CENTRE);
            double part = 2 * Math.PI / arms, turn = Astra.overflowTurn(t + 6), mine = Math.atan2(out.z, out.x), gap = turn + (Math.floor((mine - turn) / part) + 0.5) * part;
            Vec3 goal = CENTRE.add(Math.cos(gap) * 7, 0, Math.sin(gap) * 7);
            if (goal.distanceTo(player.position()) > 0.8) walk(mc, player, goal.subtract(player.position()), true);
            return;
        }
        boolean brave = astra.stage() == 7 || astra.stage() >= 5 && clock / 36 % 2 == 0; // a fight in which somebody only runs is no film
        if (!brave && avoid(mc, player, astra.stage() == 5 ? astra.field() - 2 : 23)) return;
        var chain = player.level().getEntitiesOfClass(AstralObject.class, player.getBoundingBox().inflate(4), o -> o.kind() == AstralObject.Kind.CHAIN && o.link() == player).stream().findFirst().orElse(null);
        if (chain != null) {
            look(player, chain.position().add(0, 0.6, 0));
            if (clock % 8 == 0) mc.gameMode.attack(player, chain);
            if (clock % 8 == 0) player.swing(InteractionHand.MAIN_HAND);
            return;
        }
        var piece = player.level().getEntitiesOfClass(AstralObject.class, player.getBoundingBox().inflate(16), o -> o.kind() == AstralObject.Kind.FRAGMENT).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        if (piece != null && great == null) {
            walk(mc, player, piece.position().subtract(player.position()), true);
            return;
        }
        attack(mc, player, astra, may);
    }

    /** One does not have to look at somebody to hit them, says the server. */
    private static void strike(Minecraft mc, LocalPlayer player, LivingEntity foe) {
        if (player.distanceTo(foe) > 3.4 || player.getAttackStrengthScale(0) < 1) return;
        player.getInventory().selected = 0;
        mc.gameMode.attack(player, foe);
        player.swing(InteractionHand.MAIN_HAND);
    }

    /** To the next phase, whatever this one still had to show. */
    private static void skip(Astra real) {
        try {
            var aligned = Astra.class.getDeclaredField("aligned");
            aligned.setAccessible(true);
            aligned.setBoolean(real, true);
            real.setHealth(real.getMaxHealth() * new float[] {1, 0.85F, 0.65F, 0.5F, 0.5F, 0.25F, 0.05F}[real.stage()] - 1);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static boolean avoid(Minecraft mc, LocalPlayer player, double most) {
        var signs = player.level().getEntitiesOfClass(MagicCircle.class, player.getBoundingBox().inflate(40), c -> DANGEROUS.contains(c.kind()) && c.radius() < 20 && (c.radius() > 2.9 || astra != null && astra.stage() < 5));
        if (signs.stream().noneMatch(c -> covers(c, player.position()))) return false;
        for (double r = 1; r < 18; r += 1) for (int k = 0; k < 24; k++) {
            Vec3 p = player.position().add(Math.cos(k * Math.PI / 12) * r, 0, Math.sin(k * Math.PI / 12) * r);
            if (signs.stream().anyMatch(c -> covers(c, p)) || Math.hypot(p.x - CENTRE.x, p.z - CENTRE.z) > most) continue;
            walk(mc, player, p.subtract(player.position()), true);
            return true;
        }
        return false;
    }

    private static boolean covers(MagicCircle c, Vec3 p) {
        return Math.hypot(p.x - c.getX(), p.z - c.getZ()) < c.radius() + 0.7;
    }

    private static void attack(Minecraft mc, LocalPlayer player, LivingEntity foe, boolean may) {
        Vec3 to = foe.getBoundingBox().getCenter().subtract(player.getEyePosition());
        double flat = Math.hypot(to.x, to.z), reach = 2.5 + foe.getBbWidth() / 2;
        boolean high = foe.getY() - player.getY() > 3 || COVEN && astra == null && may && flat > 7 && clock / 50 % 2 == 0;
        player.getInventory().selected = high ? 1 : 0;
        look(player, foe.getBoundingBox().getCenter().add(0, high ? flat * 0.02 : 0, 0));
        Options keys = mc.options;
        if (high) {
            keys.keyUse.setDown(may && (!player.isUsingItem() || player.getTicksUsingItem() < 22));
            keys.keyDown.setDown(flat < 7);
            keys.keyLeft.setDown(clock / 40 % 2 == 0);
            return;
        }
        keys.keyUp.setDown(flat > reach - 0.3);
        keys.keySprint.setDown(flat > 3.5);
        keys.keyLeft.setDown(flat < 7 && clock / 34 % 2 == 0);
        keys.keyRight.setDown(flat < 7 && clock / 34 % 2 == 1);
        keys.keyJump.setDown(player.horizontalCollision);
        if (!may) return;
        if (flat < reach + 0.5 && player.getAttackStrengthScale(0) >= 1) {
            mc.gameMode.attack(player, foe);
            player.swing(InteractionHand.MAIN_HAND);
        } else if (clock % 76 == 0) KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(new int[] {'G', 'V'}[clock / 76 % 2]));
    }

    private static final boolean FILM_ALL = WHAT.equals("astra");
    private static int step;

    /** From one platform to the next as soon as that one is there. */
    private static void platforms(Minecraft mc, LocalPlayer player) {
        BlockPos base = astra.space();
        int[] side = {2, -1, -3, 0, 3, 1};
        Vec3 origin = Vec3.atBottomCenterOf(base);
        double x = player.getX() - origin.x;
        if (player.onGround() || x < -15) { // where am I
            step = -1;
            for (int i = 0; i < 6; i++) if (x > -18 + 5 + i * 5 + (i > 2 ? 1 : 0) - 1.9) step = i;
        }
        int next = step + 1;
        Vec3 goal = next > 5 ? origin.add(18, 0, 0) : origin.add(-18 + 5 + next * 5 + (next > 2 ? 1 : 0), 0, side[next]);
        Vec3 way = goal.subtract(player.position()).multiply(1, 0, 1);
        float turn = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(turn - player.getYRot()), -60, 60));
        player.setXRot(12);
        boolean there = player.level().getBlockState(BlockPos.containing(goal).below()).is(next > 5 ? net.minecraft.world.level.block.Blocks.GOLD_BLOCK : net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK);
        if (clock % 10 == 0 && !FILM_ALL) LOG.info("[VR] platform {} at {} {} {} ground {} there {}", step, String.format("%.1f", x), String.format("%.1f", player.getY() - origin.y), String.format("%.1f", player.getZ() - origin.z), player.onGround(), there);
        if (next > 5 && WHAT.equals("astra")) there = false; // in the film she wins this game, so that her ultimate can be seen
        if (player.onGround()) {
            Vec3 dir = way.normalize();
            boolean edge = player.level().getBlockState(BlockPos.containing(player.getX() + dir.x * 0.75, player.getY() - 0.5, player.getZ() + dir.z * 0.75)).isAir();
            mc.options.keyUp.setDown(there || !edge);
            mc.options.keySprint.setDown(there);
            mc.options.keyJump.setDown(there && edge);
            return;
        }
        double y = player.getY(), up = player.getDeltaMovement().y, weight = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY);
        int left = 0;
        while (y > goal.y && left++ < 80) {
            y += up;
            up = (up - weight) * 0.98;
        }
        double fast = player.getDeltaMovement().multiply(1, 0, 1).dot(way.normalize()), needs = way.length() / Math.max(1, left);
        mc.options.keyUp.setDown(fast < needs * 1.1);
        mc.options.keySprint.setDown(fast < needs);
        mc.options.keyDown.setDown(fast > needs * 1.4);
    }

    // ---------------------------------------------------------------- the bot against the witches
    private static void coven(Minecraft mc, LocalPlayer player) {
        var all = player.level().getEntitiesOfClass(Witch.class, player.getBoundingBox().inflate(60), LivingEntity::isAlive);
        if (all.isEmpty()) return;
        // Ravenna falls first, so that everybody can see how she is called back; then the healer
        List<Witch.Order> order = List.of(Witch.Order.RAVENNA, Witch.Order.SERAPHINE, Witch.Order.ELYSARA, Witch.Order.VELGRIA);
        Witch foe = all.stream().min(Comparator.comparingInt(w -> order.indexOf(w.order()))).orElseThrow();
        boolean spare = all.stream().anyMatch(w -> w.has(Witch.Ward.CHANNEL)); // the rite may go on
        boolean may = clock - struck > (QUICK ? 24 : foe.order() == Witch.Order.RAVENNA ? 44 : 8); // time to see what each of them can do
        if (may && foe.hurtTime >= 7) struck = clock;
        Witch goal = spare && all.size() > 1 ? all.stream().filter(w -> w.order() == Witch.Order.ELYSARA || w.order() == Witch.Order.VELGRIA).findFirst().orElse(foe) : foe;
        if (may) strike(mc, player, goal);
        if (clock / 40 % 3 != 0 || !avoid(mc, player, 24)) attack(mc, player, goal, may);
    }

    private static int struck;

    // ---------------------------------------------------------------- tools
    private static void look(LocalPlayer player, Vec3 at) {
        Vec3 to = at.subtract(player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z)));
        player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - player.getYRot()) * 0.45F, -35, 35));
        player.setXRot(Mth.clamp(player.getXRot() + (pitch - player.getXRot()) * 0.4F, -85, 60));
    }

    private static void walk(Minecraft mc, LocalPlayer player, Vec3 way, boolean run) {
        float turn = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(turn - player.getYRot()) * 0.7F, -70, 70));
        player.setXRot(player.getXRot() * 0.8F);
        mc.options.keyUp.setDown(Math.abs(Mth.wrapDegrees(turn - player.getYRot())) < 50);
        mc.options.keySprint.setDown(run);
        mc.options.keyJump.setDown(player.horizontalCollision);
    }

    private static void release(Options keys) {
        for (KeyMapping k : List.of(keys.keyUp, keys.keyDown, keys.keyLeft, keys.keyRight, keys.keyJump, keys.keySprint, keys.keyUse, keys.keyShift)) k.setDown(false);
    }

    @SubscribeEvent
    static void undying(LivingDeathEvent event) {
        if (WHAT.isEmpty() || !(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)) return;
        LOG.info("[VR] the bot would have died: {}", event.getSource().getMsgId());
        event.setCanceled(true);
        p.setHealth(p.getMaxHealth());
    }

    /** The names of the smaller skills; the great ones have a title of their own. */
    @SubscribeEvent
    static void captions(RenderGuiEvent.Post event) {
        if (!recording || astra == null || astra.greatSkill() != null || astra.skill() == null || astra.skill().great || astra.sinceSkill(0) > 45 || !astra.isAlive()) return;
        var gui = event.getGuiGraphics();
        gui.pose().pushPose();
        gui.pose().translate(10, gui.guiHeight() / 2F - 10, 0);
        gui.pose().scale(1.4F, 1.4F, 1);
        gui.drawString(Minecraft.getInstance().font, Component.translatable(astra.skill().key()), 0, 0, 0xFFE3D2FF);
        gui.pose().popPose();
    }

    // ---------------------------------------------------------------- the camera
    private static Vec3 eye, eyeBefore, look, lookBefore;
    private static double angle;

    private static void follow(LocalPlayer player) {
        LivingEntity boss = astra;
        if (COVEN && astra == null) boss = player.level().getEntitiesOfClass(Witch.class, player.getBoundingBox().inflate(40), LivingEntity::isAlive).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        Vec3 a = player.position(), b = boss == null ? CENTRE : boss.position();
        Skill great = astra == null ? null : astra.greatSkill();
        Vec3 wanted, middle;
        double smooth = 0.16;
        if (astra != null && astra.scene() == Astra.Scene.FRACTURE) {
            Vec3 base = Vec3.atBottomCenterOf(astra.space());
            middle = new Vec3(Mth.lerp(0.5, a.x, base.x), base.y + 1.5, base.z);
            wanted = new Vec3(Mth.lerp(0.6, a.x, base.x) - 5, base.y + 8, base.z - 15);
        } else if (astra != null && !astra.isAlive()) {
            // her end: close, and from a place where nothing stands in the way
            angle += 0.25;
            middle = b.add(0, 3, 0);
            wanted = middle.add(0, 9, 0.1);
            double r = Math.toRadians(angle);
            search:
            for (double high : new double[] {2.5, 5, 8}) for (int off : new int[] {0, 30, -30, 60, -60, 100, -100, 150, 180}) {
                Vec3 p = middle.add(Math.cos(r + Math.toRadians(off)) * 11, high, Math.sin(r + Math.toRadians(off)) * 11);
                if (!free(player, p, b.add(0, 1, 0)) || !free(player, p, b.add(0, 3, 0))) continue;
                wanted = p;
                angle += off;
                break search;
            }
        } else if (great != null && great != Skill.FALSE_REALITY && great != Skill.STILLNESS) {
            boolean game = great == Skill.STAR_ALIGNMENT || great == Skill.FINAL_EQUATION;
            angle += 0.18;
            boolean last = great == Skill.ABSOLUTE_ZERO || great == Skill.OMNIVERSAL_COLLAPSE;
            double r = Math.toRadians(angle), far = game ? 17 : last ? 21 : 18.5;
            wanted = CENTRE.add(Math.cos(r) * far, game ? 12 : last ? 10.5 : 4.2, Math.sin(r) * far);
            middle = CENTRE.add(0, game ? 0 : great == Skill.ABSOLUTE_ZERO || great == Skill.CELESTIAL_JUDGMENT || great == Skill.OMNIVERSAL_COLLAPSE ? 9 : 5, 0);
            smooth = 0.09;
        } else {
            double gap = Math.min(16, a.distanceTo(b)), tall = 3;
            middle = a.add(b).scale(0.5).add(0, 1.7, 0);
            double side = Math.toDegrees(Math.atan2(b.z - a.z, b.x - a.x)) + 90, turn = Mth.wrapDegrees(side - angle);
            if (Math.abs(turn) > 90) turn -= Math.signum(turn) * 180;
            angle += Mth.clamp(turn * 0.05, -2, 2);
            double r = Math.toRadians(angle), far = 5.5 + gap * 0.55 + tall * 0.5;
            wanted = middle.add(Math.cos(r) * far, 3.2, Math.sin(r) * far);
            search:
            for (double high : new double[] {3.2, 7, 11}) for (int off : new int[] {0, 35, -35, 75, -75, 180}) {
                Vec3 p = middle.add(Math.cos(r + Math.toRadians(off)) * far, high, Math.sin(r + Math.toRadians(off)) * far);
                if (!free(player, p, a.add(0, 1.6, 0)) || !free(player, p, b.add(0, 2, 0))) continue;
                wanted = p;
                break search;
            }
            Vec3 out = wanted.subtract(CENTRE);
            double flat = Math.hypot(out.x, out.z);
            if (flat > 20) wanted = new Vec3(CENTRE.x + out.x * 20 / flat, wanted.y, CENTRE.z + out.z * 20 / flat); // not into the pillars at the edge
        }
        if (eye != null && look != null && !free(player, eye, look) && free(player, wanted, look) && great == null) smooth = 0.5;
        var hit = player.level().clip(new net.minecraft.world.level.ClipContext(middle, wanted, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS && great == null) wanted = middle.add(hit.getLocation().subtract(middle).scale(0.9));
        boolean jump = eye == null || eye.distanceTo(wanted) > 45;
        eyeBefore = jump ? wanted : eye;
        lookBefore = jump || look == null ? middle : look;
        eye = eyeBefore.lerp(wanted, smooth);
        look = lookBefore.lerp(middle, smooth * 1.4);
    }

    private static boolean free(LocalPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, player)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    @SubscribeEvent
    static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (!recording || eye == null) return;
        float part = (float) event.getPartialTick();
        Vec3 to = lookBefore.lerp(look, part).subtract(eyeBefore.lerp(eye, part));
        event.setYaw((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        event.setPitch((float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))));
    }

    @SubscribeEvent
    static void place(ViewportEvent.ComputeFov event) {
        if (!recording || eye == null) return;
        try {
            var move = net.minecraft.client.Camera.class.getDeclaredMethod("setPosition", Vec3.class);
            move.setAccessible(true);
            move.invoke(event.getCamera(), eyeBefore.lerp(eye, (float) event.getPartialTick()));
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static long nextFrame, first;
    private static int saved, skipped;

    @SubscribeEvent
    static void rendered(RenderFrameEvent.Post event) {
        if (!recording || !FILM) return;
        long time = System.nanoTime();
        if (time < nextFrame) return;
        nextFrame = time - nextFrame > FRAME_NANOS ? time + FRAME_NANOS : nextFrame + FRAME_NANOS;
        if (first == 0) first = time;
        if (waiting.get() > 40) {
            skipped++;
            return;
        }
        var image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
        File file = new File(Minecraft.getInstance().gameDirectory, "out/" + String.format("%07d.jpg", (time - first) / 1_000_000));
        waiting.incrementAndGet();
        if (++saved % 1000 == 0) LOG.info("[VR] {} pictures, {} skipped", saved, skipped);
        WRITER.execute(() -> {
            try (image) {
                int w = image.getWidth(), h = image.getHeight();
                int[] pixels = image.getPixelsRGBA();
                for (int i = 0; i < pixels.length; i++) pixels[i] = (pixels[i] & 0xFF) << 16 | pixels[i] & 0xFF00 | pixels[i] >> 16 & 0xFF;
                BufferedImage full = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                full.setRGB(0, 0, w, h, pixels, 0, w);
                file.getParentFile().mkdirs();
                var writer = ImageIO.getImageWritersByFormatName("jpg").next();
                var param = writer.getDefaultWriteParam();
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(0.86F);
                try (var out = ImageIO.createImageOutputStream(file)) {
                    writer.setOutput(out);
                    writer.write(null, new IIOImage(full, null, null), param);
                } finally {
                    writer.dispose();
                }
            } catch (Exception e) {
                LOG.error("frame not saved", e);
            } finally {
                waiting.decrementAndGet();
            }
        });
    }

    private AstraRun() {}
}