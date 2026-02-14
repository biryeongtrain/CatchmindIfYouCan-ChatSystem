package kim.biryeong.toggleteamchat.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.UUID;
import kim.biryeong.toggleteamchat.chat.capture.ChatCaptureManager;
import kim.biryeong.toggleteamchat.state.TeamChatState;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.NbtPathArgument;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.ScoreHolder;

public class ToggleTeamChatGameTests {
    @GameTest
    public void teamchatCommandTogglesState(GameTestHelper helper) {
        TeamChatState.setEnabled(false);

        var server = helper.getLevel().getServer();
        CommandSourceStack commandSource = server.createCommandSourceStack();
        server.getCommands().performPrefixedCommand(commandSource, "teamchat on");
        helper.assertTrue(TeamChatState.isEnabled(), Component.literal("`teamchat on` should enable team chat."));

        server.getCommands().performPrefixedCommand(commandSource, "teamchat off");
        helper.assertFalse(TeamChatState.isEnabled(), Component.literal("`teamchat off` should disable team chat."));
        helper.succeed();
    }

    @GameTest
    public void teamchatStateCanBeToggledDirectly(GameTestHelper helper) {
        TeamChatState.setEnabled(true);
        helper.assertTrue(TeamChatState.isEnabled(), Component.literal("Direct state toggle should enable team chat."));
        TeamChatState.setEnabled(false);
        helper.assertFalse(TeamChatState.isEnabled(), Component.literal("Direct state toggle should disable team chat."));
        helper.succeed();
    }

    @GameTest
    public void chatCaptureCapturesOneMessageThenDisables(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerPlayer player = createPlayer(helper, "capone");
        ResourceLocation storageId = createStorageId("single");
        String storagePath = "messages";
        ChatCaptureManager.setupFallbackCommand("");
        ChatCaptureManager.disableAllCaptures();

        ChatCaptureManager.enableCapture(player.getUUID(), storageId, storagePath);
        boolean capturedFirst = ChatCaptureManager.captureMessage(player, PlayerChatMessage.unsigned(player.getUUID(), "first"));
        boolean capturedSecond = ChatCaptureManager.captureMessage(player, PlayerChatMessage.unsigned(player.getUUID(), "second"));

        helper.assertTrue(capturedFirst, Component.literal("First chat must be captured."));
        helper.assertFalse(capturedSecond, Component.literal("Second chat must not be captured after auto-disable."));
        helper.assertFalse(ChatCaptureManager.isCaptureEnabled(player.getUUID()), Component.literal("Capture should auto-disable after one message."));

        List<ChatCaptureManager.CapturedMessage> messages = ChatCaptureManager.getCapturedMessages(server, storageId, storagePath);
        helper.assertTrue(messages.size() == 1, Component.literal("Exactly one message should be stored."));
        helper.assertTrue(
            player.getGameProfile().getName().equals(messages.get(0).name()),
            Component.literal("Stored name should match sender.")
        );
        helper.assertTrue("first".equals(messages.get(0).message()), Component.literal("Stored message should match first chat."));
        helper.succeed();
    }

    @GameTest
    public void chatCaptureOffDisablesAllActivePlayers(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        CommandSourceStack commandSource = server.createCommandSourceStack();

        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        ResourceLocation storageId = createStorageId("off");
        String storagePath = "messages";
        ChatCaptureManager.disableAllCaptures();
        ChatCaptureManager.enableCapture(first, storageId, storagePath);
        ChatCaptureManager.enableCapture(second, storageId, storagePath);

        server.getCommands().performPrefixedCommand(commandSource, "chatcapture off");
        helper.assertFalse(ChatCaptureManager.isCaptureEnabled(first), Component.literal("First player capture should be disabled."));
        helper.assertFalse(ChatCaptureManager.isCaptureEnabled(second), Component.literal("Second player capture should be disabled."));
        helper.assertTrue(ChatCaptureManager.getEnabledCaptureCount() == 0, Component.literal("No active capture should remain after `off`."));
        helper.succeed();
    }

