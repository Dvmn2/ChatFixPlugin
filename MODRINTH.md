# ChatFixPlugin

Paper plugin that splits chat into local, world and global modes. Administrators can give each player their own prefix, postfix, radius and on/off switch per mode.

## Features
- Messages of vanished players reach only players who can see them.
- Three chat modes selected by the start of a message: local (no prefix), world (`!`), global (`!!`).
- Local and world chat have a configurable radius in blocks.
- Per-player prefix and postfix for every mode, written in MiniMessage (`<gold>`, `<#ff8800>`, `<bold>`, ...). Player messages are always plain text, so players cannot colour their own messages.
- Per-player overrides of the radius and of the on/off switch of every mode.
- Settings for players who have never joined (`/chatfix offline`); they apply on the first join.
- Hidden fragments: text in `{braces}` is visible only to the sender and to players with `chatfix.seehidden`.
- `[item]` shows the held item with its tooltip; `[inv]` is a clickable label that opens a read-only snapshot of the sender's inventory.
- Every message is also written to the server console, including hidden fragments.
- Messages in Russian and English.

## Requirements
- Paper 1.21.11, Java 21
- No other plugins are required.

## Installation
1. Put `ChatFixPlugin-<version>.jar` into the `plugins` folder.
2. Start the server; `plugins/ChatFixPlugin/config.yml` is created.
3. Adjust the settings and use `/chatfix reload`, or change them in game with the commands below.

## Commands
`<mode>` is `local`, `world` or `global`. `<param>` is `prefix`, `postfix`, `enabled` or `radius` (`radius` is not available for `global`).

| Command | Permission | Description |
|---|---|---|
| `/chatfix reload` | `chatfix.reload` | Reload `config.yml` |
| `/chatfix set <players> <mode> <param> <value>` | `chatfix.admin` | Change a parameter for online players (selectors such as `@a` work) |
| `/chatfix offline <name> <mode> <param> <value>` | `chatfix.admin` | Change a parameter by player name; works for players who have never joined |
| `/chatfix localradius <blocks>` | `chatfix.admin` | Local chat radius (`1..1000000`) |
| `/chatfix worldradius <blocks>` | `chatfix.admin` | World chat radius (`0..1000000`, `0` = whole world) |
| `/chatfix localchat <on\|off>` | `chatfix.admin` | Enable or disable local chat for everyone |
| `/chatfix worldchat <on\|off>` | `chatfix.admin` | Enable or disable world chat for everyone |
| `/chatfix globalchat <on\|off>` | `chatfix.admin` | Enable or disable global chat for everyone |
| `/chatfix feedback <on\|off>` | `chatfix.admin` | Tell players when they write to a disabled mode |

Values for `set` and `offline`:

| Param | Value |
|---|---|
| `prefix`, `postfix` | MiniMessage text, up to 512 characters; use quotes when it contains spaces; `default` removes the override |
| `enabled` | `true`, `false` or `default` |
| `radius` | number of blocks (local `1..1000000`, world `0..1000000`) or `default` |

Examples:

```text
/chatfix set Steve local prefix "<gold>[VIP]</gold> <white><player>: "
/chatfix set @a world enabled false
/chatfix set Steve local radius 40
/chatfix offline Alex global postfix " <gray>(new)"
/chatfix set Steve local prefix default
```

Without a custom prefix a message looks like `Name: text`. In prefixes and postfixes `<player>` is replaced by the player's name. An empty prefix (`""`) shows the message without a name.

## Permissions
| Permission | Default | Description |
|---|---|---|
| `chatfix.admin` | op | All administrative permissions (includes `chatfix.reload` and `chatfix.seehidden`); use all `/chatfix` subcommands except `reload` |
| `chatfix.reload` | op | Use `/chatfix reload` |
| `chatfix.seehidden` | op | See `{hidden}` fragments of other players' messages |
| `chatfix.item` | everyone | Use `[item]` in chat |
| `chatfix.inv` | everyone | Use `[inv]` in chat |

## Configuration
File: `plugins/ChatFixPlugin/config.yml`

| Key | Type | Default | Range | Description |
|---|---|---|---|---|
| `settings.language` | string | `auto` | `ru`, `en`, `auto` | Message language; `auto` uses the player's client language, the console always gets English |
| `settings.local-chat-enabled` | boolean | `true` | `true`, `false` | Enable local chat (messages without a prefix) |
| `settings.local-radius-blocks` | number | `15.0` | `1..1000000` | Local chat radius in blocks |
| `settings.world-chat-enabled` | boolean | `true` | `true`, `false` | Enable world chat (`!message`) |
| `settings.world-radius-blocks` | number | `0.0` | `0..1000000` | World chat radius in blocks; `0` means the whole world |
| `settings.global-chat-enabled` | boolean | `true` | `true`, `false` | Enable global chat (`!!message`) |
| `settings.feedback-enabled` | boolean | `true` | `true`, `false` | `true`: tell the player the mode is disabled; `false`: send the message to local chat silently |

