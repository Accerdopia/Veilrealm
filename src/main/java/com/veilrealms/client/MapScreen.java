package com.veilrealms.client;

import com.veilrealms.map.MapMarks;
import com.veilrealms.quest.TrialWorld;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import org.lwjgl.glfw.GLFW;

/** The large map: all land that was seen with a Veil Map. Drag it, zoom with the wheel or + and -, point at a sign to read its name. */
class MapScreen extends Screen {
    /** Pixels of the interface for one block. */
    private static final float[] ZOOMS = {0.25F, 0.5F, 1, 2, 4};
    private static final int HEAD = 24, FOOT = 17, SIDE = 9, READS = 3;

    private static int zoom = 2;
    /** The block in the middle. */
    private double middleX, middleZ;

    MapScreen() {
        super(Component.translatable("item.veilrealms.veil_map"));
    }

    @Override
    protected void init() {
        if (middleX == 0 && middleZ == 0) toPlayer();
        addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.map.me"), b -> toPlayer(), width - 78, 7, 66));
    }

    private void toPlayer() {
        middleX = minecraft.player.getX();
        middleZ = minecraft.player.getZ();
    }

    private int mapRight() {
        return width - SIDE;
    }

    private int mapBottom() {
        return height - FOOT - 4;
    }

    private double screenX(double x) {
        return (SIDE + mapRight()) / 2.0 + (x - middleX) * ZOOMS[zoom];
    }

    private double screenY(double z) {
        return (HEAD + 2 + mapBottom()) / 2.0 + (z - middleZ) * ZOOMS[zoom];
    }

    private double worldX(double x) {
        return middleX + (x - (SIDE + mapRight()) / 2.0) / ZOOMS[zoom];
    }

    private double worldZ(double y) {
        return middleZ + (y - (HEAD + 2 + mapBottom()) / 2.0) / ZOOMS[zoom];
    }

    private boolean onMap(double x, double y) {
        return x >= SIDE && x < mapRight() && y >= HEAD + 2 && y < mapBottom();
    }

    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        Ui.panel(gui, 2, 2, width - 4, height - 4);
        TrialWorld here = TrialWorld.of(minecraft.level);
        Ui.title(gui, here != null ? here.displayName() : Component.literal(minecraft.level.dimension().location().getPath()), 18, 11, width - 84);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.render(gui, mouseX, mouseY, partialTick);
        int top = HEAD + 2, right = mapRight(), bottom = mapBottom();
        float size = ZOOMS[zoom];
        gui.enableScissor(SIDE, top, right, bottom);
        gui.fill(SIDE, top, right, bottom, 0xFF14111F);
        int reads = READS, x1 = Math.floorDiv(Mth.floor(worldX(right)), ExploredMap.TILE), z1 = Math.floorDiv(Mth.floor(worldZ(bottom)), ExploredMap.TILE);
        for (int x = Math.floorDiv(Mth.floor(worldX(SIDE)), ExploredMap.TILE); x <= x1; x++) for (int z = Math.floorDiv(Mth.floor(worldZ(top)), ExploredMap.TILE); z <= z1; z++) {
            if (!ExploredMap.isKnown(x, z) && reads-- <= 0) continue; // the rest comes with the next frames
            ExploredMap.Tile tile = ExploredMap.tile(x, z, true);
            if (tile == null) continue;
            gui.pose().pushPose();
            gui.pose().translate(screenX(x * ExploredMap.TILE), screenY(z * ExploredMap.TILE), 0);
            gui.pose().scale(size, size, 1);
            gui.blit(tile.picture(), 0, 0, 0, 0, ExploredMap.TILE, ExploredMap.TILE, ExploredMap.TILE, ExploredMap.TILE);
            gui.pose().popPose();
        }

