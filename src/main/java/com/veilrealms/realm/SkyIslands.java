package com.veilrealms.realm;

import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The rules of the Sky Islands: vents that lift, a wind that brings back whoever falls, and lightning in the Stormreach. */
@EventBusSubscriber(modid = Veilrealms.MODID)
public final class SkyIslands {
    /** How many blocks above a vent its wind still carries a player. */
    public static final int LIFT = 26;
    /** Below this height the clouds end every fall. */
    public static final int CLOUD_SEA = 14;
    public static final float FALL_DAMAGE = 8;
    private static final double RISE = 0.6;
    private static final int LAND_STEP = 8, LAND_RADIUS = 280;
    private static final String SAFE = "veilrealms.safe_ground";

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        lift(player);
        if (!(player instanceof ServerPlayer faller) || faller.level().dimension() != Realm.SKY.dimension || faller.isSpectator() || !faller.isAlive()) return;
        ServerLevel level = faller.serverLevel();
        if (faller.onGround() && faller.tickCount % 5 == 0 && isSafe(level, faller.getOnPos())) faller.getPersistentData().putLong(SAFE, faller.getOnPos().asLong());
        if (faller.getY() < CLOUD_SEA && !faller.getAbilities().flying) rescue(level, faller);
        if (faller.tickCount % 20 == 0 && level.random.nextInt(9) == 0 && level.getBiome(faller.blockPosition()).is(Veilrealms.id("stormreach"))) lightning(level, faller);
    }

    /** Runs on both sides: the client moves the player, the server forgets the fall. Sneaking lets you down gently. */
    public static void lift(Player player) {
        if (player.isSpectator() || player.isPassenger() || player.isFallFlying() || player.getAbilities().flying) return;
        Level level = player.level();
        BlockPos.MutableBlockPos p = player.blockPosition().mutable();
        for (int i = 0; i <= LIFT + 2; i++) {
            BlockState state = level.getBlockState(p);
            if (state.is(ModBlocks.GALE_VENT)) {
                // the top moves up and down, or a server would take a hovering player for a cheater
                double top = p.getY() + LIFT + 1.2 * Math.sin(level.getGameTime() * Math.PI / 20);
                double wanted = player.isShiftKeyDown() ? -0.25 : Mth.clamp((top - player.getY()) * 0.3, -0.3, RISE);
                Vec3 speed = player.getDeltaMovement();
                player.setDeltaMovement(speed.x, speed.y + Mth.clamp(wanted - speed.y, -0.1, 0.2), speed.z);
                player.resetFallDistance();
                return;
            }
            if (!state.getCollisionShape(level, p).isEmpty()) return;
            p.move(0, -1, 0);
        }
    }

    private static boolean isSafe(ServerLevel level, BlockPos ground) {
        for (int y = 1; y <= 2; y++) if (!level.getBlockState(ground.above(y)).getCollisionShape(level, ground.above(y)).isEmpty()) return false;
        return !level.getBlockState(ground).is(ModBlocks.GALE_VENT) && level.getBlockState(ground).isCollisionShapeFullBlock(level, ground);
    }

    /** Back to the last safe ground. The damage comes after the journey, so that whoever dies of it finds their things there. */
    public static void rescue(ServerLevel level, ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        BlockPos ground = data.contains(SAFE) ? BlockPos.of(data.getLong(SAFE)) : null;
        if (ground == null || !isSafe(level, ground)) ground = nearestLand(level, player.blockPosition());
        if (ground == null) return;
        player.teleportTo(level, ground.getX() + 0.5, ground.getY() + 1, ground.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.resetFallDistance();
        player.invulnerableTime = 0;
        player.hurt(level.damageSources().fall(), FALL_DAMAGE);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 1, player.getZ(), 50, 0.6, 0.8, 0.6, 0.1);
        level.playSound(null, ground, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
        player.displayClientMessage(Component.translatable("message.veilrealms.wind_rescue"), true);
    }

    /** Top block of the nearest spot of land wide enough to stand on, without loading the chunks in between; null if there is none. */
    @Nullable
    public static BlockPos nearestLand(ServerLevel level, BlockPos around) {
        for (int ring = 0; ring <= LAND_RADIUS; ring += LAND_STEP) for (int x = -ring; x <= ring; x += LAND_STEP) for (int z = -ring; z <= ring; z += LAND_STEP) {
            if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
            BlockPos p = around.offset(x, 0, z);
            int y = landHeight(level, p.getX(), p.getZ());
            if (y < CLOUD_SEA) continue;
            boolean wide = true;
            for (int[] d : new int[][] {{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) wide &= Math.abs(landHeight(level, p.getX() + d[0], p.getZ() + d[1]) - y) <= 3;
            if (!wide) continue;
            level.getChunk(p);
            return p.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 1);
        }
        return null;
    }

    private static int landHeight(ServerLevel level, int x, int z) {
        var source = level.getChunkSource();
        return source.getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, source.randomState()) - 1;
    }

    /** Only light and thunder. */
    private static void lightning(ServerLevel level, ServerPlayer player) {
        double a = level.random.nextDouble() * 2 * Math.PI, far = 14 + level.random.nextDouble() * 30;
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition().offset((int) (Math.cos(a) * far), 0, (int) (Math.sin(a) * far)));
        var bolt = at.getY() < CLOUD_SEA ? null : EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(Vec3.atBottomCenterOf(at));
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    private SkyIslands() {}
}
