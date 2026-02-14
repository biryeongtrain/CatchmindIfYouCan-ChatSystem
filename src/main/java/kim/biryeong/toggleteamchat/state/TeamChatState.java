package kim.biryeong.toggleteamchat.state;

public final class TeamChatState {
    private static boolean enabled;

    private TeamChatState() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean enabled) {
        TeamChatState.enabled = enabled;
    }
}
