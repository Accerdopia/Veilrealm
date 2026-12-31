package com.veilrealms.accessory;

import com.veilrealms.Veilrealms;
import com.veilrealms.accessory.AccessoryItem.Kind;
import com.veilrealms.magic.Magic;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.items.ItemStackHandler;

/** What a player wears besides armour: stored on the player, dropped on death, applied as attribute modifiers. */
@EventBusSubscriber(modid = Veilrealms.MODID)
public final class Accessories {
    public static final List<Kind> SLOTS = List.of(Kind.AMULET, Kind.RING, Kind.RING, Kind.CHARM);

    private static final Supplier<AttachmentType<Worn>> WORN = Magic.ATTACHMENTS.register("accessories",
            () -> AttachmentType.serializable(holder -> new Worn(holder instanceof Player player ? player : null)).copyOnDeath().build());

    /** Loads this class, so that the attachment is registered in time. */
    public static void init() {}

    public static final class Worn extends ItemStackHandler {
        @Nullable
        private final Player owner;

        /** @param owner null for the copy that a client shows in its menu */
        Worn(@Nullable Player owner) {
            super(SLOTS.size());
            this.owner = owner;
        }

        /** The right kind of slot, and not a second one of the same item. */
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (!(stack.getItem() instanceof AccessoryItem item) || item.kind != SLOTS.get(slot)) return false;
            for (int i = 0; i < getSlots(); i++) if (i != slot && getStackInSlot(i).is(item)) return false;
            return true;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            if (owner instanceof ServerPlayer player) apply(player);
        }
    }

    public static Worn worn(Player player) {
        return player.getData(WORN);
    }

    /** Moves one item of the stack into a free slot. */
    static boolean equip(Player player, ItemStack stack) {
        Worn worn = worn(player);
        for (int i = 0; i < worn.getSlots(); i++) {
            if (worn.getStackInSlot(i).isEmpty() && worn.isItemValid(i, stack)) {
                worn.setStackInSlot(i, stack.split(1));
                return true;
            }
        }
        return false;
    }

    static ResourceLocation id(int slot) {
        return Veilrealms.id("accessory_" + slot);
    }

    /** Permanent modifiers, so that extra health is already there when the player's health is loaded. */
    private static void apply(ServerPlayer player) {
        Worn worn = worn(player);
        for (int i = 0; i < worn.getSlots(); i++) {
            ResourceLocation id = id(i);
            BuiltInRegistries.ATTRIBUTE.holders().forEach(a -> {
                var instance = player.getAttribute(a);
                if (instance != null) instance.removeModifier(id);
            });
            if (!(worn.getStackInSlot(i).getItem() instanceof AccessoryItem item)) continue;
            for (AccessoryItem.Bonus b : item.bonuses) {
                var instance = player.getAttribute(b.attribute());
                if (instance != null) instance.addOrReplacePermanentModifier(new AttributeModifier(id, b.amount(), b.operation()));
            }
        }
    }

    // ---------------------------------------------------------------- events
    @SubscribeEvent
    static void onDeath(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        Worn worn = worn(player);
        for (int i = 0; i < worn.getSlots(); i++) {
            ItemStack stack = worn.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            ItemEntity drop = new ItemEntity(player.level(), player.getX(), player.getEyeY() - 0.3, player.getZ(), stack.copy());
            drop.setPickUpDelay(40);
            event.getDrops().add(drop);
            worn.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) apply(player);
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) apply(player);
    }

    private Accessories() {}
}
