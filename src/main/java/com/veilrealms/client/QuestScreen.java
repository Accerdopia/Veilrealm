package com.veilrealms.client;

import com.veilrealms.magic.Magic.Action;
import com.veilrealms.magic.Mastery;
import com.veilrealms.quest.Quest;
import com.veilrealms.quest.Quests;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The worlds on the left, the quests of the chosen one beside them, and on the right all about one quest. */
class QuestScreen extends Screen {
    private static final int WIDTH = 412, HEIGHT = 236, SIDE = 112, ROW = 20, LIST = 138, LINE = 17, PAGE = 134, BOX = 50;
    private static final int WHITE = 0xFFF4F8FF, GREY = 0xFF9A93BE, DARK = 0xFF6A6390, GREEN = 0xFF7CE38B, GOLD = 0xFFF2D675;
    /** Both stay as they were until the game is closed. */
    private static int chosen = -1, picked;
    private int left, top;
    private float spin;
    private Button way, give;
    @Nullable
    private LivingEntity model;
    /** The full name of the row under the mouse, if there was no room for it. */
    @Nullable
    private Component cut;

    QuestScreen() {
        super(Component.translatable("screen.veilrealms.quest_title"));
    }

    private static TrialWorld world() {
        return TrialWorld.values()[chosen];
    }

    private static Quest quest() {
        return Quest.of(world()).get(picked);
    }

    // ---------------------------------------------------------------- layout
    private int listX() {
        return left + 6 + SIDE + 6;
    }

