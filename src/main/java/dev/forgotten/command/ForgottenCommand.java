package dev.forgotten.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.forgotten.brain.Action;
import dev.forgotten.brain.Phase;
import dev.forgotten.brain.PlayerProfile;
import dev.forgotten.director.HorrorDirector;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Locale;

/** Operator-only testing tools. */
public final class ForgottenCommand {
    private ForgottenCommand() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            var root = CommandManager.literal("forgotten")
                    .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK));
            root.then(CommandManager.literal("status").executes(ForgottenCommand::status));
            root.then(CommandManager.literal("reset").executes(c -> {
                ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
                HorrorDirector.dismiss(player.getUuid());
                PlayerProfile p = HorrorDirector.profile(player.getUuid());
                p.menace = 0;
                p.played = 0;
                p.nextEvent = 0;
                p.lastHunt = -100_000;
                return reply(c, "reset");
            }));
            var trigger = CommandManager.literal("trigger");
            for (Action action : Action.values()) {
                if (action == Action.NONE) continue;
                trigger.then(CommandManager.literal(action.name().toLowerCase(Locale.ROOT)).executes(c -> {
                    boolean ok = HorrorDirector.perform(c.getSource().getPlayerOrThrow(), action);
                    return reply(c, ok ? "ok" : "nothing suitable nearby");
                }));
            }
            root.then(trigger);
            dispatcher.register(root);
        });
    }

    private static int status(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
        PlayerProfile p = HorrorDirector.profile(c.getSource().getPlayerOrThrow().getUuid());
        return reply(c, String.format(Locale.ROOT, "menace=%.1f phase=%s played=%dmin next=%ds spotted=%d encounters=%d",
                p.menace, Phase.of(p.menace), p.played / 60, Math.max(0, p.nextEvent - p.played),
                p.timesSpotted, p.encounters));
    }

    private static int reply(CommandContext<ServerCommandSource> c, String text) {
        c.getSource().sendFeedback(() -> Text.literal("[Forgotten] " + text), false);
        return 1;
    }
}
