package kim.biryeong.toggleteamchat.chat;

import java.time.Instant;

import kim.biryeong.toggleteamchat.chat.capture.ChatCaptureManager;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.scores.PlayerTeam;

public final class TeamChatRouter {
    private static final Style SUGGEST_STYLE = Style.EMPTY
        .withHoverEvent(new HoverEvent.ShowText(Component.translatable("chat.type.team.hover")))
        .withClickEvent(new ClickEvent.SuggestCommand("/teammsg "));
    private static final Component ERROR_NOT_ON_TEAM = Component.translatable("commands.teammsg.failed.noteam");

    private TeamChatRouter() {
    }

    public static void broadcastToTeam(PlayerList playerList, ServerPlayer sender, PlayerChatMessage playerChatMessage) {
        PlayerTeam playerTeam = sender.getTeam();
        if (playerTeam == null) {
            sender.sendSystemMessage(ERROR_NOT_ON_TEAM);
            return;
        }

        Component teamName = playerTeam.getFormattedDisplayName().withStyle(SUGGEST_STYLE);
        ChatType.Bound incomingType = ChatType.bind(ChatType.TEAM_MSG_COMMAND_INCOMING, sender).withTargetName(teamName);
        ChatType.Bound outgoingType = ChatType.bind(ChatType.TEAM_MSG_COMMAND_OUTGOING, sender).withTargetName(teamName);
        boolean trusted = playerChatMessage.hasSignature() && !playerChatMessage.hasExpiredServer(Instant.now());
        sender.level().getServer().logChatMessage(playerChatMessage.decoratedContent(), incomingType, trusted ? null : "Not Secure");

        OutgoingChatMessage outgoingChatMessage = OutgoingChatMessage.create(playerChatMessage);
        boolean fullyFiltered = false;

        for (ServerPlayer recipient : playerList.getPlayers()) {
            if (recipient != sender && recipient.getTeam() != playerTeam) {
                continue;
            }

            if (ChatCaptureManager.isCaptureEnabled(recipient.getUUID())) {
                continue;
            }

            boolean shouldFilter = sender.shouldFilterMessageTo(recipient);
            ChatType.Bound chatType = recipient == sender ? outgoingType : incomingType;
            recipient.sendChatMessage(outgoingChatMessage, shouldFilter, chatType);
            fullyFiltered |= shouldFilter && playerChatMessage.isFullyFiltered();
        }

        if (fullyFiltered) {
            sender.sendSystemMessage(PlayerList.CHAT_FILTERED_FULL);
        }
    }
}
