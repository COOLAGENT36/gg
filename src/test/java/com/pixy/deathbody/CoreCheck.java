package com.pixy.deathbody;

import com.pixy.deathbody.core.BodyConfig;
import com.pixy.deathbody.core.BodyRecord;
import com.pixy.deathbody.core.BodyStore;
import com.pixy.deathbody.core.DeathPose;
import com.pixy.deathbody.core.DeathTracker;
import com.pixy.deathbody.core.PlayerMesh;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Standalone checks for the Minecraft-independent code. Run with: java -ea com.pixy.deathbody.CoreCheck */
public final class CoreCheck {
    private static int passed;

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
        passed++;
    }

    private static BodyRecord body(UUID id) {
        BodyRecord r = new BodyRecord();
        r.playerId = id.toString();
        r.playerName = "Tester";
        r.dimension = "minecraft:overworld";
        r.textureValue = "dGV4";
        return r;
    }

    public static void main(String[] args) throws Exception {
        DeathTracker tracker = new DeathTracker();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        check(!tracker.update(a, false), "alive is not a death");
        check(tracker.update(a, true), "first dead tick");
        check(!tracker.update(a, true), "no duplicate while dead");
        check(tracker.update(b, true), "players are independent");
        tracker.update(a, false);
        check(tracker.update(a, true), "dies again after respawn");

        BodyStore store = new BodyStore();
        check(store.add(body(a), 10), "add");
        check(!store.add(body(a), 10), "same death ignored");
        check(store.add(body(b), 10), "other player");
        for (int i = 0; i < 20; i++) {
            store.tick(0);
        }
        check(store.add(body(a), 2) && store.size() == 2, "max bodies trims oldest");

        Path dir = Files.createTempDirectory("pixy");
        Path file = dir.resolve("bodies.json");
        store.save(file);
        BodyStore loaded = new BodyStore();
        loaded.load(file);
        check(loaded.size() == 2 && "dGV4".equals(loaded.snapshot().get(0).textureValue), "round trip");
        for (int i = 0; i < 40; i++) {
            loaded.tick(2);
        }
        check(loaded.size() == 0, "lifetime expiry");
        Files.writeString(file, "{not json");
        loaded.load(file);
        check(loaded.size() == 0 && Files.exists(dir.resolve("bodies.json.broken")), "corrupt file backed up");

        Path cfg = dir.resolve("cfg.json");
        Files.writeString(cfg, "{\"maxBodies\": 99999, \"bodyLifetimeSeconds\": -4}");
        BodyConfig config = BodyConfig.load(cfg);
        check(config.maxBodies == 500 && config.bodyLifetimeSeconds == 0 && config.spawnBodies, "config clamped");

        for (boolean slim : new boolean[] {false, true}) {
            for (PlayerMesh.Box box : PlayerMesh.boxes(slim)) {
                for (PlayerMesh.Face face : box.faces()) {
                    for (float[] uv : face.uvs()) {
                        check(uv[0] >= 0 && uv[0] <= 1 && uv[1] >= 0 && uv[1] <= 1, "uv in range");
                    }
                }
            }
            for (boolean separate : new boolean[] {false, true}) {
                for (int step = 0; step <= 20; step++) {
                    float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
                    for (DeathPose.Quad q : DeathPose.pose(slim, separate, step / 20f)) {
                        for (float[] c : q.corners()) {
                            low = Math.min(low, c[1]);
                            high = Math.max(high, c[1]);
                        }
                    }
                    check(low > -0.01f, "never below ground: " + low);
                    if (step == 20) {
                        check(low < 0.2f, "not floating: " + low);
                        check(high < 12f, "lies flat: " + high);
                    }
                }
            }
        }
        System.out.println("All " + passed + " checks passed");
    }
}
