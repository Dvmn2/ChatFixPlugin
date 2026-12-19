# ChatFixPlugin

Paper plugin that splits chat into local, world and global modes and lets administrators give each player their own prefix, postfix, radius and on/off switch per mode. Type: `Paper plugin`. Companion client mod: none.

## Requirements
- Minecraft 1.21.11, Paper, Java 21
- No plugin dependencies
- Companion mod: none (any client works)

## Build and run
```bash
./gradlew build      # build/libs/ChatFixPlugin-2.0.0.jar
./gradlew runServer  # Paper 1.21.11 test server (run-paper)
```

The repository does not contain the Gradle wrapper files. Generate them once with `gradle wrapper` or use a local Gradle installation (`gradle build`).

## Architecture
```text
net.dvmn2.chatfixplugin
├── ChatFixPlugin             composition root
├── ChatFixSettings           immutable snapshot of config.yml "settings" section
├── SettingsManager           owns the current ChatFixSettings; reload and write-back to config.yml
├── ChatDataManager           in-memory per-player data, change tracking, periodic async save
├── ChatManager               routes and delivers one chat message
├── ChatPlaceholders          [item] / [inv] snapshot and replacement
├── Lang                      ru/en MiniMessage message templates
├── Permissions               permission node constants
├── command/ChatFixCommand    /chatfix Brigadier command tree
├── listener/ChatListener     AsyncChatEvent (text cleaning) and ChatEvent (routing, renderer) entry points
├── listener/JoinListener     remembers player names, applies pending settings
├── gui/InventoryPreview      captures an inventory and opens the read-only window
├── gui/InventoryPreviewHolder, gui/InventoryPreviewListener   mark and protect the window
├── model/                    ChatMode, ChatRoute, ChatProfile, PlayerChatData, SendResult
├── storage/                  ChatDataStore (chatdata.yml I/O), ChatDataSnapshot
└── util/PlayerNames          player name validation
```

| Class | Responsibility |
|---|---|
| `ChatFixPlugin` | wiring and enable/disable order only; no business logic |
| `ChatManager` | picks the mode, applies per-player overrides, builds the component, narrows the viewers of the chat event and returns its renderer |
| `ChatDataManager` | the only owner of per-player state; main thread only (except `getKnownNames()`) |
| `ChatDataStore` | reads and atomically writes `chatdata.yml`; may be called from any thread |
| `SettingsManager` | the only writer of `config.yml`; publishes a new `ChatFixSettings` after every change |

Threading:
- `AsyncChatEvent` is received on an async thread. `ChatListener` only does pure work there: it removes the mode prefix and the `{hidden}` fragments from the message and keeps the original text in a placeholder renderer. Paper then fires the synchronous `ChatEvent` on the main thread, where everything else happens (data access, inventory snapshots, choosing viewers, the renderer).
- Disk writes of `chatdata.yml` run asynchronously from an immutable `ChatDataSnapshot`.
- `ChatDataManager.getKnownNames()` returns an immutable volatile snapshot and is safe for Brigadier suggestion threads.
- `SettingsManager.get()` reads a volatile snapshot.

Lifecycle:
1. `onEnable`: `saveDefaultConfig()` → `SettingsManager` (also sets the language) → `ChatDataManager.load()` → `ChatPlaceholders` / `ChatManager` → listeners → command registration → `ChatDataManager.start()` (periodic save, every 600 ticks).
2. `onDisable`: `ChatDataManager.shutdown()` cancels the save task and writes unsaved changes synchronously.

## Public API
None.

## Protocol
None.

## Data and files
| File | Format | Notes |
|---|---|---|
| `plugins/ChatFixPlugin/config.yml` | YAML | `settings.*` keys; changed by hand or by `/chatfix` commands |
| `plugins/ChatFixPlugin/chatdata.yml` | YAML, `version: 2` | per-player overrides |

`chatdata.yml` format:

```yaml
version: 2
players:
  <uuid>:
    name: Steve                 # last known name, used by /chatfix offline
    modes:
      local:                    # local | world | global
        prefix: "<gold>[VIP] </gold><white><player>: "   # MiniMessage; absent = default "<player>: "
        postfix: ""             # MiniMessage; absent = none
        enabled: false          # absent = value from config.yml
        radius-blocks: 20.0     # absent = value from config.yml; not used by global
pending:                        # settings for names that have not joined yet
  <lower-case-name>:
    name: Alex
    modes: {}
```

Rules:
- Absent keys mean "use the default"; an empty mode section is not written.
- There is no migration from versions before 2.0.0. A file with a higher `version` is read with a warning and unknown fields are ignored.
- An unreadable file is moved to `chatdata.yml.corrupt` and the plugin starts with empty data.
- Invalid values (wrong type, radius out of range, text longer than 512 characters, bad names) are skipped with a warning naming the YAML path.
- Writes are atomic (temp file + move). Each snapshot carries a version; a snapshot older than the last written one is dropped, so a late async write can never overwrite newer data.
- When a player joins, `pending.<name>` is merged into `players.<uuid>` (fields of the pending entry win) and removed.

## Conventions and constraints
- The chat event is never taken away from other plugins: it is cancelled only when a message is not delivered at all (empty text, disabled mode with feedback). Viewers are only removed from the audience the event already has, so ignore lists and mutes of other plugins keep working, and the console stays a viewer. Plugins that observe the event (logging, bridges) see the cleaned text, without the prefix and the hidden fragments. The renderer is replaced, so formatting set by other plugins is not used; messages are rendered as unsigned content and cannot be reported. The work is split over two events because `[item]`, `[inv]` and the radius read players and inventories, which is allowed on the main thread only.
- Message text from players is inserted with `Placeholder.unparsed("message", ...)`; it is never parsed as MiniMessage or legacy codes. Only prefix and postfix are parsed, and only administrators can set them.
- Prefix and postfix are parsed together with the message template (`prefix + <message> + postfix`), so an unclosed tag such as `<gray>` in a prefix also colors the message. The tags `<player>` and `<message>` are available in prefixes and postfixes.
- Recipients for whom `Player#canSee(sender)` is `false` (vanished sender) get nothing.
- Hidden fragments `{text}` are removed for recipients without `chatfix.seehidden`; the sender and the console always see them.
- `[item]` and `[inv]` are captured once per message and replaced per recipient (hover texts use the recipient's language). The `[inv]` click callback stays valid for 30 minutes and keeps a copy of 54 items per message.
- When a mode is disabled and `settings.feedback-enabled` is `false`, the whole raw message (including `!` / `!!`) is sent to local chat; if local chat is disabled too, the message is dropped.
- Radius limits: local `1..1000000`, world `0..1000000` (`0` = whole world), in blocks. Constants: `ChatMode.MAX_RADIUS_BLOCKS`, `ChatProfile.MAX_FORMAT_LENGTH` (512).
- `SettingsManager.update` calls `saveConfig()`; Paper keeps the comments of `config.yml`. Keep the default values in `ChatFixSettings` identical to `config.yml`.
- The command tree is built from `ChatMode` and `ChatFixCommand.Param`: adding a mode or a parameter there extends `set` and `offline` automatically (and `Lang`, `ChatFixSettings`, `ChatDataStore` must be extended too).
- Documentation (`README.md`, `MODRINTH.md`) must change in the same commit as `plugin.yml`, `config.yml` and the command tree.

## License
Not specified.
