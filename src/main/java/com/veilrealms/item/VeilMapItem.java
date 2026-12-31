package com.veilrealms.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.Veilrealms;
import com.veilrealms.map.MapMarks;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Use it to show the land around in the corner of the screen, or to hide it. Sneak to look closer or further. It works from anywhere in the inventory. */
public class VeilMapItem extends Item {
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Veilrealms.MODID);

    /** Zoom 0, 1, 2: a point of the map is 1, 2 or 4 blocks wide. */
    public record View(boolean open, int zoom) {
        public static final int ZOOMS = 3;
        public static final View CLOSED = new View(false, 1);
        static final Codec<View> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.BOOL.fieldOf("open").forGetter(View::open), Codec.intRange(0, ZOOMS - 1).fieldOf("zoom").forGetter(View::zoom)).apply(i, View::new));
        static final StreamCodec<ByteBuf, View> STREAM = StreamCodec.composite(ByteBufCodecs.BOOL, View::open, ByteBufCodecs.VAR_INT, View::zoom, View::new);
    }

    public static final Supplier<DataComponentType<View>> VIEW = COMPONENTS.registerComponentType("map_view", b -> b.persistent(View.CODEC).networkSynchronized(View.STREAM));

    public VeilMapItem(Properties properties) {
        super(properties);
    }

    /** What the first open map this player carries shows. */
    public static View shown(Player player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof VeilMapItem && view(stack).open) return view(stack);
        }
        return View.CLOSED;
    }

    public static boolean carries(Player player) {
        return player.getInventory().contains(s -> s.getItem() instanceof VeilMapItem);
    }

    public static View view(ItemStack stack) {
        return stack.getOrDefault(VIEW.get(), View.CLOSED);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        View old = view(stack), now = !old.open ? new View(true, old.zoom) : player.isShiftKeyDown() ? new View(true, (old.zoom + 1) % View.ZOOMS) : new View(false, old.zoom);
        if (player instanceof ServerPlayer server) {
            // a second open map in the bag would keep the picture on the screen
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack other = player.getInventory().getItem(i);
                if (other != stack && other.getItem() instanceof VeilMapItem && view(other).open) other.set(VIEW.get(), new View(false, view(other).zoom));
            }
            stack.set(VIEW.get(), now);
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, now.open ? 1.1F : 0.85F);
            if (now.open) MapMarks.send(server);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean slotChanged) {
        return slotChanged || !now.is(old.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.veil_map.tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.veilrealms.veil_map.tip2").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.veilrealms.veil_map.tip3", Component.keybind("key.veilrealms.map")).withStyle(ChatFormatting.GRAY));
        if (view(stack).open) lines.add(Component.translatable("item.veilrealms.veil_map.open").withStyle(ChatFormatting.GREEN));
    }
}
