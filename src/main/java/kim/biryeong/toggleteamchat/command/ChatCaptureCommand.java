package kim.biryeong.toggleteamchat.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import kim.biryeong.toggleteamchat.chat.capture.ChatCaptureManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.NbtPathArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class ChatCaptureCommand {
    private ChatCaptureCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("chatcapture")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("on")
                .then(Commands.argument("username", EntityArgument.player())
                    .then(Commands.argument("id", ResourceLocationArgument.id())
                        .then(Commands.argument("path", NbtPathArgument.nbtPath())
                            .executes(
                                context -> enableCaptureForPlayer(
                                    context.getSource(),
                                    EntityArgument.getPlayer(context, "username"),
                                    ResourceLocationArgument.getId(context, "id"),
                                    NbtPathArgument.getPath(context, "path")
                                )
                            )))))
            .then(Commands.literal("off")
                .executes(context -> disableAllCaptures(context.getSource())))
            .then(Commands.literal("fallback")
                .then(Commands.argument("command", StringArgumentType.greedyString())
                    .executes(context -> setFallbackCommand(context.getSource(), StringArgumentType.getString(context, "command")))))
            .then(Commands.literal("status")
                .executes(context -> showGlobalStatus(context.getSource()))));
    }

    private static int enableCaptureForPlayer(
        CommandSourceStack source,
        ServerPlayer player,
        ResourceLocation id,
        NbtPathArgument.NbtPath path
    ) {
        if (player == null) {
            source.sendFailure(Component.literal("Player `" + player + "` is not online."));
            return 0;
        }

        boolean enabledNow = ChatCaptureManager.enableCapture(player.getUUID(), id, path);
        if (enabledNow) {
            source.sendSuccess(
                () -> Component.literal(
                    "Chat capture enabled for " + player.getGameProfile().getName() + " with id `" + id + "` path `" + path.asString() + "`."
                ),
                true
            );
            return 1;
        }

        source.sendSuccess(
            () -> Component.literal(
                "Chat capture target updated for " + player.getGameProfile().getName() + " to id `" + id + "` path `" + path.asString() + "`."
            ),
            true
        );
        return 1;
    }

    private static int disableAllCaptures(CommandSourceStack source) {
        int disabled = ChatCaptureManager.disableAllCaptures();
        source.sendSuccess(() -> Component.literal("Disabled chat capture for " + disabled + " player(s)."), true);
        return disabled;
    }

    private static int setFallbackCommand(CommandSourceStack source, String command) {
        ChatCaptureManager.setupFallbackCommand(command);
        String configured = ChatCaptureManager.getFallbackCommand();
        String display = configured.isEmpty() ? "<disabled>" : configured;
        source.sendSuccess(() -> Component.literal("Chat capture fallback command set to `" + display + "`."), true);
        return 1;
    }

    private static int showGlobalStatus(CommandSourceStack source) {
        int enabledPlayers = ChatCaptureManager.getEnabledCaptureCount();
        String fallback = ChatCaptureManager.getFallbackCommand();
        String displayFallback = fallback.isEmpty() ? "<disabled>" : fallback;
        source.sendSuccess(
            () -> Component.literal(
                "capture enabled players: " + enabledPlayers + ", storage: per-player via `chatcapture on <username> <id> <path>`, fallback: " + displayFallback
            ),
            false
        );
        return enabledPlayers;
    }
}
