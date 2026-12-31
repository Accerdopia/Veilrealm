package com.veilrealms.item;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.block.VeilPortalBlock;
import com.veilrealms.realm.Realm;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Lights the realm's portal on a 2x2 water pool. Inside the realm it points to the nearest dungeon. */
public class RealmKeyItem extends Item {
    private static final int SEARCH_RADIUS_CHUNKS = 100;
    private final Realm realm;

    public RealmKeyItem(Realm realm, Properties properties) {
        super(properties);
        this.realm = realm;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);

        boolean inRealm = level.dimension() == realm.dimension;
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        boolean overWater = hit.getType() == HitResult.Type.BLOCK && !level.getFluidState(hit.getBlockPos()).isEmpty();

        if (overWater && (inRealm || level.dimension() == Level.OVERWORLD) && VeilPortalBlock.light(server, hit.getBlockPos(), realm)) {
            BlockPos p = hit.getBlockPos();
            level.playSound(null, p, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.7F, 1.6F);
            server.sendParticles(ModParticles.HOLY.get(), p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 60, 1, 0.5, 1, 0.08);
        } else if (inRealm) {
            pointToDungeon(server, player);
            player.getCooldowns().addCooldown(this, 100);
        } else {
            player.displayClientMessage(Component.translatable("message.veilrealms.need_pool"), true);
        }
        return InteractionResultHolder.success(stack);
    }

    private void pointToDungeon(ServerLevel level, Player player) {
        List<Realm.Boss> goals = realm.goals(player);
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var wanted = HolderSet.direct(goals.stream().map(b -> structures.getHolderOrThrow(b.structure())).toList());
        point(level, player, wanted);
    }

    /** A line of light and a distance to the nearest of these structures. */
    public static void point(ServerLevel level, Player player, HolderSet<net.minecraft.world.level.levelgen.structure.Structure> wanted) {
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, wanted, player.blockPosition(), SEARCH_RADIUS_CHUNKS, false);
        BlockPos target = found == null ? null : found.getFirst();
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.veilrealms.no_dungeon"), true);
            return;
        }
        Vec3 flat = new Vec3(target.getX() + 0.5 - player.getX(), 0, target.getZ() + 0.5 - player.getZ());
        Vec3 dir = flat.normalize();
        for (int i = 2; i < 24; i++) {
            level.sendParticles(ModParticles.HOLY.get(), player.getX() + dir.x * i * 0.6, player.getEyeY() - 0.2, player.getZ() + dir.z * i * 0.6, 1, 0, 0, 0, 0);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(Component.translatable("message.veilrealms.dungeon_distance",
                Component.translatable("structure.veilrealms." + found.getSecond().unwrapKey().orElseThrow().location().getPath()), (int) flat.length()), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.realm_key.tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.veilrealms.realm_key.tip2").withStyle(ChatFormatting.GRAY));
    }
}