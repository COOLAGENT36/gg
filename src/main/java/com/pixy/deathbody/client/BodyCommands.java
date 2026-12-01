package com.pixy.deathbody.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.pixy.deathbody.core.BodyConfig;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.text.Text;

import java.util.function.BiConsumer;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** The client-side /pixybody command. */
final class BodyCommands {
    private BodyCommands() {
    }

    static void register(CommandDispatcher<FabricClientCommandSource> dispatcher, BodyManager manager) {
        dispatcher.register(literal("pixybody")
                .then(literal("status").executes(context -> {
                    BodyConfig c = manager.config();
                    return say(context.getSource(), "bodies=" + manager.store().size()
                            + " enabled=" + c.spawnBodies + " parts=" + c.separateParts
                            + " persist=" + c.persistBodies + " lifetime=" + c.bodyLifetimeSeconds + "s"
                            + " max=" + c.maxBodies);
                }))
                .then(toggle("enabled", manager, (c, value) -> c.spawnBodies = value))
                .then(toggle("parts", manager, (c, value) -> c.separateParts = value))
                .then(toggle("persist", manager, (c, value) -> c.persistBodies = value))
                .then(toggle("shadows", manager, (c, value) -> c.shadows = value))
                .then(number("lifetime", manager, (c, value) -> c.bodyLifetimeSeconds = value))
                .then(number("max", manager, (c, value) -> c.maxBodies = value))
                .then(literal("reload").executes(context -> {
                    manager.reloadConfig();
                    return say(context.getSource(), "config reloaded");
                }))
                .then(literal("clear").executes(context -> {
                    int removed = manager.store().removeIf(body -> true);
                    manager.save();
                    return say(context.getSource(), "removed " + removed + " bodies");
                }))
                .then(literal("test").executes(context -> {
                    // spawns a body of yourself without dying, for lining up camera shots
                    var client = context.getSource().getClient();
                    var player = context.getSource().getPlayer();
                    boolean made = manager.record(client, new BodyManager.Death(
                            player.getUuid(), player.getGameProfile(),
                            player.getX(), player.getY(), player.getZ(), player.bodyYaw,
                            client.world.getRegistryKey().getValue().toString()));
                    return say(context.getSource(), made ? "test body placed"
                            : "no body placed (disabled, or one was just placed)");
                })));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> toggle(
            String name, BodyManager manager, BiConsumer<BodyConfig, Boolean> setter) {
        return literal(name).then(argument("value", BoolArgumentType.bool()).executes(context -> {
            boolean value = BoolArgumentType.getBool(context, "value");
            setter.accept(manager.config(), value);
            manager.saveConfig();
            return say(context.getSource(), name + " = " + value);
        }));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> number(
            String name, BodyManager manager, BiConsumer<BodyConfig, Integer> setter) {
        return literal(name).then(argument("value", IntegerArgumentType.integer(0)).executes(context -> {
            int value = IntegerArgumentType.getInteger(context, "value");
            setter.accept(manager.config(), value);
            manager.saveConfig();
            return say(context.getSource(), name + " = " + value);
        }));
    }

    private static int say(FabricClientCommandSource source, String message) {
        source.sendFeedback(Text.literal("[PIXY Death Body] " + message));
        return 1;
    }
}
