package com.veilrealms.mixin;

import java.util.function.BooleanSupplier;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Whoever left a world while new land was still being made could wait at "Saving world" for ever: the game kept asking whether a chunk
 * was finished and never took the time to finish it. Flying on a dragon makes a lot of new land. Here both get their turn.
 */
@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
    @Shadow
    private long nextTickTimeNanos;

    @ModifyArg(method = "stopServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerChunkCache;tick(Ljava/util/function/BooleanSupplier;Z)V"), index = 0, require = 0)
    private BooleanSupplier veilrealms$notForEver(BooleanSupplier always) {
        long end = Util.getNanos() + 10_000_000L;
        return () -> Util.getNanos() < end;
    }

    @Inject(method = "stopServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;waitUntilNextTick()V"), require = 0)
    private void veilrealms$timeToFinish(CallbackInfo info) {
        nextTickTimeNanos = Util.getNanos() + 5_000_000L;
    }
}