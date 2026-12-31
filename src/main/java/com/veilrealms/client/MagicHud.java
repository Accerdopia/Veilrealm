package com.veilrealms.client;

import com.veilrealms.magic.Magic;
import com.veilrealms.magic.MagicData;
import com.veilrealms.magic.Mastery;
import com.veilrealms.magic.Spell;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** The active loadout with its keys and cooldowns, and the mana bar. Shown while a staff is held. */
final class MagicHud {
    private static final int STEP = 22, WIDTH = MagicData.SLOTS * STEP - 2;

    static void render(GuiGraphics gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator() || !Magic.holdsStaff(player)) return;

        MagicData data = Magic.get(player);
        // right of the hotbar, or above its right end when the window is too narrow
        boolean fits = gui.guiWidth() / 2 + 100 + WIDTH + 4 < gui.guiWidth();
        int x = fits ? gui.guiWidth() / 2 + 102 : gui.guiWidth() - WIDTH - 4, y = gui.guiHeight() - (fits ? 20 : 70);
        for (int i = 0; i < MagicData.SLOTS; i++) slot(gui, mc.font, player, data, i, x + 1 + i * STEP, y);

        float max = Magic.maxMana(player);
        int by = y - 17;
        boolean enough = data.selected().map(s -> data.mana() >= Magic.cost(player, s)).orElse(true);
        Ui.bar(gui, x - 1, by, WIDTH + 2, data.mana() / max, enough ? 0x8F7BFF : 0xFF5A6E);
        // how much the chosen spell will take
        int cost = data.selected().map(s -> Magic.cost(player, s)).orElse(0), left = x + 1 + Math.round((WIDTH - 2) * Mth.clamp((data.mana() - cost) / max, 0, 1));
        if (enough && cost > 0) gui.fill(left, by + 2, left + 1, by + 7, 0xC0FFFFFF);
        gui.drawString(mc.font, (int) data.mana() + "/" + (int) max, x, by - 10, enough ? 0xDCE8FF : 0xFF7070);
        // the loadouts: three lights, the active one is gold
        for (int i = 0; i < MagicData.LOADOUTS; i++) {
            int dx = x + WIDTH - 3 - (MagicData.LOADOUTS - 1 - i) * 8, color = i == data.loadout() ? Ui.GOLD : 0xFF5A4A8C;
            for (int k = -2; k <= 2; k++) gui.fill(dx + k, by - 6 - (2 - Math.abs(k)), dx + k + 1, by - 3 - Math.abs(k), color);
        }
    }

    private static void slot(GuiGraphics gui, Font font, LocalPlayer player, MagicData data, int index, int x, int y) {
        boolean chosen = index == data.slot();
        Spell spell = data.slots().get(index).orElse(null);
        if (chosen) { // a glow in the colour of the spell
            int glow = spell == null ? 0xF2D675 : spell.color, light = 70 + (int) (30 * Mth.sin(net.minecraft.Util.getMillis() / 350F));
            for (int k = 1; k <= 3; k++) gui.fill(x - 2 - k, y - 2 - k, x + 18 + k, y + 18 + k, light / k / 2 << 24 | glow);
        }
        Ui.slot(gui, x, y, chosen, false);
        if (spell != null) {
            gui.blit(spell.icon(), x, y, 0, 0, 16, 16, 16, 16);
            if (data.mana() < Magic.cost(player, spell)) gui.fill(x, y, x + 16, y + 16, 0x90501020);
            MasteryScreen.pips(gui, Mastery.of(player, spell), x + 1, y - 5);
            int left = data.cooldown(spell, player.level().getGameTime());
            if (left > 0) {
                int edge = y + 16 - Mth.ceil(16F * left / Math.max(left, Mastery.cooldown(player, spell)));
                gui.fill(x, edge, x + 16, y + 16, 0xC00A0718);
                gui.fill(x, edge, x + 16, edge + 1, 0xFF000000 | spell.color);
            }
            if (left >= 20) {
                gui.pose().pushPose();
                gui.pose().translate(0, 0, 210);
                gui.drawCenteredString(font, String.valueOf(Mth.ceil(left / 20F)), x + 8, y + 4, 0xFFFFFF);
                gui.pose().popPose();
                return; // the key would only be in the way
            }
        }
        String key = Keys.CAST[index].getTranslatedKeyMessage().getString();
        if (key.length() > 2) key = key.substring(0, 2);
        gui.pose().pushPose();
        gui.pose().translate(0, 0, 200);
        gui.drawString(font, key, x + 17 - font.width(key), y + 9, chosen ? 0xFFE9A8 : 0xFFFFFF);
        gui.pose().popPose();
    }
    private MagicHud() {}
}
