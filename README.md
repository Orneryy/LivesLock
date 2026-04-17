# LivesLock

LivesLock is a Paper plugin for Minecraft that turns death into a limited-life survival system. Players have a configurable number of lives, are moved into spectator mode when they run out, and can only return through a ritual revival system built around custom items, altar automation, and a large desolation effect.

The plugin is built for modern Paper servers, uses Adventure/MiniMessage for polished presentation, supports per-player localization, and includes an in-game admin console for live configuration without a server restart.

## How It Works

By default, each player starts with three lives. Every death removes one life. When a player reaches zero remaining lives, LivesLock locks them into spectator mode and updates their presentation state across chat, titles, tab list, and overhead name display.

Eliminated players can be revived with a `Revive Star` at a valid `Mourning Altar`. Rituals run through a boss-bar driven sequence with particles, sounds, titles, and terrain corruption. The scar left by the ritual is intentionally persistent and must be restored manually by an admin if you want the area cleaned up.

## Real Features

- Configurable life limit, warning threshold, spectator lock delay, and plugin-wide enable toggle
- Automatic spectator lock when a player runs out of lives
- Remaining-life display in the player list and above player heads
- Cyan godmode display that hides the life count while active
- Custom death broadcast messages and global death sounds
- Global eliminated and revived titles
- In-game admin GUI for gameplay, revival, player, message, sound, testing, and memorial controls
- Live in-game editing for messages, titles, and sounds without a server restart
- Per-player language selection with `en_us` and `pt_br`
- Optional PlaceholderAPI support for text rendering and placeholders
- Custom `Revive Star` item and crafting recipe
- Recipe-book unlock for the revive recipe when a player obtains a Nether Star
- Automatic altar creation with the craftable `Mourning Core`
- Survival-friendly altar placement flow with space validation, particle preview, and chat confirmation
- Admin altar generation command with optional forced placement
- Revive selection GUI with admin-only ritual test controls
- Ritual preview and other solo-preview flows for testing
- Organic altar-origin terrain desolation instead of a simple square clear
- Persistent ritual scars with manual restoration commands
- Guide books split into admin and player versions
- Memorial book for elimination and revival history
- Spectator chat formatting for eliminated players
- YAML-backed player data persistence

## Commands

Primary command: `/lifelock`

- `/lifelock`
  - Opens the admin GUI for admins, or shows personal status for regular players
- `/lifelock gui`
  - Opens the admin GUI
- `/lifelock status [player]`
  - Shows current death/life status
- `/lifelock language <en_us|pt_br>`
  - Sets your own language
- `/lifelock language <player> <en_us|pt_br>`
  - Admin command to set another player's language
- `/lifelock reload`
  - Reloads config, language files, GUI state, and online player state
- `/lifelock reset <player>`
  - Resets a player's deaths and elimination state
- `/lifelock set <player> <deaths>`
  - Sets exact recorded deaths
- `/lifelock add <player> <amount>`
  - Adds recorded deaths
- `/lifelock godmode <player>`
  - Toggles godmode for a player
- `/lifelock toggle`
  - Enables or disables the plugin logic
- `/lifelock giverevive [player] [amount]`
  - Gives Revive Star items
- `/lifelock altarcore [player] [amount]`
  - Gives Mourning Core items
- `/lifelock buildaltar [force]`
  - Builds the altar at the targeted location for admins
- `/lifelock testrevive [player]`
  - Runs a test ritual on a nearby altar
- `/lifelock guide <admin|player> [player]`
  - Gives the admin or player guide book
- `/lifelock preview <all|warning|lastlife|death|eliminated|revived|ritual>`
  - Plays preview flows for solo testing
- `/lifelock restorealtar [all]`
  - Restores the nearest stored scar, or every stored scar for the current session
- `/lifelock memorial [player]`
  - Gives the memorial book, optionally focused on one player

## Permissions

- `lifelock.admin`
  - Access to admin commands and the in-game config GUI
- `lifelock.bypass`
  - Bypasses life tracking and spectator locking

## Supported Versions

- Paper `1.21.11-R0.1-SNAPSHOT`
- Java `21`

Optional dependency:

- PlaceholderAPI `2.11.7+`

## Crafting and Gameplay Items

### Revive Star

Recipe:

```text
N G N
  S
  A
```

- `N` = Netherite Ingot
- `G` = Ghast Tear
- `S` = Nether Star
- `A` = Enchanted Golden Apple

### Mourning Core

Recipe:

```text
C G C
G D G
C G C
```

- `C` = Crying Obsidian
- `G` = Gold Ingot
- `D` = Diamond

The Mourning Core is the survival-friendly altar builder. Right-click solid ground with it, review the preview, then confirm in chat to generate the altar automatically if there is enough space.

## Installation

1. Build the plugin with Maven:

   ```bash
   mvn -DskipTests package
   ```

2. Place the generated jar from `target/` into your server's `plugins/` folder.
3. Optional: install PlaceholderAPI if you want PlaceholderAPI placeholders rendered inside messages and GUI text.
4. Start the server.
5. Adjust `config.yml`, language files, or use `/lifelock gui` for live configuration.

## Important Usage Notes

- Test and preview rituals also generate persistent scars. They do not auto-clean themselves.
- Scar restoration data is kept in memory for the current server session. If the server restarts before you run `/lifelock restorealtar`, that restore snapshot is gone.
- The altar automation flow is the intended player-facing way to create an altar. The admin guide documents the exact operational controls; the player guide only gives discovery-oriented hints.
- The plugin ships with `en_us` and `pt_br`, and players can switch language individually.
- PlaceholderAPI is optional. The plugin still works without it.

## Build

```bash
mvn -DskipTests package
```

The packaged jar is created in `target/`.
