<div align="center">

<img src=".github/icon.png" width="96" height="96" alt="">

# BoundPack

A personal backpack for Minecraft servers (Paper / Purpur), stored with each player's own data

[![build](https://img.shields.io/github/actions/workflow/status/AxAce67/BoundPack/ci.yml?branch=main&label=build)](https://github.com/AxAce67/BoundPack/actions/workflows/ci.yml) [![license](https://img.shields.io/github/license/AxAce67/BoundPack)](LICENSE)<br>
![Minecraft](https://img.shields.io/badge/Minecraft-1.20.6%E2%80%9326.3-62B47A) ![server](https://img.shields.io/badge/server-Paper%20%7C%20Purpur-1E88E5) ![Java](https://img.shields.io/badge/Java-21%2B-E76F00)

**English** | [日本語](README.ja.md)

</div>

Every player gets a chest-like backpack. Open it with `/bp` or with the backpack item (a bundle), and move
items in and out like a chest.

- Size from 1 to 6 rows and up to 10 pages, per permission or bought with `/bp upgrade`
- `/bp sort` merges and sorts the contents over all pages
- The contents are saved **in the player's own data**, together with the inventory. A crash rolls both back
  together, so items cannot be duplicated between them, and there is no database to set up.
- Inventory sync plugins that copy player data between servers carry the backpack along
- The backpack item cannot be dropped or stored and is kept on death; copies of it are worthless,
  because the contents belong to the player
- The item is a bundle on 1.21.2 and newer (a chest before), and can be crafted:
  leather all around, string on top, a chest in the middle. The bundle never stores items itself.
- Optional auto-pickup: items that do not fit into a full inventory go into the backpack (`/bp pickup`)
- Items you choose (and optionally shulker boxes) can be kept out
- On death: keep the contents, or drop them with the other items. Other plugins can take them via
  `BackpackDeathDropEvent` (for example a graves plugin)
- Can be kept closed in chosen worlds and for a few seconds after fighting another player
- Resource pack friendly: custom model data, and item models from 1.21.4
- English and Japanese, per player

## Requirements

- Paper 1.20.6 – 26.x, or a fork such as Purpur. Spigot and Folia are not supported.
- Java 21 or newer

## Several servers (HuskSync)

The backpack is part of the player data, so [HuskSync](https://william278.net/project/husksync) carries it
between servers with no extra setup, as long as `persistent_data` is enabled in HuskSync's
`synchronization.features` (it is by default). BoundPack loads before HuskSync and saves on quit before
HuskSync takes its snapshot.

Tested with HuskSync 4.1.0 on two servers: the contents follow the player, nothing is lost or duplicated when
leaving right after a change, and killing a server rolls the inventory and the backpack back together.
Run it yourself with `scripts/husksync-test.sh` (needs Docker and your HuskSync jar).

## Commands

| Command | Permission | |
|---|---|---|
| `/bp` | `boundpack.use` | Open your backpack |
| `/bp pickup [on\|off]` | `boundpack.use` | Auto-pickup into the backpack (off by default) |
| `/bp sort` | `boundpack.use` | Sort the backpack |
| `/bp upgrade [confirm]` | `boundpack.use` | Show or buy the next size, when upgrades are on |
| `/bp give [player]` | `boundpack.admin` | Give the backpack item |
| `/bp open <player>` | `boundpack.admin` | Open an online player's backpack |
| `/bp reload` | `boundpack.admin` | Reload config and messages |

`boundpack.use` is granted to everyone, `boundpack.admin` to operators. `boundpack.rows.1` …
`boundpack.rows.6` and `boundpack.pages.2` … `boundpack.pages.10` give that many rows or pages (the largest
wins; nobody has them by default). When a player loses rows or pages, the items in them are kept and come
back with them.

## Configuration

```yaml
language: auto              # auto (each player's game language), en, ja

backpack:
  title: "<dark_gray>Backpack"
  pages: 1                  # 1-10; with more, a page shows up to 5 rows and a row of page buttons
  rows: 3                   # 1-6
  open-command: true        # false: only the backpack item opens it
  blocked-items: []         # e.g. [ENDER_CHEST]
  allow-shulker-boxes: true
  on-death: keep            # keep, or drop (nothing drops with keepInventory)
  sounds: true
  disabled-worlds: []
  combat-seconds: 0         # no opening this long after fighting another player

item:
  enabled: true
  material: BUNDLE          # any item; bundles need 1.21.2+ (CHEST before)
  name: "<gold>Backpack <gray>(Right click)"
  lore: ["<gray>Your personal storage"]
  give-on-join: false
  locked: true              # cannot be dropped, stored or lost on death
  custom-model-data: 0      # for resource packs
  model: ""                 # item model, 1.21.4+, e.g. "mypack:backpack"

recipe:
  enabled: true
  shape: ["LSL", "LCL", "LLL"]
  ingredients: {L: LEATHER, S: STRING, C: CHEST}

auto-pickup:
  allowed: true
  default: false            # players turn it on with /bp pickup

upgrades:                   # /bp upgrade
  enabled: false
  steps:
    - {rows: 4, levels: 10, items: ["IRON_INGOT:16"]}
    - {rows: 5, levels: 20, items: ["GOLD_INGOT:16"]}
    - {rows: 6, levels: 30, items: ["DIAMOND:8"]}
```

To change messages, create `plugins/BoundPack/lang/messages_en.properties` (or `messages_ja`) with only
the keys you want to change. The keys are in [messages.properties](src/main/resources/lang/messages.properties).

## How it stays safe

- One live inventory per backpack: the owner and an admin looking at it at the same time share it, so an
  item can only be taken once.
- Changes are written to the player data at the start of the next tick, before the server's next autosave,
  and on close, quit, death and shutdown.
- If stored items cannot be read (for example after a downgrade), the backpack is not opened and nothing is
  overwritten.

These are tested with a bot on real servers in CI: saving, blocked items, no duplication after killing the
server, two viewers and death drops.

## Building

```bash
./gradlew build                         # jar in build/libs, runs the unit tests
./gradlew runServer                     # test server
scripts/e2e-test.sh 1.20.6 1.21.11      # bot test on real servers (needs Node.js)
HUSKSYNC_JAR=... scripts/husksync-test.sh 1.21.11   # two servers with HuskSync (needs Docker)
```

## License

[MIT](LICENSE)
