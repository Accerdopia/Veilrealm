package com.veilrealms.client;

import com.veilrealms.Veilrealms;
import com.veilrealms.item.RelicArmor;
import com.veilrealms.item.SetArmorItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.GatherSkippedAttributeTooltipsEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The description of this mod's armour, always in the same order: name and a line about it, its numbers, what it can do, where it
 * comes from. Enchantments and everything that other mods add follow below.
 */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class ArmorTooltip {
    static final int TEXT = 0xE6E9FF, SOFT = 0xA9A2CC, DIM = 0x7C7698, OFF = 0x4A4468;
    private static final EquipmentSlot[] BODY = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    static boolean isOurs(ItemStack stack) {
        return stack.getItem() instanceof SetArmorItem || stack.getItem() instanceof RelicArmor;
    }

    /** Every set and every trophy has a colour of its own: its name and its frame. */
    static int color(ItemStack stack) {
        String name = stack.getItem() instanceof SetArmorItem set ? set.set() : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return switch (name) {
            case "moonsilver" -> 0xBFD0FF;
            case "frostite" -> 0x6FD6FF;
            case "stormite" -> 0xFFE066;
            case "sporite" -> 0x9BE86A;
            case "arcane" -> 0xC79BFF;
            case "frostleap_boots" -> 0xA8ECFF;
            case "bloodfrost_leggings" -> 0xFF6478;
            case "dragonfire_chestplate" -> 0xFF9A4A;
            case "fallen_wings" -> 0xA878FF;
            case "pandeas_mask" -> 0xE8C8FF;
            default -> TEXT;
        };
    }

    // ---------------------------------------------------------------- the text
    /** Our own lines take the place of the plain list of attributes. */
    @SubscribeEvent
    static void onAttributes(GatherSkippedAttributeTooltipsEvent event) {
        if (isOurs(event.getStack())) event.setSkipAll(true);
    }

    /** First, so that the lines of other mods stay below ours. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        if (!isOurs(stack) || lines.isEmpty()) return;
        int color = color(stack);
        List<Component> rest = new ArrayList<>(lines.subList(1, lines.size())), out = new ArrayList<>();
        out.add(lines.get(0).copy().withColor(color));
        String id = stack.getItem() instanceof SetArmorItem set ? "set.veilrealms." + set.set() : stack.getDescriptionId();
        out.add(Component.translatable(id + ".lore").withStyle(s -> s.withColor(DIM).withItalic(true)));
        List<Component> numbers = numbers(stack, event.getFlags());
        if (!numbers.isEmpty()) {
            out.add(CommonComponents.EMPTY);
            out.addAll(numbers);
        }
        out.add(CommonComponents.EMPTY);
        if (stack.getItem() instanceof SetArmorItem set) out.addAll(set(set, event.getEntity(), color));
        else {
            out.addAll(gift(stack, color));
            out.add(CommonComponents.EMPTY);
            out.add(Component.empty().append(Stat.icon(Stat.SKULL, DIM)).append(Component.literal(" ")).append(Component.translatable(id + ".hint1").withColor(DIM)));
        }
        if (!rest.isEmpty() && !rest.get(0).getString().isEmpty()) out.add(CommonComponents.EMPTY);
        out.addAll(rest);
        lines.clear();
        lines.addAll(out);
    }


    private static List<Component> numbers(ItemStack stack, TooltipFlag flag) {
        List<Component> out = new ArrayList<>(), others = new ArrayList<>();
        if (!stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).showInTooltip()) return out;
        Map<Stat, Double> sum = new EnumMap<>(Stat.class);
        stack.forEachModifier(((ArmorItem) stack.getItem()).getEquipmentSlot(), (attribute, modifier) -> {
            Stat stat = Stat.of(attribute);
            if (stat != null && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) sum.merge(stat, modifier.amount(), Double::sum);
            else others.add(attribute.value().toComponent(modifier, flag));
        });
        MutableComponent first = Component.empty(); // the two numbers everybody compares stand side by side
        for (Stat stat : new Stat[] {Stat.ARMOR, Stat.TOUGHNESS}) {
            Double value = sum.remove(stat);
            if (value == null || value == 0) continue;
            if (!first.getSiblings().isEmpty()) first.append("   ");
            first.append(number(stat, value, false));
        }
        if (!first.getSiblings().isEmpty()) out.add(first);
        sum.forEach((stat, value) -> {
            if (value != 0) out.add(number(stat, value, true));
        });
        out.addAll(others);
        return out;
    }

    private static Component number(Stat stat, double value, boolean sign) {
        return Component.empty().append(stat.icon()).append(Component.literal(" " + (sign && value > 0 ? "+" : "") + stat.show(value) + " ").withColor(TEXT)).append(stat.label().withColor(SOFT));
    }

    /** The headline, a picture for each piece that lights up when it is worn, and what all four do together. */
    static List<Component> set(SetArmorItem armor, @javax.annotation.Nullable Player player, int color) {
        int worn = 0;
        MutableComponent pieces = Component.empty();
        for (int i = 0; i < BODY.length; i++) {
            boolean on = player != null && player.getItemBySlot(BODY[i]).getItem() instanceof SetArmorItem other && other.set().equals(armor.set());
            if (on) worn++;
            pieces.append(Stat.icon(Stat.HELMET + i, on ? color : OFF));
        }
        boolean full = worn == BODY.length;
        List<Component> out = new ArrayList<>();
        out.add(Component.empty().append(Component.translatable("set.veilrealms.full").withColor(full ? color : SOFT)).append(Component.literal(" " + worn + "/4  ").withColor(full ? color : DIM)).append(pieces));
        for (Component line : each("set.veilrealms." + armor.set() + ".")) out.add(Component.literal("  ").append(line).withColor(full ? TEXT : DIM));
        return out;
    }

    static List<Component> gift(ItemStack stack, int color) {
        List<Component> out = new ArrayList<>();
        out.add(Component.empty().append(Stat.icon(Stat.STAR, color)).append(Component.literal(" ")).append(Component.translatable(stack.getDescriptionId() + ".gift").withColor(color)));
        for (Component line : each(stack.getDescriptionId() + ".tip")) out.add(Component.literal("  ").append(line).withColor(TEXT));
        return out;
    }

    /** All texts with this name and a number behind it. */
    private static List<Component> each(String name) {
        List<Component> out = new ArrayList<>();
        for (int i = 1; I18n.exists(name + i); i++) out.add(Component.translatable(name + i));
        return out;
    }

    // ---------------------------------------------------------------- the frame
    @SubscribeEvent
    static void onColor(RenderTooltipEvent.Color event) {
        if (!isOurs(event.getItemStack())) return;
        int color = color(event.getItemStack());
        event.setBackground(0xF4100C22);
        event.setBorderStart(0xFF000000 | Ui.blend(color, 0x100C22, 0.15F));
        event.setBorderEnd(0xFF000000 | Ui.blend(color, 0x100C22, 0.7F));
    }

    private ArmorTooltip() {}
}
