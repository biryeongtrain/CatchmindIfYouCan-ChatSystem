package kim.biryeong.toggleteamchat;

import kim.biryeong.toggleteamchat.command.ChatCaptureCommand;
import kim.biryeong.toggleteamchat.command.TeamChatCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

public class ToggleTeamChat implements ModInitializer {
    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            TeamChatCommand.register(dispatcher);
            ChatCaptureCommand.register(dispatcher);
        });
    }
}
