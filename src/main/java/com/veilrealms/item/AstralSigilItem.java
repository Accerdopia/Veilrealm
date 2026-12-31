package com.veilrealms.item;

import com.veilrealms.entity.astra.Celestial;
import com.veilrealms.entity.astra.Witch;
import com.veilrealms.registry.ModEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Until Astra has a realm of her own: calls the Four Witches, and after them comes Astra. While sneaking: all five at once. */
public class AstralSigilItem extends Item {
    private static final double SPACE = 64;

    public AstralSigilItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (!(context.getLevel() instanceof ServerLevel level) || player == null) return InteractionResult.SUCCESS;
        BlockPos at = context.getClickedPos().above();
        if (!level.getEntitiesOfClass(Celestial.class, new net.minecraft.world.phys.AABB(at).inflate(SPACE), Celestial::isAlive).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.veilrealms.coven.already").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        Vec3 middle = Vec3.atBottomCenterOf(at);
        Witch.call(level, middle);
        boolean all = player.isSecondaryUseActive();
        if (all) {
            var astra = ModEntities.ASTRA.get().create(level);
            if (astra != null) {
                astra.moveTo(middle.x, middle.y, middle.z, 0, 0);
                astra.beginAwakening(at);
                level.addFreshEntity(astra);
            }
        }
        level.playSound(null, at, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 3, 0.7F);
        player.displayClientMessage(Component.translatable(all ? "message.veilrealms.coven.all" : "message.veilrealms.coven.called").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.astral_sigil.tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.veilrealms.astral_sigil.tip2").withStyle(ChatFormatting.GRAY));
    }
}