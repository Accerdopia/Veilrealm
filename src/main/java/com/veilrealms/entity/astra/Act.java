package com.veilrealms.entity.astra;

import net.minecraft.server.level.ServerLevel;

/** Something a celestial being does that takes a while. Several of them can go on at the same time. */
abstract class Act {
    /** 0 in the first tick. */
    int age;

    /** Every tick. False ends it. */
    abstract boolean tick(ServerLevel level);

    /** It is over, or was broken off: take away what belongs to it. */
    void stop(ServerLevel level) {}
}