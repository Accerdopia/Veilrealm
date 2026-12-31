package com.veilrealms.client;

/** Lets the picture runner open a page of the beast journal. */
public final class JournalPictures {
    public static void open(int world, int index) {
        net.minecraft.client.Minecraft.getInstance().setScreen(BeastJournalScreen.at(world, index));
    }

    private JournalPictures() {}
}
