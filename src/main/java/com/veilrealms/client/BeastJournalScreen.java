package com.veilrealms.client;

import com.veilrealms.entity.wild.Beast;
import com.veilrealms.entity.wild.BeastFriends;
import com.veilrealms.entity.wild.Drake;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/** One page for every animal and dragon: worlds on top, animals and the turning model on the left, what they like and can do on the right. */
class BeastJournalScreen extends Screen {
    private static final int HEIGHT = 222, SIDE = 118, ROW = 13, TAB = 16, LINE = 10;
    private static final int GOLD = Ui.GOLD, WHITE = Ui.WHITE, GREY = Ui.GREY, BLUE = 0xFFBFD0FF, GREEN = 0xFF7CE38B;

    private record Line(FormattedCharSequence text, int x, int color) {}

    /** The page stays as it was until the game is closed. */
    private static int world, index;

    /** World by world. */
    private final List<List<EntityType<? extends Beast>>> all = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private int left, top, panel;
    private float spin = 25, zoom = 1, scroll;
    private boolean turning;
    @Nullable
    private Beast model;

    BeastJournalScreen() {
        super(Component.translatable("item.veilrealms.beast_journal"));
        all.add(new ArrayList<>());
        for (var type : ModEntities.beasts()) { // the dragon ends each world
            all.get(all.size() - 1).add(type.get());
            if (type.getId().getPath().endsWith("_dragon") && all.size() < TrialWorld.values().length) all.add(new ArrayList<>());
        }
    }

    /** For pictures. */
    static BeastJournalScreen at(int world, int index) {
        BeastJournalScreen.world = world;
        BeastJournalScreen.index = index;
        return new BeastJournalScreen();
    }

    @Override
    protected void init() {
        panel = Math.min(width - 8, 400);
        left = (width - panel) / 2;
        top = (height - HEIGHT) / 2;
        show(world, index);
    }

    private boolean friend(EntityType<?> type) {
        return BeastFriends.has(minecraft.player, type);
    }

    private void show(int newWorld, int newIndex) {
        if (newWorld != world || newIndex != index) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
        world = newWorld;
        index = Math.min(newIndex, all.get(world).size() - 1);
        scroll = 0;
        spin = 25;
        zoom = 1;
        model = all.get(world).get(index).create(minecraft.level);
        if (model == null) return;
        boolean dragon = model instanceof Drake;
        if (dragon) model.setSaddled(true);
        String key = "beast.veilrealms." + BeastClient.name(model.getType()) + ".";
        lines.clear();
        write(Component.translatable(key + "about"), 0, WHITE);
        space();
        write(Component.translatable("beast.veilrealms.win"), 0, BLUE);
        write(Component.translatable(dragon ? "beast.veilrealms.win.dragon" : "beast.veilrealms.win.animal", new ItemStack(model.food()).getHoverName()), 4, 0xFFC9D6F2);
        space();
        write(Component.translatable("beast.veilrealms.can"), 0, BLUE);
        for (int i = 1; I18n.exists(key + "can" + i); i++) write(Component.literal("\u2022 ").append(Component.translatable(key + "can" + i)), 4, GREEN);
        if (dragon) {
            space();
            write(Component.translatable("beast.veilrealms.egg"), 0, BLUE);
            write(Component.translatable("beast.veilrealms.egg.text", Component.translatable("egg.veilrealms." + ((Drake) model).breed.getSerializedName() + ".needs")), 4, 0xFFC9D6F2);
            space();
            write(Component.translatable("beast.veilrealms.fly"), 0, BLUE);
            write(Component.translatable("beast.veilrealms.fly.text", minecraft.options.keyJump.getTranslatedKeyMessage(), Keys.DESCEND.getTranslatedKeyMessage(), minecraft.options.keySprint.getTranslatedKeyMessage(), Keys.BREATH.getTranslatedKeyMessage()), 4, 0xFFC9D6F2);
        }
    }

