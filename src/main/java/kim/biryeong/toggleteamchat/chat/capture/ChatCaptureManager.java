package kim.biryeong.toggleteamchat.chat.capture;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.NbtPathArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class ChatCaptureManager {
    private static final Map<UUID, StorageTarget> CAPTURE_ENABLED_PLAYERS = new HashMap<>();
    private static final String DEFAULT_FALLBACK_COMMAND = "";
    private static String fallbackCommand = DEFAULT_FALLBACK_COMMAND;

    private ChatCaptureManager() {
    }

    public static synchronized boolean enableCapture(UUID playerId, ResourceLocation id, NbtPathArgument.NbtPath path) {
        StorageTarget previous = CAPTURE_ENABLED_PLAYERS.put(playerId, StorageTarget.from(id, path));
        return previous == null;
    }

    public static synchronized boolean enableCapture(UUID playerId, ResourceLocation id, String path) {
        return enableCapture(playerId, id, parsePath(path));
    }

    public static synchronized boolean disableCapture(UUID playerId) {
        return CAPTURE_ENABLED_PLAYERS.remove(playerId) != null;
    }

    public static synchronized boolean isCaptureEnabled(UUID playerId) {
        return CAPTURE_ENABLED_PLAYERS.containsKey(playerId);
    }

    public static synchronized int disableAllCaptures() {
        int count = CAPTURE_ENABLED_PLAYERS.size();
        CAPTURE_ENABLED_PLAYERS.clear();
        return count;
    }

    public static synchronized int getEnabledCaptureCount() {
        return CAPTURE_ENABLED_PLAYERS.size();
    }

    public static synchronized void setupFallbackCommand(String command) {
        fallbackCommand = normalizeFallbackCommand(command);
    }

    public static synchronized String getFallbackCommand() {
        return fallbackCommand;
    }

    public static synchronized boolean captureMessage(ServerPlayer player, PlayerChatMessage playerChatMessage) {
        UUID playerId = player.getUUID();
        StorageTarget storageTarget = CAPTURE_ENABLED_PLAYERS.remove(playerId);
        if (storageTarget == null) {
            return false;
        }

        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }

        String fallbackToRun = fallbackCommand;
        CapturedMessage capturedMessage = new CapturedMessage(player.getGameProfile().getName(), playerChatMessage.signedContent());
        appendCapturedMessage(server, storageTarget, capturedMessage);
        executeFallbackCommand(player, fallbackToRun);
        return true;
    }

    public static synchronized List<CapturedMessage> getCapturedMessages(MinecraftServer server, ResourceLocation id, NbtPathArgument.NbtPath path) {
        return readAllCapturedMessages(server, StorageTarget.from(id, path));
    }

    public static synchronized List<CapturedMessage> getCapturedMessages(MinecraftServer server, ResourceLocation id, String path) {
        return readAllCapturedMessages(server, StorageTarget.from(id, parsePath(path)));
    }

    private static void appendCapturedMessage(MinecraftServer server, StorageTarget storageTarget, CapturedMessage message) {
        CompoundTag root = server.getCommandStorage().get(storageTarget.id());
        CompoundTag entry = new CompoundTag();
        entry.putString("name", message.name());
        entry.putString("chat", message.message());

        boolean appended = false;
        for (Tag target : getPathTargets(root, storageTarget.path())) {
            if (target instanceof ListTag listTag) {
                listTag.add(entry.copy());
                appended = true;
            }
        }

        if (!appended) {
            ListTag listTag = new ListTag();
            listTag.add(entry);
            try {
                storageTarget.path().set(root, listTag);
            } catch (CommandSyntaxException exception) {
                throw new IllegalStateException("Failed to set chat capture storage path: " + storageTarget.pathText(), exception);
            }
        }

        server.getCommandStorage().set(storageTarget.id(), root);
    }

    private static List<CapturedMessage> readAllCapturedMessages(MinecraftServer server, StorageTarget storageTarget) {
        CompoundTag root = server.getCommandStorage().get(storageTarget.id());
        List<CapturedMessage> messages = new ArrayList<>();

        for (Tag target : getPathTargets(root, storageTarget.path())) {
            if (!(target instanceof ListTag listTag)) {
                continue;
            }

            for (Tag entry : listTag) {
                if (entry instanceof CompoundTag compoundTag) {
                    String name = compoundTag.getString("name").orElse("");
                    String chat = compoundTag.getString("chat").orElse("");
                    if (!chat.isEmpty()) {
                        messages.add(new CapturedMessage(name, chat));
                    }
                }
            }
        }

        return messages;
    }

    private static List<Tag> getPathTargets(CompoundTag root, NbtPathArgument.NbtPath path) {
        try {
            return path.get(root);
        } catch (CommandSyntaxException ignored) {
            return List.of();
        }
    }

    private static NbtPathArgument.NbtPath parsePath(String path) {
        try {
            return NbtPathArgument.NbtPath.of(path);
        } catch (CommandSyntaxException exception) {
            throw new IllegalStateException("Invalid default chat capture path: " + path, exception);
        }
    }

    private static String normalizeFallbackCommand(String command) {
        if (command == null) {
            return "";
        }

        String normalized = command.trim();
        if (normalized.startsWith("/")) {
            normalized = normalized.substring(1).trim();
        }
        return normalized;
    }

    private static void executeFallbackCommand(ServerPlayer player, String command) {
        if (command == null || command.isEmpty()) {
            return;
        }
        var server = player.getServer();
        server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withSuppressedOutput(), command);
    }

    public record CapturedMessage(String name, String message) {
    }

    public record StorageTarget(ResourceLocation id, NbtPathArgument.NbtPath path, String pathText) {
        public static StorageTarget from(ResourceLocation id, NbtPathArgument.NbtPath path) {
            return new StorageTarget(id, path, path.asString());
        }
    }
}
