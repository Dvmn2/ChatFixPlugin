package net.dvmn2.chatfixplugin;

import net.dvmn2.chatfixplugin.model.ChatMode;
import net.dvmn2.chatfixplugin.model.ChatProfile;
import net.dvmn2.chatfixplugin.model.PlayerChatData;
import net.dvmn2.chatfixplugin.storage.ChatDataSnapshot;
import net.dvmn2.chatfixplugin.storage.ChatDataStore;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.UnaryOperator;

/**
 * Owns the per-player chat data. All methods except {@link #getKnownNames()} must be called
 * from the main thread; disk writes run asynchronously from immutable snapshots.
 */
public final class ChatDataManager {

    private static final long SAVE_PERIOD_TICKS = 600L; // 30 seconds

    private final JavaPlugin plugin;
    private final ChatDataStore store;
    private final Map<UUID, PlayerChatData> players = new HashMap<>();
    private final Map<String, PlayerChatData> pending = new HashMap<>();
    private final Map<String, UUID> uuidsByLowerName = new HashMap<>();
    private final AtomicBoolean dirty = new AtomicBoolean();
    private volatile List<String> knownNames = List.of();
    private long version;
    private @Nullable BukkitTask saveTask;

    public ChatDataManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.store = new ChatDataStore(plugin.getDataFolder().toPath().resolve("chatdata.yml"), plugin.getLogger());
    }

    /** Loads the data file into memory. */
    public void load() {
        ChatDataSnapshot data = store.load();
        players.putAll(data.players());
        pending.putAll(data.pending());
        for (Map.Entry<UUID, PlayerChatData> entry : players.entrySet()) {
            String name = entry.getValue().name();
            if (!name.isEmpty()) {
                uuidsByLowerName.put(name.toLowerCase(Locale.ROOT), entry.getKey());
            }
        }
        refreshKnownNames();
    }

    /** Starts the periodic save task. */
    public void start() {
        saveTask = plugin.getServer().getScheduler()
                .runTaskTimer(plugin, this::saveAsync, SAVE_PERIOD_TICKS, SAVE_PERIOD_TICKS);
    }

    /** Stops the save task and writes unsaved changes synchronously. */
    public void shutdown() {
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
        if (dirty.getAndSet(false)) {
            store.write(snapshot());
        }
    }

    public int playerCount() {
        return players.size();
    }

    public int pendingCount() {
        return pending.size();
    }

    public ChatProfile getProfile(UUID uuid, ChatMode mode) {
        PlayerChatData data = players.get(uuid);
        return data == null ? ChatProfile.EMPTY : data.profile(mode);
    }

    /** Applies a change to the profile of a known player. */
    public void update(UUID uuid, ChatMode mode, UnaryOperator<ChatProfile> change) {
        PlayerChatData current = players.getOrDefault(uuid, PlayerChatData.empty(""));
        players.put(uuid, current.withProfile(mode, change.apply(current.profile(mode))));
        markDirty();
    }

    /** Applies a change to the profile of a player name that has not joined yet. */
    public void updatePending(String name, ChatMode mode, UnaryOperator<ChatProfile> change) {
        String lower = name.toLowerCase(Locale.ROOT);
        PlayerChatData current = pending.getOrDefault(lower, PlayerChatData.empty(name));
        pending.put(lower, current.withProfile(mode, change.apply(current.profile(mode))));
        refreshKnownNames();
        markDirty();
    }

    public @Nullable UUID resolveUuid(String name) {
        return uuidsByLowerName.get(name.toLowerCase(Locale.ROOT));
    }

    /**
     * Remembers the current name of a player and merges any data stored for that name
     * before the player had joined.
     */
    public void registerName(UUID uuid, String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        PlayerChatData data = players.getOrDefault(uuid, PlayerChatData.empty(name));
        boolean changed = !players.containsKey(uuid);

        PlayerChatData waiting = pending.remove(lower);
        if (waiting != null) {
            for (ChatMode mode : ChatMode.values()) {
                data = data.withProfile(mode, data.profile(mode).overlay(waiting.profile(mode)));
            }
            plugin.getLogger().info("Applied settings stored for " + name + " before the first join");
            changed = true;
        }
        if (!data.name().equals(name)) {
            data = data.withName(name);
            changed = true;
        }
        if (!changed) {
            return;
        }
        players.put(uuid, data);
        uuidsByLowerName.values().removeIf(uuid::equals);
        uuidsByLowerName.put(lower, uuid);
        refreshKnownNames();
        markDirty();
    }

    /** Returns an immutable list of every known player name; safe to call from any thread. */
    public List<String> getKnownNames() {
        return knownNames;
    }

    private void markDirty() {
        version++;
        dirty.set(true);
    }

    private ChatDataSnapshot snapshot() {
        return new ChatDataSnapshot(version, players, pending);
    }

    private void saveAsync() {
        if (!dirty.getAndSet(false)) {
            return;
        }
        ChatDataSnapshot snapshot = snapshot();
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            if (!store.write(snapshot)) {
                dirty.set(true);
            }
        });
    }

    private void refreshKnownNames() {
        List<String> names = new ArrayList<>();
        for (PlayerChatData data : players.values()) {
            if (!data.name().isEmpty()) {
                names.add(data.name());
            }
        }
        for (PlayerChatData data : pending.values()) {
            names.add(data.name());
        }
        knownNames = List.copyOf(names);
    }
}