        var player = minecraft.player;
        List<Component> tip = new ArrayList<>(); // what the mouse points at
        for (int turn = 0; turn < 2; turn++) for (MapMarks.Mark m : ExploredMap.places()) {
            int kind = MapHud.kind(player, m.place()), x = (int) Math.round(screenX(m.x() + 0.5)), y = (int) Math.round(screenY(m.z() + 0.5));
            boolean great = kind <= MapHud.SEMI;
            if (great != (turn == 1)) continue;
            MapHud.sign(gui, kind, x, y);
            Component name = Component.translatable("structure.veilrealms." + m.place());
            if (great && size >= 1) {
                gui.pose().pushPose();
                gui.pose().translate(x, y + 6, 1);
                gui.pose().scale(0.75F, 0.75F, 1);
                gui.drawString(font, name, -font.width(name) / 2, 0, kind == MapHud.BEATEN ? 0x9BE58F : 0xFFE9A8);
                gui.pose().popPose();
            }
            if (Math.abs(mouseX - x) > 5 || Math.abs(mouseY - y) > 5 || !onMap(mouseX, mouseY)) continue;
            tip.clear();
            tip.add(name);
            tip.add(Component.translatable("screen.veilrealms.map.far", (int) Math.sqrt(Mth.square(m.x() - player.getX()) + Mth.square(m.z() - player.getZ()))).withStyle(net.minecraft.ChatFormatting.GRAY));
            if (kind == MapHud.BEATEN) tip.add(Component.translatable("screen.veilrealms.map.beaten").withStyle(net.minecraft.ChatFormatting.GREEN));
        }
        for (Entity e : minecraft.level.entitiesForRendering()) {
            double x = screenX(Mth.lerp(partialTick, e.xo, e.getX())), y = screenY(Mth.lerp(partialTick, e.zo, e.getZ()));
            if (e == player || e == player.getVehicle()) continue;
            boolean over = onMap(mouseX, mouseY) && Math.abs(mouseX - x) <= 5 && Math.abs(mouseY - y) <= 5;
            if (e instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) {
                MapHud.sign(gui, MapHud.FRIEND, (int) Math.round(x), (int) Math.round(y));
            } else if (e instanceof net.minecraft.world.entity.player.Player other && !other.isInvisible() && !other.isSpectator()) {
                gui.setColor(0.45F, 0.8F, 1, 1);
                MapHud.arrow(gui, x, y, other.getViewYRot(partialTick));
                gui.setColor(1, 1, 1, 1);
            } else continue;
            if (over && tip.isEmpty()) tip.add(e.getDisplayName());
        }
        MapHud.arrow(gui, screenX(Mth.lerp(partialTick, player.xo, player.getX())), screenY(Mth.lerp(partialTick, player.zo, player.getZ())), player.getViewYRot(partialTick));
        gui.disableScissor();
        for (int i = 0; i < 2; i++) gui.renderOutline(SIDE - i, top - i, right - SIDE + 2 * i, bottom - top + 2 * i, i == 0 ? 0x60000000 : 0xFF6A5A2E);

        int y = height - FOOT;
        String at = onMap(mouseX, mouseY) ? Mth.floor(worldX(mouseX)) + ", " + Mth.floor(worldZ(mouseY)) : player.getBlockX() + ", " + player.getBlockZ();
        gui.drawString(font, at, width - 18 - font.width(at), y, 0xF4F8FF);
        gui.drawString(font, font.plainSubstrByWidth(Component.translatable("screen.veilrealms.map.help").getString(), width - 46 - font.width(at)), 18, y, 0xA9A2CC);
        if (!tip.isEmpty()) gui.renderComponentTooltip(font, tip, mouseX, mouseY);
    }

    /** What is below the mouse stays there. */
    private void zoom(int step, double x, double y) {
        int next = Mth.clamp(zoom + step, 0, ZOOMS.length - 1);
        if (next == zoom) return;
        double wx = worldX(x), wz = worldZ(y);
        zoom = next;
        middleX += wx - worldX(x);
        middleZ += wz - worldZ(y);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && onMap(mouseX, mouseY)) zoom(scrollY > 0 ? 1 : -1, mouseX, mouseY);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (super.mouseDragged(mouseX, mouseY, button, dragX, dragY)) return true;
        if (button != 0) return false;
        middleX -= dragX / ZOOMS[zoom];
        middleZ -= dragY / ZOOMS[zoom];
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (Keys.MAP.matches(key, scan)) {
            onClose();
            return true;
        }
        double step = 40 / ZOOMS[zoom], x = (SIDE + mapRight()) / 2.0, y = (HEAD + 2 + mapBottom()) / 2.0;
        switch (key) {
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> zoom(1, x, y);
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> zoom(-1, x, y);
            case GLFW.GLFW_KEY_LEFT -> middleX -= step;
            case GLFW.GLFW_KEY_RIGHT -> middleX += step;
            case GLFW.GLFW_KEY_UP -> middleZ -= step;
            case GLFW.GLFW_KEY_DOWN -> middleZ += step;
            default -> {
                return super.keyPressed(key, scan, modifiers);
            }
        }
        return true;
    }

    @Override
    public void removed() {
        ExploredMap.closePictures();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