    private void write(Component text, int x, int color) {
        for (var part : font.split(text, pageRight() - pageX() - 6 - x)) lines.add(new Line(part, x, color));
    }

    private void space() {
        lines.add(new Line(FormattedCharSequence.EMPTY, 0, 0));
    }

    // ---------------------------------------------------------------- places
    private int tabWidth() {
        return (panel - 12) / all.size();
    }

    private int tabX(int i) {
        return left + 6 + i * tabWidth();
    }

    private int rowY(int i) {
        return top + 27 + i * ROW;
    }

    private int modelTop() {
        return top + 27 + 4 * ROW + 3;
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

    private int textTop() {
        return top + 66;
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
        for (int i = 0; i < all.size(); i++) {
            int x = tabX(i), y = top + 6, w = tabWidth() - 2;
            long done = all.get(i).stream().filter(this::friend).count();
            gui.fill(x, y, x + w, y + TAB, 0xFF141033);
            Ui.row(gui, x, y, w, TAB, false, i == world || in(mouseX, mouseY, x, y, x + w, y + TAB));
            if (i == world) gui.fill(x, y + TAB - 1, x + w, y + TAB, GOLD);
            gui.drawCenteredString(font, Component.translatable("beast.veilrealms.world." + TrialWorld.values()[i].getSerializedName()), x + w / 2, y + 4, done == all.get(i).size() ? GREEN : i == world ? WHITE : GREY);
        }
        List<EntityType<? extends Beast>> here = all.get(world);
        for (int i = 0; i < here.size(); i++) {
            int x = left + 6, y = rowY(i);
            Ui.row(gui, x, y, SIDE, ROW - 1, i == index, in(mouseX, mouseY, x, y, x + SIDE, y + ROW));
            gui.drawString(font, here.get(i).getDescription(), x + 4, y + 2, i == here.size() - 1 ? GOLD : i == index ? WHITE : GREY);
            if (friend(here.get(i))) gui.drawString(font, "\u2764", x + SIDE - 11, y + 2, 0xFFFF7C8C);
        }
        long friends = all.stream().flatMap(List::stream).filter(this::friend).count(), total = all.stream().mapToLong(List::size).sum();
        gui.drawCenteredString(font, Component.translatable("beast.veilrealms.friends", friends, total), left + 6 + SIDE / 2, top + HEIGHT - 13, friends == total ? GREEN : GREY);
        model(gui);
        ItemStack hovered = page(gui, mouseX, mouseY);
        text(gui);
        if (hovered != null) gui.renderTooltip(font, hovered, mouseX, mouseY);
        else if (overModel(mouseX, mouseY) && !turning) gui.renderTooltip(font, Component.translatable("guide.veilrealms.model.tip"), mouseX, mouseY);
    }

    private void model(GuiGraphics gui) {
        int x0 = left + 6, x1 = x0 + SIDE, y0 = modelTop(), y1 = modelBottom();
        Ui.inset(gui, x0, y0, x1 - x0, y1 - y0);
        gui.fillGradient(x0 + 2, y0 + 2, x1 - 2, y1 - 2, 0xC03C3268, 0x20141033);
        // wings and tails reach far past the hitbox
        String name = BeastClient.name(model.getType());
        float room = switch (name) {
            case "void_ray", "highland_elk" -> 0.55F;
            case "mossback" -> 0.52F;
            case "moon_hare" -> 0.62F;
            case "sky_whale", "magma_snail", "blink_gecko", "bounce_toad" -> 0.6F;
            case "glimmerfly" -> 0.5F;
            case "magpie", "ember_fox" -> 0.68F;
            default -> name.endsWith("_dragon") ? 0.52F : 0.85F;
        };
        float high = model.getBbHeight(), size = Math.min((y1 - y0) * 0.85F / high, SIDE * 0.8F / model.getBbWidth()) * room * zoom;
        var tilt = new Quaternionf().rotateX(-0.15F);
        var pose = new Quaternionf().rotateZ(Mth.PI).mul(tilt).rotateY(spin * Mth.DEG_TO_RAD);
        gui.enableScissor(x0 + 1, y0 + 1, x1 - 1, y1 - 1);
        InventoryScreen.renderEntityInInventory(gui, (x0 + x1) / 2F, (y0 + y1) / 2F, size, new Vector3f(0, high / 2, 0), pose, tilt, model);
        gui.disableScissor();
    }

    /** Everything above the text. Returns the food if the mouse points at it. */
    @Nullable
    private ItemStack page(GuiGraphics gui, int mouseX, int mouseY) {
        int x = pageX(), right = pageRight(), y = top + 28;
        gui.drawString(font, model.getType().getDescription(), x, y, model instanceof Drake ? GOLD : WHITE);
        Component state = Component.translatable(friend(model.getType()) ? "beast.veilrealms.friend" : "beast.veilrealms.stranger");
        gui.drawString(font, state, right - font.width(state), y, friend(model.getType()) ? GREEN : GREY);
        Component stats = Component.translatable("guide.veilrealms.health", (int) model.getMaxHealth());
        if (model.seats() > 0) stats = stats.copy().append("   ").append(Component.translatable("beast.veilrealms.seats", model.seats()));
        gui.drawString(font, stats, x, y + 12, 0xFFFF9C9C);
        ItemStack food = new ItemStack(model.food());
        Component loves = Component.translatable("beast.veilrealms.loves");
        gui.drawString(font, loves, x, y + 25, BLUE);
        int at = x + font.width(loves) + 4;
        gui.renderItem(food, at, y + 20);
        gui.drawString(font, food.getHoverName(), at + 20, y + 25, WHITE);
        return in(mouseX, mouseY, at, y + 20, at + 16, y + 36) ? food : null;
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
        gui.fill(pageRight() - 2, y0, pageRight(), y1, 0xFF0D0A1E);
        gui.fill(pageRight() - 2, y, pageRight(), y + thumb, 0xFF7E6BB8);
    }

    @Override
    public void tick() {
        if (model == null) return;
        // it never lives in the world, so it has to be kept moving here
        model.tickCount++;
        if (!model.floats()) model.walkAnimation.update(0.35F, 0.4F);
        model.setOnGround(!model.floats());
        model.animate();
        model.setYRot(180);
        model.yRotO = model.yBodyRot = model.yBodyRotO = model.yHeadRot = model.yHeadRotO = 180;
    }

    // ---------------------------------------------------------------- mouse and keys
    private void scrollBy(float amount) {
        scroll = Mth.clamp(scroll + amount, 0, maxScroll());
    }

    /** One animal further, into the next world after the last one of this one. */
    private void turn(int step) {
        int w = world, i = index + step;
        if (i < 0 || i >= all.get(world).size()) {
            w = Math.floorMod(w + step, all.size());
            i = step > 0 ? 0 : all.get(w).size() - 1;
        }
        show(w, i);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < all.size(); i++) if (in(mouseX, mouseY, tabX(i), top + 6, tabX(i) + tabWidth() - 2, top + 6 + TAB)) {
            if (i != world) show(i, 0);
            return true;
        }
        for (int i = 0; i < all.get(world).size(); i++) if (in(mouseX, mouseY, left + 6, rowY(i), left + 6 + SIDE, rowY(i) + ROW)) {
            if (i != index) show(world, i);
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
        if (Keys.JOURNAL.matches(key, scan)) {
            onClose();
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_DOWN -> turn(1);
            case GLFW.GLFW_KEY_UP -> turn(-1);
            case GLFW.GLFW_KEY_RIGHT -> show((world + 1) % all.size(), 0);
            case GLFW.GLFW_KEY_LEFT -> show(Math.floorMod(world - 1, all.size()), 0);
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