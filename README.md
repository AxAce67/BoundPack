<div align="center">

<img src=".github/icon.png" width="96" height="96" alt="">

# BoundPack

Adds a backpack for carrying more items (Minecraft plugin, Paper / Purpur)

[![build](https://img.shields.io/github/actions/workflow/status/AxAce67/BoundPack/ci.yml?branch=main&label=build)](https://github.com/AxAce67/BoundPack/actions/workflows/ci.yml) [![release](https://img.shields.io/github/v/release/AxAce67/BoundPack?include_prereleases&label=release)](https://github.com/AxAce67/BoundPack/releases) [![license](https://img.shields.io/github/license/AxAce67/BoundPack)](LICENSE)<br>
![Minecraft](https://img.shields.io/badge/Minecraft-1.20.6%E2%80%9326.3-62B47A) ![server](https://img.shields.io/badge/server-Paper%20%7C%20Purpur-1E88E5) ![Java](https://img.shields.io/badge/Java-21%2B-E76F00)

**English** | [日本語](README.ja.md)

</div>

Download: [CraftShelf](https://shelf.aki.sh/en/p/boundpack) · [GitHub Releases](https://github.com/AxAce67/BoundPack/releases)

When your inventory fills up halfway through a mining trip, type `/bp` to open your backpack. Move items in and out just as you would with a chest.

<img src=".github/images/en/menu.jpg" width="100%" alt="A backpack">

## Features

- Backpacks start with three rows. Use permissions to give individual players up to six rows on one page or up to ten pages of five rows each
- Players can also pay experience levels and items to make theirs larger (off by default)
- The contents are saved in the same place as the inventory. After a crash both go back to the same moment, so items are not duplicated. No database needed
- When the inventory is full, items you pick up can go into the backpack. Each player switches this with `/bp pickup`
- `/bp find diamond` tells you which page an item is on. `/bp sort` sorts all pages at once, and `/bp sort auto` does so each time the backpack is opened
- Keep the contents on death, or drop them. If they drop and you also use [BoundGrave](https://github.com/AxAce67/BoundGrave), they go into the grave
- Choose items that cannot be put in, and worlds where the backpack stays closed
- With [HuskSync](https://william278.net/project/husksync), the contents stay the same when a player moves to another server

## Getting started

1. Put the jar in `plugins/` and start the server. Everyone can now use `/bp`.
2. To open it from an item as well, craft one: a chest in the middle, string above it, and leather in the other 7 slots. Admins can also hand it out with `/bp give <player>`.
3. Change the size and other settings in `plugins/BoundPack/config.yml`, then run `/bp reload`.

Storage belongs to the player. If the backpack item goes missing, open the same storage with `/bp`. Copies of the item all open that same backpack.

### Move ore to another page

If your pack has multiple pages, move the diamonds into your inventory, switch pages with the arrow, then put them back. If you know the page number, open it directly with a command like `/bp 2`.

To find them later, hold another diamond, run `/bp find` and click a page number in the results.

![Moving diamonds to the next page](docs/images/transfer-en.gif)

### Pick up diamonds with a full inventory

Run `/bp pickup on` and pick up five diamonds with a full inventory. Run `/bp find diamond` before and after to see the count in the backpack go from 23 to 28.

Open `/bp` to see the five diamonds in the existing stack. Use `/bp pickup off` to stop sending pickups to the backpack.

<details>
<summary>Watch · Pick up diamonds with a full inventory</summary>

![Five diamonds join a stack of 23 while every inventory slot is full](docs/images/auto-en.gif)

</details>

### Add a fifth row

If your admin has enabled upgrades, `/bp upgrade` shows the next size and its cost. Here, `/bp upgrade confirm` spends 20 levels and 16 gold ingots to expand the backpack from four rows to five.

Backpacks start with three rows and paid upgrades are off by default. This server has `upgrades.enabled` turned on. Reopen `/bp` to see the extra row.

<details>
<summary>Watch · Add a fifth row</summary>

![The upgrade costs 20 levels and 16 gold ingots on this server](docs/images/upgrade-en.gif)

</details>

## Commands and permissions

| Command | Permission | |
|---|---|---|
| `/bp` | `boundpack.use` | Open your backpack |
| `/bp <number>` | `boundpack.use` | Open that page |
| `/bp find <item>` | `boundpack.use` | Find the page an item is on. Without a name: the kind you hold in your hand |
| `/bp recover` | `boundpack.use` | Close the backpack first. Move hidden stacks into empty slots after a size change. Excess stacks stay where they are. |
| `/bp sort` | `boundpack.use` | Sort it |
| `/bp sort auto [on\|off]` | `boundpack.use` | Whether it is sorted each time it is opened (off by default) |
| `/bp pickup [on\|off]` | `boundpack.use` | Whether items you pick up go into the backpack (off by default) |
| `/bp upgrade [confirm]` | `boundpack.use` | See the next size and what it costs. `confirm` buys it |
| `/bp give [player]` | `boundpack.admin` | Hand out the backpack item |
| `/bp open <player>` | `boundpack.admin` | Open the backpack of someone who is online |
| `/bp reload` | `boundpack.admin` | Read the settings and messages again |

Everyone has `boundpack.use`, and operators have `boundpack.admin`.

The size permissions are `boundpack.rows.1` to `boundpack.rows.6` and `boundpack.pages.2` to `boundpack.pages.10`. If a player has
several, the largest counts. Nobody has them by default. If a backpack gets smaller later, the items that no longer fit are kept and
come back when it grows again.

## Configuration

These are in `plugins/BoundPack/config.yml`, with comments.

| Option | Default | |
|---|---|---|
| `language` | `auto` | Language of the messages. `auto` is the language of each player's game |
| `update-check` | `true` | Tell admins and the console when a new version is out |
| `backpack.rows` | `3` | Rows (1 to 6) |
| `backpack.pages` | `1` | Pages (1 to 10). From 2, a page has at most 5 rows |
| `backpack.open-command` | `true` | With `false`, only the item opens it |
| `backpack.blocked-items` | none | Items that cannot be put in, e.g. `[ENDER_CHEST]` |
| `backpack.allow-shulker-boxes` | `true` | Whether shulker boxes can be put in |
| `backpack.on-death` | `keep` | On death, `keep` the contents or `drop` them. Nothing drops with keepInventory |
| `backpack.disabled-worlds` | none | Worlds where it cannot be opened |
| `backpack.combat-seconds` | `0` | Seconds it stays closed after fighting another player |
| `backpack.title`, `backpack.sounds` | | Title of the screen (empty: in each player's language), and whether it makes sounds |
| `item.enabled` | `true` | Whether there is a backpack item |
| `item.material` | `BUNDLE` | Type of the item. A chest on servers older than 1.21.2 |
| `item.name`, `item.lore` | | Name and description of the item. In each player's language if you do not set them |
| `item.give-on-join` | `false` | Give it to players who join without one |
| `item.locked` | `true` | It cannot be dropped, stored or lost on death |
| `item.custom-model-data`, `item.model` | none | For a look from a resource pack. `model` needs 1.21.4 |
| `recipe` | leather, string, chest | How to craft it. `enabled: false` turns this off |
| `auto-pickup.allowed` | `true` | Whether `/bp pickup` can be used |
| `auto-pickup.default` | `false` | For players who have not chosen yet |
| `auto-sort.allowed` | `true` | Whether `/bp sort auto` can be used |
| `auto-sort.default` | `false` | For players who have not chosen yet |
| `search.japanese-names` | `true` | Search by Japanese names too. They are downloaded from Mojang the first time somebody searches in Japanese |
| `upgrades` | off | The steps of `/bp upgrade`, with their levels and items |

To change messages, create `plugins/BoundPack/lang/messages_en.properties` with only the ones you want to change.
They are listed in [messages.properties](src/main/resources/lang/messages.properties).

## Several servers

The contents are part of the player data, so HuskSync carries them along. `persistent_data` has to be on in HuskSync's
`synchronization.features`, which it is by default.

Checked with HuskSync 4.1.0 on two servers:

- The contents move with the player
- Leaving right after a change neither loses nor duplicates anything
- After killing a server, the inventory and the backpack go back to the same moment

## Why items are not duplicated

- The owner and an admin who open it at the same time see the same screen, so an item can only be taken once.
- A change is written to the player data at the start of the next tick, before the server's autosave.
- If the saved contents cannot be read, the backpack stays closed and nothing is overwritten. This can happen after going back to an older version.

Every change to the code is tried on real servers with bots.

## For other plugins

`BackpackDeathDropEvent` hands over the contents that drop on death, for example to a graves plugin.

## Requirements

- Paper 1.20.6 to 26.3, or a fork such as Purpur. It does not run on Spigot or Folia
- Java 21 or newer
- Messages are in English and Japanese, in the language of each player's game
- Downloads the Japanese item names from Mojang the first time somebody searches in Japanese (about 1 MB, once per Minecraft version). To turn it off, set `search.japanese-names: false`
- Sends anonymous usage statistics (server version, number of players and the like) to [bStats](https://bstats.org). To turn it off, set `enabled: false` in `plugins/bStats/config.yml`
- Asks [CraftShelf](https://shelf.aki.sh) twice a day whether a new version is out. It sends only the versions of this plugin and of Minecraft. To turn it off, set `update-check: false` in `config.yml`

## Building

```bash
./gradlew build                         # jar in build/libs, runs the unit tests
./gradlew runServer                     # test server
scripts/e2e-test.sh 1.20.6 1.21.11      # bots on real servers (needs Node.js)
HUSKSYNC_JAR=... scripts/husksync-test.sh 1.21.11   # two servers with HuskSync (needs Docker)
```

## License

[MIT](LICENSE)
