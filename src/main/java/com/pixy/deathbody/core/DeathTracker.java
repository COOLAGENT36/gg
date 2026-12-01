package com.pixy.deathbody.core;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Turns "is this player dead right now?" polling into one event per death. */
public final class DeathTracker {
    private final Set<UUID> dead = new HashSet<>();

    /** @return true only on the first tick a player is seen dead. */
    public boolean update(UUID player, boolean isDead) {
        if (isDead) {
            return dead.add(player);
        }
        dead.remove(player);
        return false;
    }

    public void reset() {
        dead.clear();
    }
}
