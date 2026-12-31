package com.veilrealms.client;

import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.BossProgress;
import com.veilrealms.item.VeilMapItem;
import com.veilrealms.map.MapMarks;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.realm.Realm;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** The land around the player in the upper right corner, while a Veil Map is open. North is up. Below a roof it shows the floor the player walks on. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class MapHud {
    /** One point of the map is one pixel of the interface. The picture is larger than the window, so that it can glide until the next one is ready. */
    private static final int LARGE = 96, SMALL = 78, SIZE = 144, RIM = 6, PASSES = 8, CAVE_PASSES = 16, TEXT = 17;
    private static final int UNKNOWN = 0xFF2B1E1C; // alpha, blue, green, red
    private static final ResourceLocation PICTURE = Veilrealms.id("dynamic/veil_map"), ICONS = Veilrealms.id("textures/gui/map_icons.png");
    static final int ARROW = 0, LAIR = 1, FINAL = 2, BEATEN = 3, SEMI = 4, CAMP = 5, RUIN = 6, FRIEND = 7, KINDS = 8;

    /** The window, as wide as the bars of the bosses leave room for. */
    private static int view = LARGE;
    private static DynamicTexture picture;
    /** Where the shown picture begins, and what the next one is made of so far. */
    private static int shownX, shownZ, shownZoom, nextX, nextZ, nextZoom, row;
    private static int[] next = new int[SIZE * SIZE], heights = new int[SIZE];
    private static boolean ready, cave, open, moved;
    private static ClientLevel world;

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        var wanted = mc.player == null || mc.level == null ? VeilMapItem.View.CLOSED : VeilMapItem.shown(mc.player);
        open = wanted.open();
        if (!open || mc.level != world) {
            ready = false;
            row = 0;
            world = open ? mc.level : null;
            if (!open) return;
        }
        if (mc.isPaused() && ready) return;
        if (ready && shownZoom != wanted.zoom()) ready = false; // the first picture of a new zoom is made at once
        if (!ready || row == 0) begin(mc.player, wanted.zoom());
        int until = ready ? Math.min(SIZE, row + SIZE / (cave ? CAVE_PASSES : PASSES)) : SIZE;
        for (; row < until; row++) line(row);
        if (row == SIZE) finish(mc);
    }

    private static void begin(LocalPlayer player, int zoom) {
        row = 0;
        nextZoom = zoom;
        nextX = (Mth.floor(player.getX()) >> zoom) - SIZE / 2;
        nextZ = (Mth.floor(player.getZ()) >> zoom) - SIZE / 2;
        BlockPos at = player.blockPosition();
        cave = world.dimensionType().hasCeiling() || world.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()) > at.getY() + 12;
        eye = Mth.floor(player.getEyeY());
    }

    private static int eye;

    private static void line(int row) {
        LevelChunk chunk = null;
        int cx = Integer.MIN_VALUE, z = nextZ + row << nextZoom;
        for (int i = 0; i < SIZE; i++) {
            int x = nextX + i << nextZoom;
            if (x >> 4 != cx) chunk = world.getChunkSource().getChunk(cx = x >> 4, z >> 4, ChunkStatus.FULL, false);
            if (chunk == null) {
                next[row * SIZE + i] = UNKNOWN;
                heights[i] = Integer.MIN_VALUE;
                continue;
            }
            int pixel = MapInk.paint(world, chunk, x, z, cave, eye, row == 0 ? Integer.MIN_VALUE : heights[i]);
            heights[i] = MapInk.height;
            next[row * SIZE + i] = pixel;
        }
    }

    private static void finish(Minecraft mc) {
        if (picture == null) mc.getTextureManager().register(PICTURE, picture = new DynamicTexture(SIZE, SIZE, false));
        var pixels = picture.getPixels();
        for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++) pixels.setPixelRGBA(x, z, next[z * SIZE + x]);
        picture.upload();
        shownX = nextX;
        shownZ = nextZ;
        shownZoom = nextZoom;
        ready = true;
        row = 0;
    }

    private static boolean visible() {
        Minecraft mc = Minecraft.getInstance();
        return open && ready && mc.player != null && mc.level == world && !mc.options.hideGui && !mc.getDebugOverlay().showDebugScreen();
    }

    /** The signs of potion effects have the same corner: they move below the map. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void beforeEffects(RenderGuiLayerEvent.Pre event) {
        if (!event.getName().equals(VanillaGuiLayers.EFFECTS) || !visible()) return;
        moved = true;
        event.getGuiGraphics().pose().pushPose();
        event.getGuiGraphics().pose().translate(0, view + 2 * RIM + TEXT + 4, 0);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void afterEffects(RenderGuiLayerEvent.Post event) {
        if (!moved || !event.getName().equals(VanillaGuiLayers.EFFECTS)) return;
        moved = false;
        event.getGuiGraphics().pose().popPose();
    }

    static void render(GuiGraphics gui, DeltaTracker delta) {
        if (!visible()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        float pt = delta.getGameTimeDeltaPartialTick(true), size = 1 << shownZoom;
        double px = Mth.lerp(pt, player.xo, player.getX()), pz = Mth.lerp(pt, player.zo, player.getZ());
        view = gui.guiWidth() < 2 * (BossBars.WIDTH / 2 + LARGE + 2 * RIM + 3) ? SMALL : LARGE;
        int x = gui.guiWidth() - view - RIM - 3, y = RIM + 3;
        Ui.panel(gui, x - RIM, y - RIM, view + 2 * RIM, view + 2 * RIM + TEXT);
        gui.enableScissor(x, y, x + view, y + view);
        gui.fill(x, y, x + view, y + view, 0xFF1C1E2B);
        gui.pose().pushPose();
        gui.pose().translate(x + view / 2 - (px / size - shownX), y + view / 2 - (pz / size - shownZ), 0);
        gui.blit(PICTURE, 0, 0, 0, 0, SIZE, SIZE, SIZE, SIZE);
        gui.pose().popPose();
        gui.disableScissor();
        for (int i = 0; i < 2; i++) gui.renderOutline(x - i, y - i, view + 2 * i, view + 2 * i, i == 0 ? 0x60000000 : 0xFF6A5A2E); // a thin rim of gold

        MapMarks.Mark near = null;
        double best = Double.MAX_VALUE;
        MapMarks.Sync told = MapMarks.latest;
        if (told.dimension() == world.dimension()) for (int turn = 0; turn < 2; turn++) for (MapMarks.Mark m : told.marks()) { // the lairs lie on top
            int kind = kind(player, m.place());
            boolean great = kind <= SEMI;
            if (great != (turn == 1)) continue;
            if (!icon(gui, kind, x, y, (m.x() + 0.5 - px) / size, (m.z() + 0.5 - pz) / size, great || kind == CAMP)) continue;
            double far = Mth.square(m.x() + 0.5 - px) + Mth.square(m.z() + 0.5 - pz);
            if (far < best) {
                best = far;
                near = m;
            }
        }
        for (Entity e : world.entitiesForRendering()) {
            if (e == player || e == player.getVehicle()) continue;
            double ex = (Mth.lerp(pt, e.xo, e.getX()) - px) / size, ez = (Mth.lerp(pt, e.zo, e.getZ()) - pz) / size;
            if (e instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) icon(gui, FRIEND, x, y, ex, ez, false);
            else if (e instanceof net.minecraft.world.entity.player.Player other && !other.isInvisible() && !other.isSpectator()) {
                gui.setColor(0.45F, 0.8F, 1, 1);
                arrow(gui, x, y, ex, ez, other.getViewYRot(pt));
                gui.setColor(1, 1, 1, 1);
            }
        }
        arrow(gui, x, y, 0, 0, player.getViewYRot(pt));

        Font font = mc.font;
        gui.pose().pushPose();
        gui.pose().translate(0, 0, 10);
        gui.drawString(font, "N", x + view / 2 - 2, y + 1, 0xFFE9A8);
        gui.pose().popPose();
        small(gui, font, Component.literal(Mth.floor(px) + "  " + Mth.floor(player.getY()) + "  " + Mth.floor(pz)), x + view / 2, y + view + 4, 0xF4F8FF);
        if (near != null) small(gui, font, Component.translatable("hud.veilrealms.map.place", Component.translatable("structure.veilrealms." + near.place()), (int) Math.sqrt(best)), x + view / 2, y + view + 12, 0xF2D675);
    }

    private static void small(GuiGraphics gui, Font font, Component text, int middle, int y, int color) {
        float size = Math.min(0.75F, (view - 10) / (float) font.width(text));
        gui.pose().pushPose();
        gui.pose().translate(middle - font.width(text) * size / 2, y, 0);
        gui.pose().scale(size, size, 1);
        gui.drawString(font, text, 0, 0, color);
        gui.pose().popPose();
    }

    static int kind(LocalPlayer player, String place) {
        for (Realm realm : Realm.values()) for (Realm.Boss boss : realm.bosses)
            if (boss.lair().equals(place)) return BossProgress.hasDefeated(player, boss.type().get()) ? BEATEN : boss == realm.finalBoss() ? FINAL : LAIR;
        for (TrialWorld w : TrialWorld.values()) {
            if (w.site.equals(place)) return SEMI;
            if (w.camp.equals(place)) return CAMP;
        }
        return RUIN;
    }

    /** Places outside of the window wait at its edge, a little paler. */
    private static boolean icon(GuiGraphics gui, int kind, int x, int y, double dx, double dz, boolean keep) {
        double room = view / 2 - 5, over = Math.max(Math.abs(dx), Math.abs(dz)) / room;
        if (over > 1) {
            if (!keep) return false;
            dx /= over;
            dz /= over;
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            gui.setColor(1, 1, 1, 0.65F);
        }
        sign(gui, kind, x + view / 2 + (int) Math.round(dx), y + view / 2 + (int) Math.round(dz));
        if (over > 1) gui.setColor(1, 1, 1, 1);
        return true;
    }

    private static void arrow(GuiGraphics gui, int x, int y, double dx, double dz, float yaw) {
        if (Math.max(Math.abs(dx), Math.abs(dz)) > view / 2 - 4) return;
        arrow(gui, x + view / 2 + dx, y + view / 2 + dz, yaw);
    }

    /** One of the signs with its middle at this place of the screen. */
    static void sign(GuiGraphics gui, int kind, int x, int y) {
        gui.blit(ICONS, x - 4, y - 4, kind * 9, 0, 9, 9, KINDS * 9, 9);
    }

    static void arrow(GuiGraphics gui, double x, double y, float yaw) {
        gui.pose().pushPose();
        gui.pose().translate(x, y, 5);
        gui.pose().mulPose(Axis.ZP.rotationDegrees(yaw + 180));
        gui.pose().translate(-4.5F, -4.5F, 0);
        gui.blit(ICONS, 0, 0, ARROW * 9, 0, 9, 9, KINDS * 9, 9);
        gui.pose().popPose();
    }

    private MapHud() {}
}