Typical setup: a chatty roleplay server with a short local range and a world chat limited to 200 blocks.

```yaml
settings:
  language: en
  local-chat-enabled: true
  local-radius-blocks: 12.0
  world-chat-enabled: true
  world-radius-blocks: 200.0
  global-chat-enabled: false
  feedback-enabled: true
```

Invalid values are reported in the console and replaced by the defaults. Most keys can also be changed with the commands above; the file is updated automatically.

## Data
| File | Description |
|---|---|
| `plugins/ChatFixPlugin/config.yml` | Plugin settings |
| `plugins/ChatFixPlugin/chatdata.yml` | Per-player prefixes, postfixes, radii and switches, plus settings waiting for players who have not joined yet |

- Back up by copying both files while the server is running or stopped; `chatdata.yml` is written atomically every 30 seconds after a change and on shutdown.
- To reset one player, run `/chatfix set <player> <mode> <param> default` or delete their section from `chatdata.yml` while the server is stopped.
- To reset all player data, stop the server and delete `chatdata.yml`.
- If `chatdata.yml` cannot be read, it is renamed to `chatdata.yml.corrupt` and the plugin starts with empty data.
- Data of versions before 2.0.0 is not read. Old prefixes written with `&` colour codes must be set again in MiniMessage.

## Companion mod
None.

## Troubleshooting
- **Colours with `&` do not work.** Prefixes and postfixes use MiniMessage, for example `<gold>` instead of `&6`.
- **A prefix with spaces is rejected or cut.** Put the whole value in quotes: `"<gold>[VIP] "`.
- **Another chat plugin does not show its formatting.** ChatFixPlugin replaces the chat format, so formatting set by other plugins on the chat event is not used. Use ChatFixPlugin's prefixes and postfixes instead. Plugins that filter, ignore or log chat keep working.
- **`[item]` or `[inv]` is not replaced.** The sender needs `chatfix.item` or `chatfix.inv`. `[inv]` stops working for a message 30 minutes after it was sent.
- **A player cannot write to a mode.** Check `settings.*-chat-enabled`, the player's own `enabled` override (`/chatfix set <player> <mode> enabled default` removes it) and `settings.feedback-enabled`.
- **Edits to `config.yml` have no effect.** Run `/chatfix reload`.
- **Warnings about `chatdata.yml` at startup.** The console message names the invalid YAML path; the invalid value is ignored and replaced by the default on the next save.

## License
Not specified.

## Русский

Плагин для Paper, который делит чат на локальный, мировой и глобальный режимы. Администратор может задать каждому игроку свой префикс, постфикс, радиус и переключатель для каждого режима.

### Возможности
- Три режима чата, выбираются началом сообщения: локальный (без префикса), мировой (`!`), глобальный (`!!`).
- Радиус локального и мирового чата настраивается в блоках.
- Префикс и постфикс для каждого игрока и режима в формате MiniMessage (`<gold>`, `<#ff8800>`, `<bold>` и т. д.). Сообщения игроков всегда простой текст, поэтому игроки не могут красить свои сообщения.
- Индивидуальные радиус и переключатель включения для каждого режима.
- Настройки для игроков, которые ещё не заходили (`/chatfix offline`); применяются при первом входе.
- Скрытые фрагменты: текст в `{фигурных скобках}` видят только отправитель и игроки с правом `chatfix.seehidden`.
- `[item]` показывает предмет в руке с подсказкой; `[inv]` — кликабельная метка, открывающая снимок инвентаря отправителя только для просмотра.
- Каждое сообщение дублируется в консоль сервера.
- Сообщения на русском и английском.

### Требования
- Paper 1.21.11, Java 21
- Другие плагины не нужны.

### Установка
1. Положите `ChatFixPlugin-<версия>.jar` в папку `plugins`.
2. Запустите сервер; будет создан `plugins/ChatFixPlugin/config.yml`.
3. Измените настройки и выполните `/chatfix reload` либо меняйте их в игре командами ниже.

### Команды
`<mode>` — `local`, `world` или `global`. `<param>` — `prefix`, `postfix`, `enabled` или `radius` (`radius` недоступен для `global`).

