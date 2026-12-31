package com.veilrealms.client;

import com.veilrealms.entity.boss.BossProgress;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.Magic.Action;
import com.veilrealms.magic.Mastery;
import com.veilrealms.magic.Spell;
import com.veilrealms.quest.Quests;
import com.veilrealms.quest.TrialWorld;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** All spells on the left with their ranks; on the right what the chosen one still needs to rise. The server checks everything again. */
class MasteryScreen extends Screen {
    private static final int WIDTH = 360, HEIGHT = 238, SIDE = 122, ROW = 21;
    private static final int WHITE = 0xFFF4F8FF, GREY = 0xFF9A93BE, GREEN = 0xFF7CE38B, RED = 0xFFFF8A8A, BLUE = 0xFFBFD0FF;
    /** Stays as it was until the game is closed. */
    private static Spell chosen = Spell.MOON_BOLT;
    private int left, top;
    private Button rise;
    /** Where a boss lives or which world a trial is in, while the mouse is on it. */
    private Component place;

    MasteryScreen() {
        super(Component.translatable("screen.veilrealms.mastery"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        rise = addRenderableWidget(Ui.button(Component.empty(), b -> Keys.send(Action.RISE, 0, chosen.getSerializedName()), left + SIDE + 14, top + HEIGHT - 25, WIDTH - SIDE - 24));
        addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.quests"), b -> minecraft.setScreen(new QuestScreen()), left + WIDTH - 66, top + 7, 54));
    }

    private boolean known(Spell spell) {
        return Magic.get(minecraft.player).known().contains(spell);
    }

    private int rowY(int i) {
        return top + 24 + i * ROW;
    }

    private boolean over(int i, double mouseX, double mouseY) {
        return mouseX >= left + 6 && mouseX < left + 6 + SIDE && mouseY >= rowY(i) && mouseY < rowY(i) + ROW - 1;
    }

    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(gui, mouseX, mouseY, partialTick);
        Ui.panel(gui, left, top, WIDTH, HEIGHT);
        Ui.inset(gui, left + 6, top + 22, SIDE + 2, 9 * ROW + 3);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        Player player = minecraft.player;
        Mastery rank = Mastery.of(player, chosen), next = rank.next();
        rise.visible = known(chosen) && rank != Mastery.SUPREME;
        rise.active = next.ready(player, chosen);
        rise.setMessage(Component.translatable("screen.veilrealms.rise", next.displayName()));
        super.render(gui, mouseX, mouseY, partialTick);
        Ui.title(gui, title, left + 15, top + 10, left + WIDTH - 72);
        for (Spell spell : Spell.values()) {
            int i = spell.ordinal(), y = rowY(i);
            boolean known = known(spell);
            Ui.row(gui, left + 8, y, SIDE - 2, ROW - 1, spell == chosen, over(i, mouseX, mouseY));
            gui.blit(spell.icon(), left + 11, y + 2, 0, 0, 16, 16, 16, 16);
            if (!known) gui.fill(left + 11, y + 2, left + 27, y + 18, 0xC80D0A1E);
            gui.drawString(font, Component.translatable("spell.veilrealms." + spell.getSerializedName()), left + 31, y + 2, known ? WHITE : GREY);
            if (known) gui.drawString(font, Mastery.of(player, spell).displayName(), left + 31, y + 11, WHITE);
        }
        place = null;
        ItemStack hovered = page(gui, player, rank, next, mouseX, mouseY);
        if (place != null) gui.renderTooltip(font, place, mouseX, mouseY);
        if (hovered != null) gui.renderTooltip(font, hovered, mouseX, mouseY);
    }

    /** Five small lights, as many burning as the spell has risen. */
    static void pips(GuiGraphics gui, Mastery rank, int x, int y) {
        for (int i = 0; i < 5; i++) gui.fill(x + i * 3, y, x + i * 3 + 2, y + 2, i < rank.ordinal() ? 0xFF000000 | rank.color : 0xFF3A3358);
    }

    private ItemStack page(GuiGraphics gui, Player player, Mastery rank, Mastery next, int mouseX, int mouseY) {
        int x = left + SIDE + 14, y = top + 26, wide = WIDTH - SIDE - 24;
        gui.drawString(font, chosen.displayName().append(Component.literal("  ").withColor(0xFFFFFF)).append(rank.displayName()), x, y, WHITE);
        if (!known(chosen)) {
            text(gui, Component.translatable("screen.veilrealms.unknown"), x, y + 14, wide, RED);
            return null;
        }
        boolean last = next == Mastery.SUPREME && rank != next; // this page has the most to say
        if (!last) gui.drawString(font, bonus(rank), x, y + 11, GREY);
        y += last ? 15 : 25;
        if (rank == Mastery.SUPREME) {
            y = text(gui, Component.translatable("screen.veilrealms.supreme"), x, y, wide, 0xFF000000 | rank.color) + 6;
            y = text(gui, chosen.form(Mastery.MASTER), x, y, wide, BLUE) + 4;
            text(gui, chosen.form(Mastery.SUPREME), x, y, wide, BLUE);
            return null;
        }
        gui.fill(x, y - 3, x + wide, y - 2, 0xFF5A4A8C);
        gui.drawString(font, Component.translatable("screen.veilrealms.next", next.displayName()), x, y, WHITE);
        gui.drawString(font, bonus(next), x, y + 10, GREY);
        y += 21;
        // practice
        int xp = Magic.get(player).xp(chosen);
        mark(gui, xp >= next.xp, x, y);
        gui.drawString(font, Component.translatable("screen.veilrealms.need.xp", Math.min(xp, next.xp), next.xp), x + 11, y, WHITE);
        Ui.bar(gui, x + 10, y + 9, wide - 10, (float) xp / next.xp, next.color);
        y += 21;
        // the quests, beside the word above the bosses
        int quests = Quests.get(player).done();
        Component wanted = Component.translatable("screen.veilrealms.need.quests", Math.min(quests, next.quests), next.quests);
        int right = x + wide - font.width(wanted);
        mark(gui, quests >= next.quests, right - 11, y);
        gui.drawString(font, wanted, right, y, WHITE);
        // the bosses
        List<Entry> bosses = next.bosses(chosen).stream().map(b -> new Entry(BossProgress.hasDefeated(player, b.type().get()), b.type().get().getDescription(), Component.translatable("structure.veilrealms." + b.lair()))).toList();
        y = list(gui, Component.translatable("screen.veilrealms.need.bosses"), bosses, x, y, wide, mouseX, mouseY);
        // the trials
        List<Entry> trials = next.worlds.stream().map(w -> new Entry(Quests.get(player).passed(chosen, w), kept(player, w, next), w.displayName())).toList();
        y = list(gui, Component.translatable("screen.veilrealms.need.trials", next.casts(chosen)), trials, x, y, wide, mouseX, mouseY);
        // the price
        y += 1;
        ItemStack hovered = null;
        List<Mastery.Price> prices = next.prices;
        mark(gui, prices.stream().allMatch(p -> p.paid(player)), x, y + 5);
        for (int i = 0; i < prices.size(); i++) {
            ItemStack stack = new ItemStack(prices.get(i).item(), prices.get(i).count());
            int ix = x + 12 + i * 23, have = Math.min(player.getInventory().countItem(stack.getItem()), stack.getCount());
            Ui.slot(gui, ix, y, prices.get(i).paid(player), false);
            gui.renderItem(stack, ix, y);
            String count = have + "/" + stack.getCount();
            gui.pose().pushPose();
            gui.pose().translate(ix + 8, y + 18, 200);
            gui.pose().scale(0.65F, 0.65F, 1);
            gui.drawCenteredString(font, count, 0, 0, prices.get(i).paid(player) ? GREEN : RED);
            gui.pose().popPose();
            if (mouseX >= ix && mouseX < ix + 16 && mouseY >= y && mouseY < y + 16) hovered = stack;
        }
        y += 27;
        if (next == Mastery.MASTER || next == Mastery.SUPREME) text(gui, Component.translatable("screen.veilrealms.gains", chosen.form(next)), x, y, wide, BLUE);
        return hovered;
    }

    private record Entry(boolean done, Component name, Component place) {}

    /** A line that says what to do, and below it with whom, two in a row. */
    private int list(GuiGraphics gui, Component head, List<Entry> entries, int x, int y, int wide, int mouseX, int mouseY) {
        gui.drawString(font, head, x, y, GREY);
        y += 10;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            int ex = x + i % 2 * (wide / 2), ey = y + i / 2 * 10;
            mark(gui, e.done, ex, ey);
            gui.drawString(font, e.name, ex + 11, ey, e.done ? GREEN : WHITE);
            if (mouseX >= ex && mouseX < ex + wide / 2 && mouseY >= ey && mouseY < ey + 10) place = e.place;
        }
        return y + (entries.size() + 1) / 2 * 10 + 1;
    }

    /** The semi-boss, and how many casts are kept from fights that were won with too few. */
    private Component kept(net.minecraft.world.entity.player.Player player, com.veilrealms.quest.TrialWorld world, Mastery next) {
        int casts = Quests.get(player).casts(chosen, world);
        Component name = world.boss.get().getDescription();
        return casts == 0 ? name : Component.translatable("screen.veilrealms.trial_casts", name, casts, next.casts(chosen));
    }

    private static Component bonus(Mastery rank) {
        return Component.translatable("screen.veilrealms.bonus", Math.round((rank.power - 1) * 100), Math.round((1 - rank.thrift) * 100));
    }

    private void mark(GuiGraphics gui, boolean done, int x, int y) {
        gui.drawString(font, done ? "\u2714" : "\u2718", x, y, done ? GREEN : RED);
    }

    private int text(GuiGraphics gui, Component text, int x, int y, int wide, int color) {
        for (var line : font.split(text, wide)) {
            gui.drawString(font, line, x, y, color);
            y += 10;
        }
        return y;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Spell spell : Spell.values()) if (over(spell.ordinal(), mouseX, mouseY)) {
            chosen = spell;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}