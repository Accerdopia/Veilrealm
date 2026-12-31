package com.veilrealms.client;

import com.veilrealms.entity.boss.BossProgress;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.realm.Bestiary;
import com.veilrealms.realm.Realm;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/** One page for every boss: realms on top, bosses and the turning model on the left, everything worth knowing on the right. */
class EncyclopediaScreen extends Screen {
    private static final int HEIGHT = 228, SIDE = 112, ROW = 13, TAB = 16, LINE = 10, MOST_PLAYERS = 5;
    private static final int GOLD = 0xFFF2D675, WHITE = 0xFFF4F8FF, GREY = 0xFF9A93BE, BLUE = 0xFFBFD0FF, GREEN = 0xFF7CE38B, RED = 0xFFFF8A8A, DARK = 0xFF0D0A1E;

    /** Models that reach far past their hitbox are drawn smaller. */
    private static final java.util.Map<String, Float> SIZES = java.util.Map.ofEntries(java.util.Map.entry("moonfang_alpha", 0.62F), java.util.Map.entry("silk_matron", 0.85F), java.util.Map.entry("hollow_king", 0.8F),
            java.util.Map.entry("icy_monkey", 0.72F), java.util.Map.entry("tornado_witch", 0.8F), java.util.Map.entry("jenivia", 0.5F), java.util.Map.entry("dragoon", 0.5F), java.util.Map.entry("dark_angel", 0.75F),
            java.util.Map.entry("magician", 0.8F), java.util.Map.entry("shadow_shark", 0.75F), java.util.Map.entry("frozen_sorcerer", 0.92F), java.util.Map.entry("yeti", 0.92F), java.util.Map.entry("forsaken_knight", 0.72F), java.util.Map.entry("hydra", 0.62F));

    private record Line(FormattedCharSequence text, int x, int color) {}

    /** The page and the number of players stay as they were until the game is closed. */
    private static int realm = -1, index, players = 1;

    private final List<Line> lines = new ArrayList<>();
    private int left, top, panel;
    private float spin = 25, zoom = 1, scroll;
    private boolean turning;
    @Nullable
    private RealmBoss model;

    EncyclopediaScreen() {
        super(Component.translatable("item.veilrealms.boss_encyclopedia"));
    }

    @Override
    protected void init() {
        panel = Math.min(width - 8, 400);
        left = (width - panel) / 2;
        top = (height - HEIGHT) / 2;
        if (realm < 0) firstUnbeaten();
        show(realm, index);
    }

    private void firstUnbeaten() {
        realm = 0;
        for (Realm r : Realm.values()) for (int i = 0; i < r.bosses.size(); i++) if (!beaten(r, i)) {
            realm = r.ordinal();
            index = i;
            return;
        }
    }

    private boolean beaten(Realm r, int i) {
        return BossProgress.hasDefeated(minecraft.player, r.bosses.get(i).type().get());
    }

    private static Realm shown() {
        return Realm.values()[realm];
    }

    /** A shield would hide what the page wants to show. */
    static boolean isPicture(net.minecraft.world.entity.Entity entity) {
        return net.minecraft.client.Minecraft.getInstance().screen instanceof EncyclopediaScreen book && book.model == entity;
    }

    // ---------------------------------------------------------------- the page
    private void show(int newRealm, int newIndex) {
        if (newRealm != realm || newIndex != index) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
        realm = newRealm;
        index = newIndex;
        scroll = 0;
        spin = 20;
        zoom = 1;
        var type = shown().bosses.get(index).type().get();
        model = type.create(minecraft.level);
        String key = "guide.veilrealms." + Bestiary.id(type) + ".";
        lines.clear();
        var before = shown().before(minecraft.player, index);
        if (!beaten(shown(), index) && !before.isEmpty()) {
            write(Component.translatable("guide.veilrealms.asleep", before.stream().map(b -> b.type().get().getDescription().getString()).collect(Collectors.joining(", "))), 0, RED);
            space();
        }
        write(Component.translatable(key + "about"), 0, WHITE);
        space();
        write(Component.translatable("guide.veilrealms.skills"), 0, BLUE);
        for (int i = 1; I18n.exists(key + "skill" + i); i++) {
            write(Component.translatable(key + "skill" + i), 4, GOLD);
            write(Component.translatable(key + "skill" + i + ".desc"), 10, 0xFFC9D6F2);
        }
        space();
        write(Component.translatable("guide.veilrealms.tip"), 0, BLUE);
        write(Component.translatable(key + "tip"), 4, GREEN);
    }

