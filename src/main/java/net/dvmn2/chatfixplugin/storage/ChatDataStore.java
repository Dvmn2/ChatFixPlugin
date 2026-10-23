package net.dvmn2.chatfixplugin.storage;

import net.dvmn2.chatfixplugin.model.ChatMode;
import net.dvmn2.chatfixplugin.model.ChatProfile;
import net.dvmn2.chatfixplugin.model.PlayerChatData;
import net.dvmn2.chatfixplugin.util.PlayerNames;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Reads and writes {@code chatdata.yml}. Writes are atomic and safe to call from any thread.
 */
public final class ChatDataStore {

    private static final int FORMAT_VERSION = 2;

    private static final String KEY_VERSION = "version";
    private static final String KEY_PLAYERS = "players";
    private static final String KEY_PENDING = "pending";
    private static final String KEY_MODES = "modes";
    private static final String KEY_NAME = "name";
    private static final String KEY_PREFIX = "prefix";
    private static final String KEY_POSTFIX = "postfix";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_RADIUS = "radius-blocks";

    private final Path file;
    private final Logger log;
    private long lastWrittenVersion = -1L; // guarded by this

    public ChatDataStore(Path file, Logger log) {
        this.file = file;
        this.log = log;
    }

    /** Reads the data file. A missing or unreadable file yields empty data. */
    public ChatDataSnapshot load() {
        ChatDataSnapshot empty = new ChatDataSnapshot(0L, Map.of(), Map.of());
        if (!Files.isRegularFile(file)) {
            return empty;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file.toFile());
        } catch (IOException | InvalidConfigurationException ex) {
            log.log(Level.SEVERE, "Could not read " + file.getFileName() + "; moving it aside and starting empty", ex);
            quarantine();
            return empty;
        }
        int version = yaml.getInt(KEY_VERSION, FORMAT_VERSION);
        if (version > FORMAT_VERSION) {
            log.warning(file.getFileName() + " has format version " + version
                    + " but this plugin understands " + FORMAT_VERSION + "; unknown fields are ignored");
        }
        return new ChatDataSnapshot(0L, readPlayers(yaml), readPending(yaml));
    }

    /**
     * Writes the snapshot atomically. A snapshot older than the last written one is skipped.
     *
     * @return {@code false} when the write failed and should be retried
     */
    public synchronized boolean write(ChatDataSnapshot snapshot) {
        if (snapshot.version() < lastWrittenVersion) {
            return true;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set(KEY_VERSION, FORMAT_VERSION);
        snapshot.players().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> writeEntry(yaml, KEY_PLAYERS + "." + entry.getKey(), entry.getValue()));
        snapshot.pending().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> writeEntry(yaml, KEY_PENDING + "." + entry.getKey(), entry.getValue()));
        try {
            writeAtomically(file, yaml.saveToString().getBytes(StandardCharsets.UTF_8));
            lastWrittenVersion = snapshot.version();
            return true;
        } catch (IOException ex) {
            log.log(Level.SEVERE, "Could not save " + file.getFileName(), ex);
            return false;
        }
    }

    private Map<UUID, PlayerChatData> readPlayers(YamlConfiguration yaml) {
        Map<UUID, PlayerChatData> players = new HashMap<>();
        ConfigurationSection section = yaml.getConfigurationSection(KEY_PLAYERS);
        if (section == null) {
            return players;
        }
        for (String key : section.getKeys(false)) {
            UUID uuid = parseUuid(key);
            ConfigurationSection entry = section.getConfigurationSection(key);
            if (uuid == null || entry == null) {
                log.warning("Skipping invalid entry " + KEY_PLAYERS + "." + key);
                continue;
            }
            String name = entry.getString(KEY_NAME, "");
            if (!name.isEmpty() && !PlayerNames.isValid(name)) {
                log.warning("Invalid player name at " + KEY_PLAYERS + "." + key + "." + KEY_NAME + ", ignoring it");
                name = "";
            }
            players.put(uuid, new PlayerChatData(name, readModes(entry, KEY_PLAYERS + "." + key)));
        }
        return players;
    }

    private Map<String, PlayerChatData> readPending(YamlConfiguration yaml) {
        Map<String, PlayerChatData> pending = new HashMap<>();
        ConfigurationSection section = yaml.getConfigurationSection(KEY_PENDING);
        if (section == null) {
            return pending;
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(key);
            if (entry == null || !PlayerNames.isValid(key)) {
                log.warning("Skipping invalid entry " + KEY_PENDING + "." + key);
                continue;
            }
            String name = entry.getString(KEY_NAME, key);
            if (!PlayerNames.isValid(name)) {
                name = key;
            }
            Map<ChatMode, ChatProfile> profiles = readModes(entry, KEY_PENDING + "." + key);
            pending.put(key.toLowerCase(Locale.ROOT), new PlayerChatData(name, profiles));
        }
        return pending;
    }

    private Map<ChatMode, ChatProfile> readModes(ConfigurationSection entry, String path) {
        Map<ChatMode, ChatProfile> profiles = new HashMap<>();
        ConfigurationSection modes = entry.getConfigurationSection(KEY_MODES);
        if (modes == null) {
            return profiles;
        }
        for (ChatMode mode : ChatMode.values()) {
            ConfigurationSection section = modes.getConfigurationSection(mode.key());
            if (section == null) {
                continue;
            }
            ChatProfile profile = readProfile(section, mode, path + "." + KEY_MODES + "." + mode.key());
            if (!profile.isEmpty()) {
                profiles.put(mode, profile);
            }
        }
        return profiles;
    }

    private ChatProfile readProfile(ConfigurationSection section, ChatMode mode, String path) {
        String prefix = readFormat(section, KEY_PREFIX, path);
        String postfix = readFormat(section, KEY_POSTFIX, path);
        Boolean enabled = null;
        if (section.isBoolean(KEY_ENABLED)) {
            enabled = section.getBoolean(KEY_ENABLED);
        } else if (section.contains(KEY_ENABLED)) {
            log.warning(path + "." + KEY_ENABLED + " must be true or false, ignoring it");
        }
        Double radius = null;
        if (section.contains(KEY_RADIUS)) {
            double value = section.getDouble(KEY_RADIUS, Double.NaN);
            if (mode.hasRadius() && Double.isFinite(value)
                    && value >= mode.minRadiusBlocks() && value <= ChatMode.MAX_RADIUS_BLOCKS) {
                radius = value;
            } else {
                log.warning(path + "." + KEY_RADIUS + " is not a valid radius for this mode, ignoring it");
            }
        }
        return new ChatProfile(prefix, postfix, enabled, radius);
    }

    private @Nullable String readFormat(ConfigurationSection section, String key, String path) {
        String value = section.getString(key);
        if (value != null && value.length() > ChatProfile.MAX_FORMAT_LENGTH) {
            log.warning(path + "." + key + " is longer than " + ChatProfile.MAX_FORMAT_LENGTH
                    + " characters, ignoring it");
            return null;
        }
        return value;
    }

    private static void writeEntry(YamlConfiguration yaml, String base, PlayerChatData data) {
        yaml.set(base + "." + KEY_NAME, data.name());
        for (ChatMode mode : ChatMode.values()) {
            ChatProfile profile = data.profile(mode);
            if (profile.isEmpty()) {
                continue;
            }
            String path = base + "." + KEY_MODES + "." + mode.key() + ".";
            setIfPresent(yaml, path + KEY_PREFIX, profile.prefix());
            setIfPresent(yaml, path + KEY_POSTFIX, profile.postfix());
            setIfPresent(yaml, path + KEY_ENABLED, profile.enabled());
            setIfPresent(yaml, path + KEY_RADIUS, profile.radiusBlocks());
        }
    }

    private static void setIfPresent(YamlConfiguration yaml, String path, @Nullable Object value) {
        if (value != null) {
            yaml.set(path, value);
        }
    }

    private static @Nullable UUID parseUuid(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void quarantine() {
        Path target = file.resolveSibling(file.getFileName() + ".corrupt");
        try {
            Files.move(file, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            log.log(Level.WARNING, "Could not move " + file.getFileName() + " to " + target.getFileName(), ex);
        }
    }

    private static void writeAtomically(Path target, byte[] bytes) throws IOException {
        Path parent = target.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temp = Files.createTempFile(parent, target.getFileName().toString(), ".tmp");
        try {
            Files.write(temp, bytes);
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
