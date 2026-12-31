package com.veilrealms.item;

import com.veilrealms.entity.wild.DragonBreed;
import com.veilrealms.entity.wild.DragonEgg;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Put down, it begins to hatch, see {@link DragonEgg}. */
public class DragonEggItem extends Item {
    private final DragonBreed breed;

    public DragonEggItem(DragonBreed breed, Properties properties) {
        super(properties);
        this.breed = breed;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var at = new BlockPlaceContext(context).getClickedPos();
        Vec3 spot = Vec3.atBottomCenterOf(at);
        if (!context.getLevel().noCollision(new AABB(spot, spot).inflate(0.3, 0, 0.3).expandTowards(0, 0.8, 0))) return InteractionResult.FAIL;
        if (context.getLevel() instanceof ServerLevel level) {
            DragonEgg.lay(level, spot, breed).setOwner(context.getPlayer() == null ? null : context.getPlayer().getUUID());
            level.playSound(null, at, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.7F, 0.6F);
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.dragon_egg.tip").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.veilrealms.dragon_egg.likes", Component.translatable("egg.veilrealms." + breed.getSerializedName() + ".needs")).withStyle(ChatFormatting.GREEN));
    }
}