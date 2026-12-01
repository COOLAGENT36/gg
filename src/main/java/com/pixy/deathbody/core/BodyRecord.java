package com.pixy.deathbody.core;

import java.util.UUID;

/** Everything needed to rebuild one body after a restart. */
public final class BodyRecord {
    public String playerId;
    public String playerName;
    /** Mojang "textures" profile property; null for default skins. */
    public String textureValue;
    public String textureSignature;
    public String dimension;
    /** Exact death position. */
    public double x;
    public double y;
    public double z;
    /** Height the body rests at (ground under the death position). */
    public double restY;
    public float yaw;
    public boolean separateParts;
    public long ageTicks;

    public UUID uuid() {
        return UUID.fromString(playerId);
    }

    public boolean isValid() {
        if (playerId == null || playerName == null || dimension == null) {
            return false;
        }
        try {
            UUID.fromString(playerId);
        } catch (IllegalArgumentException e) {
            return false;
        }
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z) && Double.isFinite(restY);
    }
}