    private void write(Component text, int x, int color) {
        for (var part : font.split(text, textWidth() - x)) lines.add(new Line(part, x, color));
    }

    private void space() {
        lines.add(new Line(FormattedCharSequence.EMPTY, 0, 0));
    }

    /** One boss further, into the next realm after the last one of this one. */
    private void turn(int step) {
        int r = realm, i = index + step, count = Realm.values().length;
        if (i < 0 || i >= shown().bosses.size()) {
            r = Math.floorMod(r + step, count);
            i = step > 0 ? 0 : Realm.values()[r].bosses.size() - 1;
        }
        show(r, i);
    }

    // ---------------------------------------------------------------- places
    private int tabWidth() {
        return (panel - 12) / Realm.values().length;
    }

    private int tabX(int i) {
        return left + 6 + i * tabWidth();
    }

    private int rowY(int i) {
        return top + 27 + i * ROW;
    }

    private int modelTop() {
        return top + 95;
    }

    private int modelBottom() {
        return top + HEIGHT - 18;
    }

    private int pageX() {
        return left + SIDE + 14;
    }

    private int pageRight() {
        return left + panel - 8;
    }

    private int textWidth() {
        return pageRight() - pageX() - 6;
    }

    private int textTop() {
        return top + 79;
    }

    private int textBottom() {
        return top + HEIGHT - 7;
    }

    private float maxScroll() {
        return Math.max(0, lines.size() * LINE - (textBottom() - textTop()));
    }

    private static boolean in(double mouseX, double mouseY, int x0, int y0, int x1, int y1) {
        return mouseX >= x0 && mouseX < x1 && mouseY >= y0 && mouseY < y1;
    }

    private boolean overModel(double mouseX, double mouseY) {
        return in(mouseX, mouseY, left + 6, modelTop(), left + 6 + SIDE, modelBottom());
    }

    private Component playerText() {
        return Component.translatable("guide.veilrealms.players", players);
    }

    private boolean overPlayers(double mouseX, double mouseY) {
        return in(mouseX, mouseY, pageRight() - font.width(playerText()) - 8, top + 48, pageRight(), top + 60);
    }