    @GameTest
    public void chatCaptureOnStoresDataInCommandStorage(GameTestHelper helper) {
        try {
            var server = helper.getLevel().getServer();
            ServerPlayer player = createPlayer(helper, "setupcap");

            ResourceLocation storageId = createStorageId("setup");
            String storagePath = "root.messages";
            ChatCaptureManager.setupFallbackCommand("");
            ChatCaptureManager.disableAllCaptures();
            ChatCaptureManager.enableCapture(player.getUUID(), storageId, storagePath);
            ChatCaptureManager.captureMessage(player, PlayerChatMessage.unsigned(player.getUUID(), "stored-chat"));

            CompoundTag storageRoot = server.getCommandStorage().get(storageId);
            List<Tag> targets = NbtPathArgument.NbtPath.of(storagePath).get(storageRoot);
            helper.assertFalse(targets.isEmpty(), Component.literal("Configured path should exist in CommandStorage."));
            helper.assertTrue(targets.get(0) instanceof ListTag, Component.literal("Configured path should hold a list."));

            ListTag listTag = (ListTag)targets.get(0);
            helper.assertTrue(listTag.size() == 1, Component.literal("Captured list should contain one entry."));
            helper.assertTrue(listTag.get(0) instanceof CompoundTag, Component.literal("Captured entry should be a compound."));

            CompoundTag firstEntry = (CompoundTag)listTag.get(0);
            helper.assertTrue(
                player.getGameProfile().getName().equals(firstEntry.getString("name").orElse("")),
                Component.literal("Entry must contain sender `name`.")
            );
            helper.assertTrue(
                "stored-chat".equals(firstEntry.getString("chat").orElse("")),
                Component.literal("Entry must contain `{name:name,chat:chat}`.")
            );
            helper.succeed();
        } catch (CommandSyntaxException exception) {
            throw new RuntimeException("Failed to read configured CommandStorage path.", exception);
        }
    }

    @GameTest
    public void chatCaptureRunsFallbackCommandOnCapture(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        CommandSourceStack commandSource = server.createCommandSourceStack();
        ServerPlayer player = createPlayer(helper, "fallback");
        ResourceLocation storageId = createStorageId("fallback");
        String storagePath = "messages";
        String objectiveName = "fb" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        String fakePlayer = "#captured";

        server.getCommands().performPrefixedCommand(commandSource, "scoreboard objectives add " + objectiveName + " dummy");
        server.getCommands().performPrefixedCommand(
            commandSource,
            "chatcapture fallback scoreboard players add " + fakePlayer + " " + objectiveName + " 1"
        );
        ChatCaptureManager.disableAllCaptures();

        ChatCaptureManager.enableCapture(player.getUUID(), storageId, storagePath);
        boolean firstCaptured = ChatCaptureManager.captureMessage(player, PlayerChatMessage.unsigned(player.getUUID(), "first"));
        boolean secondCaptured = ChatCaptureManager.captureMessage(player, PlayerChatMessage.unsigned(player.getUUID(), "second"));

        helper.assertTrue(firstCaptured, Component.literal("First chat must be captured."));
        helper.assertFalse(secondCaptured, Component.literal("Second chat must not be captured."));

        var objective = server.getScoreboard().getObjective(objectiveName);
        helper.assertTrue(objective != null, Component.literal("Fallback test objective must exist."));

        var scoreInfo = server.getScoreboard().getPlayerScoreInfo(ScoreHolder.forNameOnly(fakePlayer), objective);
        helper.assertTrue(scoreInfo != null, Component.literal("Fallback command should create score entry."));
        helper.assertTrue(scoreInfo.value() == 1, Component.literal("Fallback command should run exactly once."));
        helper.succeed();
    }

    private static ServerPlayer createPlayer(GameTestHelper helper, String namePrefix) {
        var server = helper.getLevel().getServer();
        String name = namePrefix + UUID.randomUUID().toString().substring(0, 5);
        return new ServerPlayer(
            server,
            helper.getLevel(),
            new GameProfile(UUID.randomUUID(), name),
            ClientInformation.createDefault()
        );
    }

    private static ResourceLocation createStorageId(String suffix) {
        String path = "gametest_" + suffix + "_" + UUID.randomUUID().toString().replace("-", "");
        return ResourceLocation.fromNamespaceAndPath("toggleteamchat", path);
    }
}
