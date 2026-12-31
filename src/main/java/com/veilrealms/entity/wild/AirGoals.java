package com.veilrealms.entity.wild;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** How animals move through the air when nobody rides them. */
final class AirGoals {
    /** One tick of flying towards a place. Slows down on arrival. */
    static void steer(Beast beast, Vec3 to, double speed) {
        Vec3 way = to.subtract(beast.position());
        double far = way.length();
        if (far < 0.05) return;
        Vec3 want = way.scale(Math.min(speed, far * 0.2) / far), now = beast.getDeltaMovement().lerp(want, 0.15);
        beast.setDeltaMovement(now);
        if (now.horizontalDistanceSqr() < 4.0E-4) return;
        float yaw = (float) (Mth.atan2(now.z, now.x) * Mth.RAD_TO_DEG) - 90;
        beast.setYRot(Mth.approachDegrees(beast.getYRot(), yaw, 7));
        beast.yBodyRot = beast.getYRot();
        beast.setXRot((float) Mth.clamp(-now.y * 60, -30, 30));
    }

    static boolean clear(Beast beast, Vec3 to) {
        Vec3 from = beast.position().add(0, beast.getBbHeight() / 2, 0);
        return beast.level().clip(new ClipContext(from, to.add(0, beast.getBbHeight() / 2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, beast)).getType() == HitResult.Type.MISS;
    }

    /** Height of the ground below a place, or NaN above nothing. */
    static double ground(Beast beast, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable();
        for (int i = 0; i < 40; i++, p.move(0, -1, 0)) {
            if (p.getY() < beast.level().getMinBuildHeight()) return Double.NaN;
            var state = beast.level().getBlockState(p);
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(beast.level(), p).isEmpty()) return p.getY() + 1;
        }
        return Double.NaN;
    }

    /** Drifts from place to place at its own height. */
    static class Wander extends Goal {
        private final Beast beast;
        @Nullable
        private Vec3 to;
        private int left;

        Wander(Beast beast) {
            this.beast = beast;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !beast.isOrderedToSit() && !beast.isVehicle() && beast.getRandom().nextInt(reducedTickDelay(30)) == 0 && (to = place()) != null;
        }

        @Override
        public boolean canContinueToUse() {
            return left > 0 && to != null && !beast.isOrderedToSit() && !beast.isVehicle() && beast.position().distanceToSqr(to) > 2;
        }

        @Override
        public void start() {
            left = 160;
        }

        @Override
        public void tick() {
            left--;
            if (beast.horizontalCollision) left -= 8;
            steer(beast, to, beast.flightSpeed() * 0.45);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Nullable
        private Vec3 place() {
            var random = beast.getRandom();
            double reach = 8 + beast.getBbWidth() * 4;
            for (int i = 0; i < 6; i++) {
                double turn = random.nextDouble() * Math.PI * 2, far = reach * (0.5 + random.nextDouble());
                Vec3 at = beast.position().add(Math.cos(turn) * far, 0, Math.sin(turn) * far);
                double ground = ground(beast, at.add(0, 6, 0));
                if (Double.isNaN(ground)) {
                    if (i < 4) continue; // rather over land
                    at = new Vec3(at.x, Math.max(beast.level().getMinBuildHeight() + 60, beast.getY()), at.z);
                } else at = new Vec3(at.x, ground + beast.cruise() * (0.7 + random.nextDouble() * 0.7), at.z);
                if (clear(beast, at)) return at;
            }
            return null;
        }
    }

    /** Stays close to its owner, and catches up from far away. */
    static class Follow extends Goal {
        private final Beast beast;

        Follow(Beast beast) {
            this.beast = beast;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private double near() {
            return 5 + beast.getBbWidth() * 1.5;
        }

        @Override
        public boolean canUse() {
            return away() > near() + 3;
        }

        @Override
        public boolean canContinueToUse() {
            return away() > near();
        }

        private double away() {
            LivingEntity owner = beast.getOwner();
            return owner == null || beast.unableToMoveToOwner() || beast.isVehicle() ? 0 : beast.distanceTo(owner);
        }

        @Override
        public void tick() {
            LivingEntity owner = beast.getOwner();
            if (owner == null) return;
            Vec3 to = owner.position().add(0, Math.max(1.2, beast.cruise() * 0.6), 0);
            if (beast.distanceTo(owner) > 26) {
                for (int i = 0; i < 8; i++) {
                    double turn = beast.getRandom().nextDouble() * Math.PI * 2, far = near();
                    Vec3 at = to.add(Math.cos(turn) * far, 0, Math.sin(turn) * far);
                    if (!beast.level().noCollision(beast, beast.getDimensions(beast.getPose()).makeBoundingBox(at))) continue;
                    beast.moveTo(at.x, at.y, at.z, beast.getYRot(), 0);
                    beast.setDeltaMovement(Vec3.ZERO);
                    return;
                }
            }
            steer(beast, to, beast.flightSpeed());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    /** A wild dragon takes off, circles around the place it started from, and comes back to it. */
    static class Soar extends Goal {
        private final Drake drake;
        private Vec3 start = Vec3.ZERO;
        private double turn, high, wide;
        private int left;

        Soar(Drake drake) {
            this.drake = drake;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (drake.isVehicle() || drake.isExhausted() || drake.isTame()) return false;
            if (drake.isFlying()) return begin(); // loaded in mid-air
            return !drake.isBaby() && drake.onGround() && drake.getTarget() == null && drake.getRandom().nextInt(reducedTickDelay(500)) == 0 && begin();
        }

        private boolean begin() {
            start = drake.isFlying() && drake.nest() != null ? Vec3.atBottomCenterOf(drake.nest()) : drake.position();
            high = 0;
            for (int y = 6; y <= 18; y += 3) if (clear(drake, drake.position().add(0, y, 0))) high = y;
            wide = 9 + drake.getRandom().nextDouble() * 10;
            return high >= 6 || drake.isFlying();
        }

        @Override
        public void start() {
            left = 300 + drake.getRandom().nextInt(400);
            turn = drake.getRandom().nextDouble() * Math.PI * 2;
            drake.setFlying(true);
            drake.setDeltaMovement(drake.getDeltaMovement().add(0, 0.4, 0));
        }

        @Override
        public boolean canContinueToUse() {
            return drake.isFlying() && !drake.isVehicle() && !drake.isExhausted() && !drake.isTame() && left > -400;
        }

        @Override
        public void tick() {
            left--;
            if (left > 0 && drake.getTarget() == null) {
                turn += 0.32 / wide;
                if (drake.horizontalCollision || drake.verticalCollision) { // too narrow here
                    wide = Math.max(4, wide * 0.8);
                    turn += 0.5;
                }
                steer(drake, start.add(Math.cos(turn) * wide, high + Math.sin(turn * 3) * 2, Math.sin(turn) * wide), 0.42);
                return;
            }
            Vec3 above = new Vec3(start.x, drake.getY(), start.z);
            boolean over = drake.position().distanceToSqr(above) < 9;
            steer(drake, over ? start.add(0, -1, 0) : start.add(0, Math.min(5, high), 0), over ? 0.3 : 0.42);
            if (drake.onGround()) drake.setFlying(false);
        }

        @Override
        public void stop() {
            drake.setFlying(false);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    private AirGoals() {}
}
