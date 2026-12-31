package com.veilrealms.gametest;

import com.veilrealms.Veilrealms;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.Spell;
import java.io.File;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** For playing: with -Dveilrealms.play=5 the game opens a practice world with the player, well equipped, in front of that boss's altar. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
public final class PlayRun {
    private static final String BOSS = System.getProperty("veilrealms.play", "");
    private static boolean started, sent;
    private static volatile boolean ready;
    private static int after;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (BOSS.isEmpty() || after > 100) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            if (!(mc.screen instanceof TitleScreen title) || mc.getOverlay() != null) return;
            started = true;
            ScreenshotRun.createWorld(mc, title);
            return;
        }
        var server = mc.getSingleplayerServer();
        if (mc.player == null || mc.level == null || server == null) return;
        if (!sent) {
            sent = true;
            server.execute(() -> {
                var lair = ScreenshotRun.Lair.find(server, ScreenshotRun.boss(BOSS));
                BlockPos a = lair.altar(), at = lair.away(9);
                float yaw = (float) Math.toDegrees(Math.atan2(-(a.getX() - at.getX()), a.getZ() - at.getZ()));
                String in = "execute in " + lair.level().dimension().location() + " run ", pos = at.getX() + " " + at.getY() + " " + at.getZ();
                for (var p : server.getPlayerList().getPlayers()) for (Spell spell : Spell.values()) Magic.set(p, Magic.get(p).learn(spell).withMana(100));
                for (String c : List.of("gamerule sendCommandFeedback false", "gamerule keepInventory true", "gamemode survival @p",
                        in + "tp @p " + (at.getX() + 0.5) + " " + at.getY() + " " + (at.getZ() + 0.5) + " " + yaw + " 10", in + "spawnpoint @p " + pos,
                        "item replace entity @p armor.head with veilrealms:frostite_helmet", "item replace entity @p armor.chest with veilrealms:frostite_chestplate", "item replace entity @p armor.legs with veilrealms:frostite_leggings", "item replace entity @p armor.feet with veilrealms:frostite_boots",
                        "item replace entity @p hotbar.0 with veilrealms:hollow_blade", "item replace entity @p hotbar.1 with bow", "item replace entity @p hotbar.2 with golden_apple 16", "item replace entity @p hotbar.3 with cooked_beef 32",
                        "item replace entity @p hotbar.4 with veilrealms:moonsilver_block 8", "item replace entity @p hotbar.5 with veilrealms:veil_map[veilrealms:map_view={open:true,zoom:1}]", "item replace entity @p weapon.offhand with veilrealms:stormite_staff", "give @p arrow 128")) {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
                }
                ready = true;
            });
        }
        if (!ready || ++after != 100) return;
        File file = new File(mc.gameDirectory, "ready.png");
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(file);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private PlayRun() {}
}