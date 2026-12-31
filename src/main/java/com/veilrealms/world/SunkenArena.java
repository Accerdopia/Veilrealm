package com.veilrealms.world;

import java.util.function.DoubleFunction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Shapes for the great arenas of the Fungal Forest that lie lower than the land around them: tubes along curves, and eggs. */
abstract class SunkenArena {
    interface Skin {
        /** @param up,out where the block lies seen from the middle of the tube: -1 to 1 */
        Block at(int x, int y, int z, double up, double out);
    }

    protected final FungalLairPiece b;

    SunkenArena(FungalLairPiece piece) {
        this.b = piece;
    }

    /** A tube along a curve, thinner towards its end. Nothing of it goes below the floor. */
    protected final void path(DoubleFunction<Vec3> curve, double length, double thick, double thin, Skin skin) {
        int steps = (int) Math.ceil(length * 1.6);
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps, r = Mth.lerp(t, thick, thin);
            Vec3 p = curve.apply(t);
            int w = (int) Math.ceil(r);
            if (p.x + w < b.part.minX() || p.x - w > b.part.maxX() || p.z + w < b.part.minZ() || p.z - w > b.part.maxZ()) continue;
            int cx = Mth.floor(p.x), cy = Mth.floor(p.y), cz = Mth.floor(p.z);
            double far = Math.max(1, Math.hypot(p.x, p.z));
            b.paint(cx - w, cy - w, cz - w, cx + w + 1, cy + w + 1, cz + w + 1, (x, y, z) -> {
                double dx = x - p.x, dy = y - p.y, dz = z - p.z;
                return y > -1 && dx * dx + dy * dy + dz * dz < r * r + 0.3 ? skin.at(x, y, z, dy / r, (dx * p.x + dz * p.z) / far / r) : null;
            });
        }
    }

    protected final void tube(Vec3 from, Vec3 over, Vec3 to, double thick, double thin, Skin skin) {
        path(t -> from.scale((1 - t) * (1 - t)).add(over.scale(2 * t * (1 - t))).add(to.scale(t * t)), from.distanceTo(over) + over.distanceTo(to), thick, thin, skin);
    }

    protected final void limb(Vec3 from, Vec3 to, double thick, double thin, Skin skin) {
        tube(from, from.add(to).scale(0.5), to, thick, thin, skin);
    }

    protected final void egg(double cx, double cy, double cz, double rx, double ry, double rz, BuiltPiece.Paint paint) {
        b.paint(Mth.floor(cx - rx), Mth.floor(cy - ry), Mth.floor(cz - rz), Mth.ceil(cx + rx), Mth.ceil(cy + ry), Mth.ceil(cz + rz), (x, y, z) -> {
            double dx = (x - cx) / rx, dy = (y - cy) / ry, dz = (z - cz) / rz;
            return dx * dx + dy * dy + dz * dz < 1 ? paint.at(x, y, z) : null;
        });
    }

    protected static int[] at(double degrees, double radius) {
        double a = Math.toRadians(degrees);
        return new int[] {(int) Math.round(Math.cos(a) * radius), (int) Math.round(Math.sin(a) * radius)};
    }
}
