package com.veilrealms.client;

import com.veilrealms.magic.Magic;
import com.veilrealms.magic.Magic.Action;
import com.veilrealms.magic.MagicData;
import com.veilrealms.magic.Mastery;
import com.veilrealms.magic.Spell;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Pick a spell above, then a slot below. Right-click empties a slot. The server checks and stores every change. */
class SpellbookScreen extends Screen {
    private static final int WIDTH = 214, HEIGHT = 196, CELL = 24, COLUMNS = 8;
    @Nullable
    private Spell held;
    private int left, top;

    SpellbookScreen() {
        super(Component.translatable("screen.veilrealms.spellbook"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        for (int i = 0; i < MagicData.LOADOUTS; i++) {
            int loadout = i;
            addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.loadout", i + 1), b -> Keys.send(Action.LOADOUT, loadout, ""), left + 11 + i * 64, top + 86, 62));
        }
        addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.mastery"), b -> minecraft.setScreen(new MasteryScreen()), left + 11, top + HEIGHT - 24, 62));
        addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.quests"), b -> minecraft.setScreen(new QuestScreen()), left + 75, top + HEIGHT - 24, 62));
        addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.stats"), b -> minecraft.setScreen(new StatsScreen()), left + 139, top + HEIGHT - 24, 62));
        addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.bosses"), b -> minecraft.setScreen(new EncyclopediaScreen()), left + WIDTH - 143, top + 6, 50));
        addRenderableWidget(Ui.button(Component.translatable("container.veilrealms.accessories"), b -> Keys.send(Action.ACCESSORIES, 0, ""), left + WIDTH - 91, top + 6, 80));
    }

    private int hintY() {
        return top + 148;
    }

    private MagicData data() {
        return Magic.get(minecraft.player);
    }

    private int spellX(int i) {
        return left + 13 + i % COLUMNS * CELL;
    }

    private int spellY(int i) {
        return top + 30 + i / COLUMNS * CELL;
    }

    private int slotX(int i) {
        return left + 37 + i * 40;
    }

    private int slotY() {
        return top + 112;
    }

    private static boolean over(int x, int y, double mouseX, double mouseY) {
        return mouseX >= x - 2 && mouseX < x + 18 && mouseY >= y - 2 && mouseY < y + 18;
    }

    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(gui, mouseX, mouseY, partialTick);
        Ui.panel(gui, left, top, WIDTH, HEIGHT);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.render(gui, mouseX, mouseY, partialTick);
        MagicData data = data();
        gui.drawString(font, title, left + 13, top + 11, Ui.GOLD);
        gui.fill(left + 21 + data.loadout() * 64, top + 103, left + 63 + data.loadout() * 64, top + 104, Ui.GOLD);
        Ui.inset(gui, left + 9, top + 107, WIDTH - 18, 38);

        Spell hovered = null;
        Spell[] all = Spell.values();
        for (int i = 0; i < all.length; i++) {
            boolean known = data.known().contains(all[i]), over = over(spellX(i), spellY(i), mouseX, mouseY);
            icon(gui, all[i], spellX(i), spellY(i), all[i] == held, over);
            if (!known) gui.fill(spellX(i), spellY(i), spellX(i) + 16, spellY(i) + 16, 0xC80D0A1E);
            else MasteryScreen.pips(gui, Mastery.of(minecraft.player, all[i]), spellX(i) + 1, spellY(i) + 19);
            if (over) hovered = all[i];
        }
        for (int i = 0; i < MagicData.SLOTS; i++) {
            boolean over = over(slotX(i), slotY(), mouseX, mouseY);
            Spell spell = data.slots().get(i).orElse(null);
            icon(gui, spell, slotX(i), slotY(), false, over || held != null);
            gui.drawCenteredString(font, Keys.CAST[i].getTranslatedKeyMessage(), slotX(i) + 8, slotY() + 20, 0xC9D6F2);
            if (over && spell != null) hovered = spell;
        }
        Component hint = held == null ? Component.translatable("screen.veilrealms.hint") : Component.translatable("screen.veilrealms.hint_place", held.displayName());
        int y = hintY();
        for (var line : font.split(hint, WIDTH - 22)) {
            gui.drawString(font, line, left + 11, y, 0x9A93BE);
            y += 10;
        }
        if (hovered != null) gui.renderComponentTooltip(font, describe(hovered, data), mouseX, mouseY);
    }

    private static void icon(GuiGraphics gui, @Nullable Spell spell, int x, int y, boolean on, boolean over) {
        Ui.slot(gui, x, y, on, over);
        if (spell != null) gui.blit(spell.icon(), x, y, 0, 0, 16, 16, 16, 16);
    }

    private List<Component> describe(Spell spell, MagicData data) {
        List<Component> lines = new ArrayList<>(List.of(spell.displayName(), spell.description(),
                Component.translatable("screen.veilrealms.cost", Magic.cost(minecraft.player, spell), String.format("%.1f", Mastery.cooldown(minecraft.player, spell) / 20.0F)).withStyle(ChatFormatting.BLUE)));
        Mastery rank = Mastery.of(minecraft.player, spell);
        if (data.known().contains(spell)) lines.add(rank.displayName());
        if (rank.atLeast(Mastery.MASTER)) lines.add(spell.form(Mastery.MASTER).withStyle(ChatFormatting.GRAY));
        if (rank == Mastery.SUPREME) lines.add(spell.form(Mastery.SUPREME).withStyle(ChatFormatting.GRAY));
        if (!data.known().contains(spell)) lines.add(Component.translatable("screen.veilrealms.unknown").withStyle(ChatFormatting.RED));
        return lines;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        MagicData data = data();
        Spell[] all = Spell.values();
        for (int i = 0; i < all.length; i++) {
            if (!over(spellX(i), spellY(i), mouseX, mouseY)) continue;
            held = data.known().contains(all[i]) && held != all[i] ? all[i] : null;
            return true;
        }
        for (int i = 0; i < MagicData.SLOTS; i++) {
            if (!over(slotX(i), slotY(), mouseX, mouseY)) continue;
            Optional<Spell> there = data.slots().get(i);
            if (button == 1) Keys.send(Action.ASSIGN, i, "");
            else if (held != null) Keys.send(Action.ASSIGN, i, held.getSerializedName());
            // nothing picked up yet: take the spell from the slot, to move it to another one
            held = button == 1 || held != null ? null : there.orElse(null);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (Keys.SPELLBOOK.matches(key, scan)) {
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
