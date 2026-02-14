package kim.biryeong.toggleteamchat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kim.biryeong.toggleteamchat.chat.TeamChatRouter;
import kim.biryeong.toggleteamchat.chat.capture.ChatCaptureManager;
import kim.biryeong.toggleteamchat.state.TeamChatState;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerMixin {
    @Shadow
    public ServerPlayer player;

    @WrapOperation(method = "broadcastChatMessage", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V"))
    private void ttc$redirectChat(PlayerList instance, PlayerChatMessage playerChatMessage, ServerPlayer serverPlayer, ChatType.Bound bound, Operation<Void> original) {
        if (ChatCaptureManager.isCaptureEnabled(this.player.getUUID())) {
            ChatCaptureManager.captureMessage(this.player, playerChatMessage);
            return;
        }

        if (!TeamChatState.isEnabled()) {
            original.call(instance, playerChatMessage, serverPlayer, bound);
            return;
        }

        TeamChatRouter.broadcastToTeam(instance, this.player, playerChatMessage);
    }
}
