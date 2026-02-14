package kim.biryeong.toggleteamchat.command;

import kim.biryeong.toggleteamchat.state.TeamChatState;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public final class TeamChatCommand {
    private TeamChatCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("teamchat")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("on").executes(context -> setEnabled(context.getSource(), true)))
            .then(Commands.literal("off").executes(context -> setEnabled(context.getSource(), false)))
            .executes(context -> showStatus(context.getSource())));
    }

    private static int setEnabled(CommandSourceStack source, boolean enabled) {
        TeamChatState.setEnabled(enabled);
        source.sendSuccess(() -> Component.literal("Team chat is now " + (enabled ? "enabled." : "disabled.")), true);
        return 1;
    }

    private static int showStatus(CommandSourceStack source) {
        boolean enabled = TeamChatState.isEnabled();
        source.sendSuccess(() -> Component.literal("Team chat is currently " + (enabled ? "enabled." : "disabled.")), false);
        return enabled ? 1 : 0;
    }
}