    private int pageX() {
        return listX() + LIST + 8;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        if (chosen < 0) {
            TrialWorld here = TrialWorld.of(minecraft.level);
            chosen = here == null ? 0 : here.ordinal();
        }
        way = addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.way"), b -> {
            Keys.send(Action.GUIDE, chosen, camp(quest()) ? "camp" : "");
            onClose();
        }, pageX(), top + HEIGHT - 24, PAGE));
        give = addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.hand_in"), b -> Keys.send(Action.HAND_IN, 0, quest().id()), pageX(), top + HEIGHT - 24, PAGE));
        addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.mastery"), b -> minecraft.setScreen(new MasteryScreen()), left + 8, top + HEIGHT - 24, SIDE - 2));
        show(chosen, picked);
    }

    private static boolean camp(Quest quest) {
        return quest.kind() == Quest.Kind.RESCUE || quest.kind() == Quest.Kind.BRING;
    }

    private void show(int world, int index) {
        chosen = world;
        picked = index;
        Quest quest = quest();
        model = switch (quest.kind()) {
            case WIN -> world().boss.get().create(minecraft.level);
            case RESCUE, BRING -> ModEntities.TRAVELER.get().create(minecraft.level).of(world());
            case SLAY -> quest.prey().create(minecraft.level) instanceof LivingEntity living ? living : null;
            default -> null;
        };
    }

    private boolean overWorld(int i, double mouseX, double mouseY) {
        return mouseX >= left + 8 && mouseX < left + 6 + SIDE && mouseY >= top + 26 + i * ROW && mouseY < top + 25 + (i + 1) * ROW;
    }

    private boolean overQuest(int i, double mouseX, double mouseY) {
        return mouseX >= listX() + 2 && mouseX < listX() + LIST && mouseY >= top + 26 + i * LINE && mouseY < top + 26 + (i + 1) * LINE;
    }

    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(gui, mouseX, mouseY, partialTick);
        Ui.panel(gui, left, top, WIDTH, HEIGHT);
        Ui.inset(gui, left + 6, top + 24, SIDE + 2, TrialWorld.values().length * ROW + 3);
        Ui.inset(gui, listX(), top + 24, LIST + 2, Quest.of(world()).size() * LINE + 4);
    }

    // ---------------------------------------------------------------- drawing
    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        Quests quests = Quests.get(minecraft.player);
        Quest quest = quest();
        boolean done = quests.done(quest), open = quests.open(quest), guide = camp(quest) || quest.kind() == Quest.Kind.FIND || quest.kind() == Quest.Kind.WIN;
        way.visible = guide;
        way.active = world().dimension == minecraft.level.dimension();
        give.visible = quest.kind() == Quest.Kind.GATHER && !done;
        give.active = open && Quests.carries(minecraft.player, quest);
        super.render(gui, mouseX, mouseY, partialTick);
        Ui.title(gui, title, left + 15, top + 10, left + WIDTH - 12);
        for (TrialWorld w : TrialWorld.values()) {
            int i = w.ordinal(), y = top + 26 + i * ROW, count = quests.done(w), all = Quest.of(w).size();
            Ui.row(gui, left + 8, y, SIDE - 2, ROW - 1, i == chosen, overWorld(i, mouseX, mouseY));
            gui.drawString(font, w.displayName(), left + 13, y + 6, count == all ? GREEN : i == chosen ? WHITE : GREY);
            String text = count + "/" + all;
            gui.drawString(font, text, left + SIDE + 2 - font.width(text), y + 6, count == all ? GREEN : GREY);
        }
        // everything together: the ranks of the spells ask for it
        int all = Quest.all().size(), count = quests.done();
        gui.drawString(font, Component.translatable("screen.veilrealms.all_quests", count, all), left + 9, top + 176, WHITE);
        Ui.bar(gui, left + 8, top + 187, SIDE - 2, (float) count / all, 0xF2D675);

        List<Quest> list = Quest.of(world());
        cut = null;
        for (int i = 0; i < list.size(); i++) row(gui, quests, list.get(i), i, listX() + 2, top + 26 + i * LINE, overQuest(i, mouseX, mouseY));
        ItemStack hovered = page(gui, quests, quest, mouseX, mouseY);
        if (hovered != null) gui.renderTooltip(font, hovered, mouseX, mouseY);
        else tips(gui, quests, mouseX, mouseY);
    }

    private void row(GuiGraphics gui, Quests quests, Quest quest, int i, int x, int y, boolean over) {
        boolean done = quests.done(quest), open = quests.open(quest);
        Ui.row(gui, x, y, LIST - 2, LINE, i == picked, over);
        gui.renderItem(icon(quest), x + 4, y);
        if (!open) gui.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), x + 4, y, x + 20, y + 16, 0xA0141033);
        boolean chain = quest.kind() == Quest.Kind.CHAIN;
        String mark = done ? "\u2714" : quest.count() > 1 && open && (chain || quests.progress(quest) > 0) ? quests.progress(quest) + "/" + quest.count() : "";
        int wide = LIST - 31 - (open || done ? font.width(mark) : 9);
        String name = quest.title().getString();
        if (font.width(name) > wide) {
            if (over) cut = quest.title();
            name = font.plainSubstrByWidth(name, wide - font.width("\u2026")) + "\u2026";
        }
        gui.drawString(font, name, x + 23, y + 5, done ? GREEN : !open ? DARK : i == picked ? WHITE : chain ? GOLD : 0xFFD8D0F0);
        if (!mark.isEmpty()) gui.drawString(font, mark, x + LIST - 5 - font.width(mark), y + 5, done ? GREEN : GREY);
        else if (!open) lock(gui, x + LIST - 13, y + 4);
    }

    private static void lock(GuiGraphics gui, int x, int y) {
        gui.fill(x + 1, y, x + 6, y + 1, GREY);
        gui.fill(x + 1, y, x + 2, y + 4, GREY);
        gui.fill(x + 5, y, x + 6, y + 4, GREY);
        gui.fill(x, y + 4, x + 7, y + 9, GREY);
        gui.fill(x + 3, y + 5, x + 4, y + 7, 0xFF1B1636);
    }

    private static ItemStack icon(Quest quest) {
        Item item = switch (quest.kind()) {
            case HUNT -> ModItems.MOONWEAVE_STAFF.get();
            case FIND -> Items.COMPASS;
            case WIN -> quest.world().essence();
            case SLAY -> SpawnEggItem.byId(quest.prey()) == null ? Items.IRON_SWORD : SpawnEggItem.byId(quest.prey());
            case RESCUE -> Items.SHIELD;
            case CHAIN -> quest.key().equals("legend") ? Items.NETHER_STAR : Items.WRITABLE_BOOK;
            default -> quest.item();
        };
        return new ItemStack(item);
    }

    private ItemStack page(GuiGraphics gui, Quests quests, Quest quest, int mouseX, int mouseY) {
        int x = pageX(), y = top + 26, bottom = top + HEIGHT - 52;
        boolean done = quests.done(quest), open = quests.open(quest);
        y = text(gui, quest.title(), x, y, bottom, done ? GREEN : GOLD) + 1;
        box(gui, quest, x, y);
        y += BOX + 4;
        y = text(gui, quest.goal(), x, y, bottom, WHITE) + 2;
        if (quest.kind() == Quest.Kind.CHAIN && quest.count() <= 3) for (Quest q : quest.before()) {
            gui.drawString(font, quests.done(q) ? "\u2714" : "\u2022", x, y, quests.done(q) ? GREEN : GOLD);
            gui.drawString(font, q.title(), x + 10, y, quests.done(q) ? GREEN : WHITE);
            y += 10;
        } else if (quest.count() > 1 || quest.kind() == Quest.Kind.GATHER) {
            boolean items = quest.kind() == Quest.Kind.GATHER || quest.kind() == Quest.Kind.BRING;
            int have = items && !done ? Math.min(quest.count(), minecraft.player.getInventory().countItem(quest.item())) : quests.progress(quest);
            String count = have + "/" + quest.count();
            Ui.bar(gui, x, y, PAGE - 6 - font.width(count), (float) have / quest.count(), have >= quest.count() ? 0x7CE38B : 0xB98CFF);
            gui.drawString(font, count, x + PAGE - font.width(count), y + 1, have >= quest.count() ? GREEN : GREY);
            y += 12;
        }
        if (!open) {
            MutableComponent first = Component.empty();
            for (Quest q : quest.before()) if (!quests.done(q)) first.append(first.getSiblings().isEmpty() ? "" : ", ").append(q.title());
            text(gui, Component.translatable("screen.veilrealms.first", first), x, y, bottom, 0xFFFF9A8A);
        } else text(gui, quest.story(), x, y, bottom, GREY);

        // what it gives
        y = top + HEIGHT - 47;
        ItemStack hovered = null;
        List<Mastery.Price> rewards = quest.rewards();
        for (int i = 0; i < rewards.size(); i++) {
            ItemStack stack = new ItemStack(rewards.get(i).item(), rewards.get(i).count());
            int ix = x + 2 + i * 23;
            Ui.slot(gui, ix, y, done, false);
            gui.renderItem(stack, ix, y);
            gui.renderItemDecorations(font, stack, ix, y);
            if (mouseX >= ix && mouseX < ix + 16 && mouseY >= y && mouseY < y + 16) hovered = stack;
        }
        gui.drawString(font, Component.translatable("screen.veilrealms.quest_xp", quest.xp()), x + 6 + rewards.size() * 23, y + 4, done ? GREEN : 0xFFBFD0FF);
        return hovered;
    }

    private int text(GuiGraphics gui, Component text, int x, int y, int bottom, int color) {
        for (FormattedCharSequence line : font.split(text, PAGE)) {
            if (y + 9 > bottom) break;
            gui.drawString(font, line, x, y, color);
            y += 10;
        }
        return y;
    }

    /** The creature or the thing it is about, turning slowly. */
    private void box(GuiGraphics gui, Quest quest, int x, int y) {
        Ui.inset(gui, x, y, PAGE, BOX);
        gui.fillGradient(x + 2, y + 2, x + PAGE - 2, y + BOX - 2, 0xC03C3268, 0x20141033);
        spin += minecraft.getTimer().getRealtimeDeltaTicks() * 1.4F;
        if (model == null) {
            gui.pose().pushPose();
            gui.pose().translate(x + PAGE / 2F - 18, y + 7 + Math.sin(spin * 0.06) * 1.5, 0);
            gui.pose().scale(2.25F, 2.25F, 1);
            gui.renderItem(icon(quest), 0, 0);
            gui.pose().popPose();
            return;
        }
        float size = Math.min((BOX - 12) / (model.getBbHeight() + (model instanceof com.veilrealms.entity.Traveler ? 0.35F : 0)), 60 / Math.max(1, model.getBbWidth()));
        model.tickCount = (int) spin;
        model.yBodyRot = model.yBodyRotO = model.yHeadRot = model.yHeadRotO = 180;
        gui.enableScissor(x + 1, y + 1, x + PAGE - 1, y + BOX - 1);
        InventoryScreen.renderEntityInInventory(gui, x + PAGE / 2F, y + BOX - 5, size, new Vector3f(), new Quaternionf().rotationXYZ((float) Math.PI + 0.12F, (float) Math.toRadians(spin), 0), null, model);
        gui.disableScissor();
    }

    /** What did not fit on the page. */
    private void tips(GuiGraphics gui, Quests quests, int mouseX, int mouseY) {
        Quest quest = quest();
        List<Component> lines = new ArrayList<>();
        if (quest.kind() == Quest.Kind.WIN && mouseX >= pageX() && mouseX < pageX() + PAGE && mouseY >= top + 36 && mouseY < top + 38 + BOX) {
            lines.add(Component.translatable("guide.veilrealms." + world().boss.get().toShortString() + ".about"));
            lines.add(Component.translatable("screen.veilrealms.health", (int) model.getMaxHealth()));
            if (quests.beaten(world()) > 0) lines.add(Component.translatable("screen.veilrealms.wins", quests.beaten(world())));
        }
        if (cut != null) lines.add(cut);
        if (!lines.isEmpty()) gui.renderTooltip(font, lines.stream().flatMap(l -> font.split(l, 180).stream()).toList(), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < TrialWorld.values().length; i++) if (overWorld(i, mouseX, mouseY)) {
            show(i, picked);
            return true;
        }
        for (int i = 0; i < Quest.of(world()).size(); i++) if (overQuest(i, mouseX, mouseY)) {
            show(chosen, i);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (Keys.QUESTS.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}