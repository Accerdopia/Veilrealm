package com.veilrealms.accessory;

import com.mojang.datafixers.util.Pair;
import com.veilrealms.Veilrealms;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Accessory slots on the left, the player's inventory below. */
public class AccessoryMenu extends AbstractContainerMenu {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Veilrealms.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<AccessoryMenu>> TYPE = MENUS.register("accessories", () -> new MenuType<>(AccessoryMenu::new, FeatureFlags.VANILLA_SET));

    private static final int COUNT = Accessories.SLOTS.size();

    /** Client side: the server fills the slots. */
    private AccessoryMenu(int id, Inventory inventory) {
        this(id, inventory, new Accessories.Worn(null));
    }

    private AccessoryMenu(int id, Inventory inventory, Accessories.Worn worn) {
        super(TYPE.get(), id);
        for (int i = 0; i < COUNT; i++) {
            ResourceLocation empty = Veilrealms.id("item/slot_" + Accessories.SLOTS.get(i).id);
            addSlot(new SlotItemHandler(worn, i, 62, 8 + i * 18) {
                @Override
                public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                    return Pair.of(InventoryMenu.BLOCK_ATLAS, empty);
                }
            });
        }
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
    }

    public static void open(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new AccessoryMenu(id, inventory, Accessories.worn(p)), Component.translatable("container.veilrealms.accessories")));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        boolean moved = index < COUNT ? moveItemStackTo(stack, COUNT, slots.size(), true) : moveItemStackTo(stack, 0, COUNT, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive();
    }
}
