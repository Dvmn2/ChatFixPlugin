package net.dvmn2.chatfixplugin.model;

import java.util.EnumMap;
import java.util.Map;

/**
 * Stored chat data of one player (or of a not yet seen player name).
 *
 * @param name last known player name, empty when unknown
 * @param profiles non-empty profiles by mode
 */
public record PlayerChatData(String name, Map<ChatMode, ChatProfile> profiles) {

    public PlayerChatData {
        Map<ChatMode, ChatProfile> copy = new EnumMap<>(ChatMode.class);
        copy.putAll(profiles);
        profiles = Map.copyOf(copy);
    }

    public static PlayerChatData empty(String name) {
        return new PlayerChatData(name, Map.of());
    }

    public ChatProfile profile(ChatMode mode) {
        return profiles.getOrDefault(mode, ChatProfile.EMPTY);
    }

    public PlayerChatData withName(String newName) {
        return new PlayerChatData(newName, profiles);
    }

    public PlayerChatData withProfile(ChatMode mode, ChatProfile profile) {
        Map<ChatMode, ChatProfile> copy = new EnumMap<>(ChatMode.class);
        copy.putAll(profiles);
        if (profile.isEmpty()) {
            copy.remove(mode);
        } else {
            copy.put(mode, profile);
        }
        return new PlayerChatData(name, copy);
    }
}
