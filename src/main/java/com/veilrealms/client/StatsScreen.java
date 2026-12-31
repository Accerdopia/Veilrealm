package com.veilrealms.client;

import com.veilrealms.item.RelicArmor;
import com.veilrealms.item.SetArmorItem;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.SetBonuses;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Everything a player is worth at this moment: gear, numbers and the powers of what they wear. Pointing at a line explains it. */
class StatsScreen extends Screen {
    private static final int WIDTH = 346, HEIGHT = 204, LEFT = 97, WIDE = 118, SECOND = 220, LINE = 11;
    private static final EquipmentSlot[] GEAR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private int left, top;

    StatsScreen() {
        super(Component.translatable("screen.veilrealms.stats"));
    }

    /** One line. Raised: gear or an effect makes it better than what everybody has. */
    private record Row(Stat stat, String value, boolean raised, Component more) {}

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
    }

    // ---------------------------------------------------------------- the numbers
    private Row plain(Stat stat) {
        var a = minecraft.player.getAttribute(stat.attribute);
        return a == null ? new Row(stat, "-", false, null) : new Row(stat, stat.show(a.getValue()), a.getValue() > a.getBaseValue() + 1.0E-6, from(stat, a.getBaseValue(), a.getValue()));
    }

    /** What everybody has, and what gear and effects add to it. */
    private static Component from(Stat stat, double base, double now) {
        if (Math.abs(now - base) < 1.0E-6) return Component.translatable("screen.veilrealms.stats.base", stat.show(base));
        return Component.translatable("screen.veilrealms.stats.gear", stat.show(base), (now > base ? "+" : "-") + stat.show(Math.abs(now - base)));
    }

    private List<Row> defense() {
        Player p = minecraft.player;
        Row health = plain(Stat.HEALTH), armor = plain(Stat.ARMOR);
        // how much a blow of 10 loses, by the rule of the game
        double points = p.getAttributeValue(Stat.ARMOR.attribute), tough = p.getAttributeValue(Stat.TOUGHNESS.attribute), held = Mth.clamp(points - 10 / (2 + tough / 4), points * 0.2, 20) / 25;
        return List.of(new Row(Stat.HEALTH, Mth.ceil(p.getHealth()) + "/" + health.value, health.raised, health.more),
                new Row(Stat.ARMOR, armor.value, armor.raised, Component.translatable("screen.veilrealms.stats.blocks", Math.round(held * 100))),
                plain(Stat.TOUGHNESS), plain(Stat.KNOCKBACK), plain(Stat.PROTECTION));
    }

    private List<Row> attack() {
        Player p = minecraft.player;
        double second = p.getAttributeValue(Stat.DAMAGE.attribute) * p.getAttributeValue(Stat.ATTACK_SPEED.attribute);
        Row speed = plain(Stat.ATTACK_SPEED); // every weapon is slower than a bare hand, so there is no better or worse
        return List.of(plain(Stat.DAMAGE), new Row(Stat.ATTACK_SPEED, speed.value, false, null), new Row(Stat.DPS, Stat.DPS.show(second), second > 4.01, null), plain(Stat.REACH));
    }

    private List<Row> magic() {
        Player p = minecraft.player;
        Row mana = plain(Stat.MANA);
        double base = p.getAttributeBaseValue(Stat.REGEN.attribute), regen = p.getAttributeValue(Stat.REGEN.attribute) + SetBonuses.extraRegen(p);
        float cost = SetBonuses.costFactor(p);
        return List.of(new Row(Stat.MANA, (int) Magic.get(p).mana() + "/" + mana.value, mana.raised, mana.more),
                new Row(Stat.REGEN, Stat.REGEN.show(regen), regen > base, from(Stat.REGEN, base, regen)), plain(Stat.POWER), new Row(Stat.COST, Stat.COST.show(cost), cost < 1, null));
    }

    private List<Row> movement() {
        return List.of(plain(Stat.SPEED), plain(Stat.JUMP), plain(Stat.FALL));
    }

    // ---------------------------------------------------------------- drawing
    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(gui, mouseX, mouseY, partialTick);
        Ui.panel(gui, left, top, WIDTH, HEIGHT);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.render(gui, mouseX, mouseY, partialTick);
        Player player = minecraft.player;
        Ui.title(gui, title, left + 12, top + 10, left + WIDTH - 12);
        Ui.inset(gui, left + 10, top + 24, 82, 112);
        InventoryScreen.renderEntityInInventoryFollowsMouse(gui, left + 12, top + 26, left + 90, top + 134, 44, 0.0625F, mouseX, mouseY, player);

        ItemStack pointed = ItemStack.EMPTY;
        for (int i = 0; i < GEAR.length; i++) {
            int x = left + (i < 4 ? 13 + i * 20 : 33 + (i - 4) * 20), y = top + (i < 4 ? 143 : 167);
            ItemStack stack = player.getItemBySlot(GEAR[i]);
            boolean over = over(x - 2, y - 2, 20, 20, mouseX, mouseY);
            Ui.slot(gui, x, y, false, over);
            gui.renderItem(stack, x, y);
            gui.renderItemDecorations(font, stack, x, y);
            if (over) pointed = stack;
        }

        List<Component> explain = new ArrayList<>();
        int y = block(gui, "defense", defense(), left + LEFT, top + 26, mouseX, mouseY, explain);
        block(gui, "attack", attack(), left + LEFT, y + 5, mouseX, mouseY, explain);
        y = block(gui, "magic", magic(), left + SECOND, top + 26, mouseX, mouseY, explain);
        block(gui, "movement", movement(), left + SECOND, y + 5, mouseX, mouseY, explain);
        powers(gui, mouseX, mouseY, explain);

        if (!pointed.isEmpty()) gui.renderTooltip(font, pointed, mouseX, mouseY);
        else if (!explain.isEmpty()) gui.renderComponentTooltip(font, explain, mouseX, mouseY);
    }

    private int block(GuiGraphics gui, String name, List<Row> rows, int x, int y, int mouseX, int mouseY, List<Component> explain) {
        gui.drawString(font, Component.translatable("screen.veilrealms.stats." + name), x, y, Ui.GOLD);
        gui.fill(x, y + 10, x + WIDE, y + 11, 0xFF3B3166);
        y += 14;
        for (Row row : rows) {
            boolean over = over(x - 2, y - 2, WIDE + 4, LINE, mouseX, mouseY);
            if (over) gui.fill(x - 2, y - 2, x + WIDE + 2, y + LINE - 2, 0xFF2E2656);
            gui.drawString(font, row.stat.icon(), x, y, 0xFFFFFFFF);
            gui.drawString(font, row.stat.label(), x + 11, y, 0xFF000000 | ArmorTooltip.SOFT);
            gui.drawString(font, row.value, x + WIDE - font.width(row.value), y, row.raised ? 0xFF9BE86A : 0xFF000000 | ArmorTooltip.TEXT);
            if (over) {
                explain.add(row.stat.label().withColor(Ui.GOLD & 0xFFFFFF));
                for (var line : font.getSplitter().splitLines(row.stat.about(), 190, net.minecraft.network.chat.Style.EMPTY)) explain.add(Component.literal(line.getString()).withColor(ArmorTooltip.TEXT));
                if (row.more != null) explain.add(row.more.copy().withColor(ArmorTooltip.SOFT));
            }
            y += LINE;
        }
        return y;
    }

    /** The sets and trophies that are worn. A set that is not complete yet stays dark. */
    private void powers(GuiGraphics gui, int mouseX, int mouseY, List<Component> explain) {
        Player player = minecraft.player;
        int x = left + LEFT - 2, y = top + 163, n = 0;
        Ui.inset(gui, x, y, WIDTH - LEFT - 8, 32);
        List<String> seen = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            ItemStack stack = player.getItemBySlot(GEAR[i]);
            if (!ArmorTooltip.isOurs(stack)) continue;
            int color = ArmorTooltip.color(stack);
            List<Component> lines;
            Component name;
            if (stack.getItem() instanceof SetArmorItem set) {
                if (seen.contains(set.set())) continue;
                seen.add(set.set());
                lines = ArmorTooltip.set(set, player, color);
                boolean full = SetArmorItem.full(player, set.getMaterial());
                name = Component.translatable("set.veilrealms." + set.set()).withColor(full ? color : ArmorTooltip.DIM);
                if (!full) color = ArmorTooltip.DIM;
            } else if (stack.getItem() instanceof RelicArmor) {
                lines = ArmorTooltip.gift(stack, color);
                name = Component.translatable(stack.getDescriptionId() + ".gift").withColor(color);
            } else continue;
            int px = x + 7 + n % 2 * 118, py = y + 6 + n / 2 * 12;
            gui.drawString(font, Stat.icon(Stat.STAR, color), px, py, 0xFFFFFFFF);
            gui.drawString(font, name, px + 11, py, 0xFFFFFFFF);
            if (over(px - 2, py - 2, 112, 12, mouseX, mouseY)) explain.addAll(lines);
            n++;
        }
        if (n == 0) gui.drawString(font, Component.translatable("screen.veilrealms.stats.none"), x + 7, y + 12, 0xFF000000 | ArmorTooltip.DIM);
    }

    private static boolean over(int x, int y, int w, int h, int mouseX, int mouseY) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (Keys.STATS.matches(key, scan)) {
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