    // ---------------------------------------------------------------- drawing
    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(gui, mouseX, mouseY, partialTick);
        Ui.panel(gui, left, top, panel, HEIGHT);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.render(gui, mouseX, mouseY, partialTick);
        if (model == null) return;
        if (!turning) spin += minecraft.getTimer().getRealtimeDeltaTicks() * 1.2F;
        tabs(gui, mouseX, mouseY);
        list(gui, mouseX, mouseY);
        model(gui);
        ItemStack hovered = page(gui, mouseX, mouseY);
        text(gui);
        if (hovered != null) gui.renderTooltip(font, hovered, mouseX, mouseY);
        else if (overPlayers(mouseX, mouseY)) gui.renderTooltip(font, Component.translatable("guide.veilrealms.players.tip"), mouseX, mouseY);
        else if (overModel(mouseX, mouseY) && !turning) gui.renderTooltip(font, Component.translatable("guide.veilrealms.model.tip"), mouseX, mouseY);
    }

    private void tabs(GuiGraphics gui, int mouseX, int mouseY) {
        for (Realm r : Realm.values()) {
            int i = r.ordinal(), x = tabX(i), y = top + 6, w = tabWidth() - 2, done = 0;
            for (int b = 0; b < r.bosses.size(); b++) if (beaten(r, b)) done++;
            gui.fill(x, y, x + w, y + TAB, 0xFF141033);
            Ui.row(gui, x, y, w, TAB, false, i == realm || in(mouseX, mouseY, x, y, x + w, y + TAB));
            if (i == realm) gui.fill(x, y + TAB - 1, x + w, y + TAB, GOLD);
            Component name = Component.translatable("guide.veilrealms.realm." + r.name().toLowerCase(Locale.ROOT)).append(" " + done + "/" + r.bosses.size());
            gui.drawCenteredString(font, name, x + w / 2, y + 4, done == r.bosses.size() ? GREEN : i == realm ? WHITE : GREY);
        }
    }

    private void list(GuiGraphics gui, int mouseX, int mouseY) {
        int x = left + 6;
        for (int i = 0; i < shown().bosses.size(); i++) {
            int y = rowY(i);
            boolean over = in(mouseX, mouseY, x, y, x + SIDE, y + ROW);
            Ui.row(gui, x, y, SIDE, ROW - 1, i == index, over);
            boolean last = i == shown().bosses.size() - 1;
            gui.drawString(font, shown().bosses.get(i).type().get().getDescription(), x + 4, y + 2, last ? GOLD : i == index ? WHITE : GREY);
            if (beaten(shown(), i)) gui.drawString(font, "\u2714", x + SIDE - 11, y + 2, GREEN);
        }
        int all = 0, done = 0;
        for (Realm r : Realm.values()) for (int b = 0; b < r.bosses.size(); b++, all++) if (beaten(r, b)) done++;
        gui.drawCenteredString(font, Component.translatable("guide.veilrealms.total", done, all), x + SIDE / 2, top + HEIGHT - 13, done == all ? GREEN : GREY);
    }

    private void model(GuiGraphics gui) {
        int x0 = left + 6, x1 = x0 + SIDE, y0 = modelTop(), y1 = modelBottom();
        Ui.inset(gui, x0, y0, x1 - x0, y1 - y0);
        gui.fillGradient(x0 + 2, y0 + 2, x1 - 2, y1 - 2, 0xC03C3268, 0x20141033);
        float high = model.getBbHeight(), size = Math.min((y1 - y0) * 0.72F / high, SIDE * 0.55F / model.getBbWidth()) * SIZES.getOrDefault(Bestiary.id(model.getType()), 1F) * zoom;
        var tilt = new Quaternionf().rotateX(-0.15F);
        var pose = new Quaternionf().rotateZ(Mth.PI).mul(tilt).rotateY(spin * Mth.DEG_TO_RAD);
        gui.enableScissor(x0 + 1, y0 + 1, x1 - 1, y1 - 1);
        InventoryScreen.renderEntityInInventory(gui, (x0 + x1) / 2F, (y0 + y1) / 2F, size, new Vector3f(0, high / 2, 0), pose, tilt, model);
        gui.disableScissor();
    }

    /** Everything above the text. Returns the drop the mouse points at. */
    @Nullable
    private ItemStack page(GuiGraphics gui, int mouseX, int mouseY) {
        Realm.Boss boss = shown().bosses.get(index);
        var entry = Bestiary.of(boss.type().get());
        boolean last = boss == shown().finalBoss(), done = beaten(shown(), index);
        int x = pageX(), right = pageRight();
        gui.drawString(font, model.getType().getDescription(), x, top + 28, last ? GOLD : WHITE);
        Component state = Component.translatable(done ? "guide.veilrealms.beaten" : "guide.veilrealms.not_beaten");
        gui.drawString(font, state, right - font.width(state), top + 28, done ? GREEN : GREY);
        Component lair = Component.translatable("structure.veilrealms." + boss.lair());
        gui.drawString(font, last ? Component.translatable("guide.veilrealms.final", lair) : lair, x, top + 39, GREY);

        double health = model.getMaxHealth() * RealmBoss.partyHealth(players);
        String amount = entry.lives().stream().map(life -> String.valueOf(Math.round(health * life))).collect(Collectors.joining(" + "));
        gui.drawString(font, Component.translatable("guide.veilrealms.health", amount), x, top + 50, 0xFFFF9C9C);
        int box = right - font.width(playerText()) - 8;
        gui.fill(box, top + 48, right, top + 60, overPlayers(mouseX, mouseY) ? 0xFF5A4A8C : 0xFF3C3268);
        gui.drawString(font, playerText(), box + 4, top + 50, WHITE);

        ItemStack hovered = null;
        Component drops = Component.translatable("guide.veilrealms.drops");
        gui.drawString(font, drops, x, top + 64, BLUE);
        int at = x + font.width(drops) + 5;
        for (ItemStack stack : entry.stacks()) {
            gui.renderItem(stack, at, top + 59);
            if (in(mouseX, mouseY, at, top + 59, at + 16, top + 75)) hovered = stack;
            at += 18;
        }
        return hovered;
    }

    private void text(GuiGraphics gui) {
        int y0 = textTop(), y1 = textBottom();
        gui.enableScissor(pageX(), y0, pageRight(), y1);
        for (int i = 0; i < lines.size(); i++) {
            int y = y0 + 1 + i * LINE - Math.round(scroll);
            if (y > y0 - LINE && y < y1) gui.drawString(font, lines.get(i).text(), pageX() + lines.get(i).x(), y, lines.get(i).color());
        }
        gui.disableScissor();
        if (maxScroll() <= 0) return;
        int length = y1 - y0, thumb = Math.max(12, length * length / (lines.size() * LINE)), y = y0 + Math.round((length - thumb) * scroll / maxScroll());
        gui.fill(pageRight() - 2, y0, pageRight(), y1, DARK);
        gui.fill(pageRight() - 2, y, pageRight(), y + thumb, 0xFF7E6BB8);
    }

    @Override
    public void tick() {
        if (model == null) return;
        // it never lives in the world, so it has to be kept moving here
        model.tickCount++;
        model.walkAnimation.update(0.35F, 0.4F);
        model.setYRot(180);
        model.yRotO = model.yBodyRot = model.yBodyRotO = model.yHeadRot = model.yHeadRotO = 180;
    }

    // ---------------------------------------------------------------- mouse and keys
    private void scrollBy(float amount) {
        scroll = Mth.clamp(scroll + amount, 0, maxScroll());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < Realm.values().length; i++) if (in(mouseX, mouseY, tabX(i), top + 6, tabX(i) + tabWidth() - 2, top + 6 + TAB)) {
            if (i != realm) show(i, 0);
            return true;
        }
        for (int i = 0; i < shown().bosses.size(); i++) if (in(mouseX, mouseY, left + 6, rowY(i), left + 6 + SIDE, rowY(i) + ROW)) {
            if (i != index) show(realm, i);
            return true;
        }
        if (overPlayers(mouseX, mouseY)) {
            players = Math.floorMod(players - 1 + (button == 1 ? -1 : 1), MOST_PLAYERS) + 1;
            return true;
        }
        if (overModel(mouseX, mouseY)) return turning = true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        turning = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!turning) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        spin -= (float) dragX * 1.5F;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (overModel(mouseX, mouseY)) zoom = Mth.clamp(zoom * (scrollY > 0 ? 1.15F : 1 / 1.15F), 0.4F, 3);
        else scrollBy((float) -scrollY * LINE * 2);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (Keys.ENCYCLOPEDIA.matches(key, scan)) {
            onClose();
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_DOWN -> turn(1);
            case GLFW.GLFW_KEY_UP -> turn(-1);
            case GLFW.GLFW_KEY_RIGHT -> show((realm + 1) % Realm.values().length, 0);
            case GLFW.GLFW_KEY_LEFT -> show(Math.floorMod(realm - 1, Realm.values().length), 0);
            case GLFW.GLFW_KEY_PAGE_DOWN -> scrollBy(LINE * 8);
            case GLFW.GLFW_KEY_PAGE_UP -> scrollBy(-LINE * 8);
            default -> {
                return super.keyPressed(key, scan, modifiers);
            }
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