| Команда | Право | Описание |
|---|---|---|
| `/chatfix reload` | `chatfix.reload` | Перезагрузить `config.yml` |
| `/chatfix set <players> <mode> <param> <value>` | `chatfix.admin` | Изменить параметр у игроков онлайн (работают селекторы, например `@a`) |
| `/chatfix offline <name> <mode> <param> <value>` | `chatfix.admin` | Изменить параметр по нику, в том числе для игрока, который ещё не заходил |
| `/chatfix localradius <blocks>` | `chatfix.admin` | Радиус локального чата (`1..1000000`) |
| `/chatfix worldradius <blocks>` | `chatfix.admin` | Радиус мирового чата (`0..1000000`, `0` — весь мир) |
| `/chatfix localchat <on\|off>` | `chatfix.admin` | Включить или выключить локальный чат для всех |
| `/chatfix worldchat <on\|off>` | `chatfix.admin` | Включить или выключить мировой чат для всех |
| `/chatfix globalchat <on\|off>` | `chatfix.admin` | Включить или выключить глобальный чат для всех |
| `/chatfix feedback <on\|off>` | `chatfix.admin` | Сообщать игроку, что он пишет в выключенный режим |

Значения для `set` и `offline`:

| Параметр | Значение |
|---|---|
| `prefix`, `postfix` | Текст MiniMessage до 512 символов; если есть пробелы, берите в кавычки; `default` убирает индивидуальное значение |
| `enabled` | `true`, `false` или `default` |
| `radius` | число блоков (local `1..1000000`, world `0..1000000`) или `default` |

Без своего префикса сообщение выглядит как `Ник: текст`. В префиксах и постфиксах `<player>` заменяется ником игрока. Пустой префикс (`""`) показывает сообщение без ника.

### Права
| Право | По умолчанию | Описание |
|---|---|---|
| `chatfix.admin` | op | Все административные права (включает `chatfix.reload` и `chatfix.seehidden`); все подкоманды `/chatfix`, кроме `reload` |
| `chatfix.reload` | op | Команда `/chatfix reload` |
| `chatfix.seehidden` | op | Видеть `{скрытые}` фрагменты чужих сообщений |
| `chatfix.item` | все | Использовать `[item]` в чате |
| `chatfix.inv` | все | Использовать `[inv]` в чате |

### Конфигурация
Файл: `plugins/ChatFixPlugin/config.yml`. Ключи, типы, значения по умолчанию и диапазоны — в таблице раздела Configuration выше. `settings.language` принимает `ru`, `en` или `auto` (язык клиента игрока; консоль всегда получает английский). Неверные значения выводятся в консоль и заменяются значениями по умолчанию. Большинство ключей можно менять командами, файл обновится автоматически.

### Данные
- Файлы: `plugins/ChatFixPlugin/config.yml` (настройки) и `plugins/ChatFixPlugin/chatdata.yml` (индивидуальные настройки игроков и настройки для ещё не заходивших игроков).
- Резервная копия — копирование обоих файлов; `chatdata.yml` записывается атомарно раз в 30 секунд после изменения и при остановке сервера.
- Сбросить одного игрока: `/chatfix set <игрок> <mode> <param> default` или удалить его раздел из `chatdata.yml` при остановленном сервере. Сбросить всех: остановить сервер и удалить `chatdata.yml`.
- Нечитаемый `chatdata.yml` переименовывается в `chatdata.yml.corrupt`, плагин стартует с пустыми данными.
- Данные версий до 2.0.0 не читаются. Старые префиксы с цветовыми кодами `&` нужно задать заново в MiniMessage.

### Парный мод
Нет.

### Решение проблем
- **Цвета через `&` не работают.** Префиксы и постфиксы используют MiniMessage, например `<gold>` вместо `&6`.
- **Префикс с пробелами не принимается.** Возьмите значение целиком в кавычки: `"<gold>[VIP] "`.
- **Другой чат-плагин не применяет оформление.** ChatFixPlugin сам доставляет чат и отменяет исходное событие, поэтому плагины, которые лишь форматируют это событие, обходятся стороной. Используйте префиксы и постфиксы ChatFixPlugin.
- **`[item]` или `[inv]` не заменяется.** Нужно право `chatfix.item` или `chatfix.inv`. Метка `[inv]` перестаёт работать через 30 минут после отправки сообщения.
- **Игрок не может писать в режим.** Проверьте `settings.*-chat-enabled`, индивидуальное значение `enabled` игрока (`/chatfix set <игрок> <mode> enabled default` убирает его) и `settings.feedback-enabled`.
- **Правки `config.yml` не действуют.** Выполните `/chatfix reload`.
- **Предупреждения о `chatdata.yml` при старте.** В сообщении указан путь в YAML; неверное значение игнорируется и заменится значением по умолчанию при следующем сохранении.

### Лицензия
Не указана.
