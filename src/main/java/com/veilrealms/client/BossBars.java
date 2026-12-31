package com.veilrealms.client;

import com.veilrealms.Veilrealms;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.entity.astra.Witch;
import com.veilrealms.realm.Realm;
import com.veilrealms.registry.ModEntities;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/** Draws the bars of this mod's bosses: crest and colour of their world, the phase, and the health that was just lost. Other mods' and vanilla bars stay as they are. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class BossBars {
    static final int WIDTH = 240;
    private static final int HEIGHT = 20, INNER = 200, HIGH = 6, IN_X = 20, IN_Y = 7, STEP = 30, TIMER = 186, TIMER_STEP = 21;
    private static final ResourceLocation FRAME = Veilrealms.id("textures/gui/boss_bar.png"), FINAL = Veilrealms.id("textures/gui/boss_bar_final.png");
    private static final String[] PHASES = {"I", "II", "III", "IV", "V", "VI", "VII"};
    /** Where the phases of a boss begin, as shares of its health. Astra has seven. */
    private static final float[] THIRDS = {2 / 3F, 1 / 3F}, SEVEN = {0.85F, 0.65F, 0.5F, 0.25F, 0.05F};
    private static final int RAGE = 0xFF3B4E, WHITE = 0xFFFFFF;

    private record Look(ResourceLocation crest, int color, boolean last, boolean seven) {}

    /** By the translation key of the boss's name. */
    private static final Map<String, Look> LOOKS = new HashMap<>();
    /** What the pale bar behind the health still shows, and when it was drawn last. */
    private static final Map<UUID, float[]> LOST = new HashMap<>();

    /** The Four Witches come together: their bars stand in pairs. How many there were in the last frame, and how many so far in this one. */
    private static final float PAIRED = 0.8F;
    private static int coven, seen;

    private static boolean isWitch(String key) {
        for (Witch.Order order : Witch.Order.values()) if (order.type().getDescriptionId().equals(key)) return true;
        return false;
    }

    @SubscribeEvent
    static void onFrame(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) {
        coven = seen;
        seen = 0;
    }

    private static void witch(CustomizeGuiOverlayEvent.BossEventProgress event, Look look, int middle) {
        int index = seen++;
        boolean alone = index % 2 == 0 && index == coven - 1;
        var pose = event.getGuiGraphics().pose();
        pose.pushPose();
        pose.translate(alone ? middle : middle + (index % 2 == 0 ? -1 : 1) * (WIDTH * PAIRED / 2 + 3), event.getY(), 0);
        pose.scale(PAIRED, PAIRED, 1);
        boss(event.getGuiGraphics(), event.getBossEvent(), look, 0, 0);
        pose.popPose();
        event.setIncrement(alone || index % 2 == 1 ? 30 : 0);
    }

    private static Look look(String world, int color, boolean last) {
        return new Look(Veilrealms.id("textures/gui/crest/" + world + ".png"), color, last, false);
    }

    private static int color(String world) {
        return switch (world) {
            case "frozen" -> 0x5FD0F5;
            case "sky" -> 0xFFC24A;
            case "fungal" -> 0x9BE05A;
            case "overworld" -> 0x6FC24F;
            case "nether" -> 0xFF7A35;
            case "end" -> 0xC77BFF;
            default -> 0x9B8CFF;
        };
    }

    private static Map<String, Look> looks() {
        if (!LOOKS.isEmpty()) return LOOKS;
        for (Realm realm : Realm.values()) {
            String world = realm.name().toLowerCase(Locale.ROOT);
            for (Realm.Boss boss : realm.bosses) LOOKS.put(boss.type().get().getDescriptionId(), look(world, color(world), boss == realm.finalBoss()));
        }
        for (TrialWorld world : TrialWorld.values()) LOOKS.put(world.boss.get().getDescriptionId(), look(world.getSerializedName(), color(world.getSerializedName()), false));
        ResourceLocation star = Veilrealms.id("textures/gui/crest/celestial.png");
        LOOKS.put(ModEntities.ASTRA.get().getDescriptionId(), new Look(star, 0xC9A8FF, true, true));
        for (Witch.Order order : Witch.Order.values()) LOOKS.put(order.type().getDescriptionId(), new Look(star, order.color, false, false));
        return LOOKS;
    }

    @SubscribeEvent
    static void onBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        LerpingBossEvent bar = event.getBossEvent();
        if (!(bar.getName().getContents() instanceof TranslatableContents name) || !name.getKey().contains("veilrealms.")) return;
        event.setCanceled(true);
        GuiGraphics gui = event.getGuiGraphics();
        int middle = gui.guiWidth() / 2;
        Look look = looks().get(name.getKey());
        if (look == null) {
            timer(gui, bar, middle, event.getY());
            event.setIncrement(TIMER_STEP);
        } else if (isWitch(name.getKey())) {
            witch(event, look, middle);
        } else {
            boss(gui, bar, look, middle, event.getY());
            event.setIncrement(STEP);
        }
    }

    private static void boss(GuiGraphics gui, LerpingBossEvent bar, Look look, int middle, int y) {
        Font font = Minecraft.getInstance().font;
        int x = middle - WIDTH / 2, phase = switch (bar.getColor()) {
            case BLUE -> 2;
            case PINK -> 3;
            case GREEN -> 4;
            case RED -> look.seven ? 5 : 3;
            case YELLOW -> 6;
            case WHITE -> 7;
            default -> 1;
        };
        boolean rage = look.seven ? phase >= 5 : phase == 3;
        float health = Mth.clamp(bar.getProgress(), 0, 1), lost = lost(bar.getId(), health), beat = 0.5F + 0.5F * Mth.sin(Util.getMillis() / 130F);
        int color = look.seven && phase >= 6 ? Ui.blend(0xFFD98A, WHITE, beat * 0.4F) : rage ? Ui.blend(Ui.blend(look.color, RAGE, 0.75F), 0xFFB0A0, beat * 0.3F) : look.color;

        gui.blit(look.last ? FINAL : FRAME, x, y, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
        int now = Math.round(INNER * health), before = Math.round(INNER * lost);
        if (before > now) gui.fill(x + IN_X + now, y + IN_Y, x + IN_X + before, y + IN_Y + HIGH, 0xFFF3E3C0);
        Ui.fill(gui, x + IN_X, y + IN_Y, now, HIGH, color);
        // where the next phases begin
        for (float share : look.seven ? SEVEN : THIRDS) gui.fill(x + IN_X + Math.round(INNER * share), y + IN_Y, x + IN_X + Math.round(INNER * share) + 1, y + IN_Y + HIGH, 0xC0100B1E);
        gui.blit(look.crest, x + 3, y + 2, 0, 0, 16, 16, 16, 16);
        String number = PHASES[phase - 1];
        gui.drawString(font, number, x + 230 - font.width(number) / 2, y + 6, rage ? Ui.blend(0xFF6070, 0xFFFFFF, beat * 0.5F) : 0xF4F8FF);

        Component name = bar.getName();
        int w = font.width(name), ny = y - 10;
        gui.fillGradient(middle - w / 2 - 14, ny - 1, middle + w / 2 + 14, ny + 9, 0x00000000, 0x70000000);
        gui.drawString(font, name, middle - w / 2, ny, look.last ? 0xFFE08A : Ui.blend(look.color, 0xFFFFFF, 0.6F));
        for (int side = -1; side <= 1; side += 2) gem(gui, middle + side * (w / 2 + 8), ny + 4, look.last ? 0xFFF2D675 : 0xFF000000 | look.color);
        String percent = Mth.ceil(health * 100) + "%";
        gui.pose().pushPose();
        gui.pose().translate(x + IN_X + INNER, y + 19, 0);
        gui.pose().scale(0.75F, 0.75F, 1);
        gui.drawString(font, percent, -font.width(percent), 0, 0xD8D0F0);
        gui.pose().popPose();
    }

    private static void gem(GuiGraphics gui, int x, int y, int color) {
        for (int i = -2; i <= 2; i++) gui.fill(x + i, y - (2 - Math.abs(i)), x + i + 1, y + 3 - Math.abs(i), color);
    }

    /** Mini-games and whatever else runs out. */
    private static void timer(GuiGraphics gui, LerpingBossEvent bar, int middle, int y) {
        Font font = Minecraft.getInstance().font;
        int color = switch (bar.getColor()) {
            case PINK -> 0xF08CCB;
            case BLUE -> 0x5FB8F5;
            case RED -> 0xFF5A4D;
            case GREEN -> 0x7CE36B;
            case YELLOW -> 0xFFD257;
            case PURPLE -> 0xB07CFF;
            case WHITE -> 0xF4F8FF;
        };
        Ui.bar(gui, middle - TIMER / 2, y - 1, TIMER, bar.getProgress(), color);
        if (bar.getOverlay() == BossEvent.BossBarOverlay.NOTCHED_10) for (int i = 1; i < 10; i++) gui.fill(middle - TIMER / 2 + 2 + (TIMER - 4) * i / 10, y + 1, middle - TIMER / 2 + 3 + (TIMER - 4) * i / 10, y + 6, 0xA0100B1E);
        gui.drawCenteredString(font, bar.getName(), middle, y - 11, Ui.blend(color, 0xFFFFFF, 0.55F));
    }

    /** Waits a moment, then runs after the real health. */
    private static float lost(UUID id, float health) {
        long now = Util.getMillis();
        float[] state = LOST.computeIfAbsent(id, k -> new float[] {health, now % 1_000_000, health, 0});
        float passed = Math.floorMod((int) (now % 1_000_000 - state[1]), 1_000_000) / 1000F;
        state[1] = now % 1_000_000;
        if (health < state[2] - 0.0005F) state[3] = 0.45F;
        state[2] = health;
        if (state[3] > 0) state[3] -= passed;
        else state[0] = Math.max(health, state[0] - Math.max(0.12F, (state[0] - health) * 2.5F) * passed);
        if (state[0] < health) state[0] = health;
        return state[0];
    }

    @SubscribeEvent
    static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        LOST.clear();
    }

    private BossBars() {}
}