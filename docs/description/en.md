Every player gets a backpack of their own. Type `/bp` or right-click the backpack item to open it. It works like a chest.

![Inside the backpack](../images/backpack.webp)

## How it works

### Open it

![The backpack item](../images/item.webp)

Type `/bp` or right-click the backpack item. It works without the item too.

### Make it larger

![A backpack with 3 pages of 5 rows](../images/pages.webp)

3 rows by default. It can grow to 6 rows, or to 10 pages of 5 rows, and permissions can set the size for each player.

### Find an item

![Results of a search for diamonds](../images/find.webp)

`/bp find diamond` shows how many there are and on which pages. Click a page number to open that page.

## Features

### Sorting

- `/bp sort` sorts all pages at once
- `/bp sort auto` sorts each time the backpack is opened

### Picking items up

- When the inventory is full, items you pick up can go into the backpack
- Each player switches this with `/bp pickup`

### Keeping the contents safe

- The contents are saved in the same place as the inventory. After a crash both go back to the same moment, so items are not duplicated
- Keep the contents on death, or drop them
- No database needed

### What admins can set

- Players can pay levels and items to make theirs larger (off by default)
- Items that cannot be put in, and worlds where the backpack stays closed

### With other plugins

- [BoundGrave](https://shelf.aki.sh/en/p/boundgrave): if the contents drop on death, they go into the grave
- [HuskSync](https://william278.net/project/husksync): the contents stay the same on another server

## Getting started

1. Put the jar in `plugins/` and start the server. Everyone can now use `/bp`.
2. To open it from an item as well, craft one: a chest in the middle, string above it, and leather in the other 7 slots. Admins can also hand it out with `/bp give <player>`.
3. Change the size and other settings in `plugins/BoundPack/config.yml`, then run `/bp reload`.

The contents belong to the player, not to the item. Losing the backpack item does not lose them, and copying it does not copy them.

## Commands

| Command | |
|---|---|
| `/bp` | Open your backpack |
| `/bp find <item>` | Find the page an item is on |
| `/bp sort` | Sort it |
| `/bp sort auto [on\|off]` | Whether it is sorted each time it is opened |
| `/bp pickup [on\|off]` | Whether items you pick up go into the backpack |
| `/bp upgrade` | See the next size and what it costs |
| `/bp give [player]` | Hand out the backpack item (admins) |
| `/bp open <player>` | Open someone else's backpack (admins) |

All permissions and settings are in the [README](https://github.com/AxAce67/BoundPack#readme).

## Troubleshooting

### The backpack item cannot be dropped or put into a chest

That is the default, so that nobody loses it. With `item.locked: false` it can be moved like any other item. The contents belong to the player and are safe even if the item is lost.

### Items are missing after I changed the size

They are not gone. Set the old size again and they are back. With two or more pages, each page has 5 rows at most, so what was in the sixth row is hidden.

### Items I pick up do not go into the backpack

Turn it on with `/bp pickup on`. It only happens while your inventory is full. To turn it on for everyone from the start, set `auto-pickup.default: true`.

### The contents do not go into the grave when I die

By default, they stay in the backpack. To put them into a BoundGrave grave, set `backpack.on-death: drop`.

### Searching for Japanese names does not work

The Japanese item names could not be downloaded. Check that the server can connect to Mojang. After 10 minutes, the next search tries again. Until then, search in English, for example `/bp find diamond`.

## Requirements

- Paper 1.20.6 to 26.3, or a fork such as Purpur. It does not run on Spigot or Folia
- Java 21 or newer
- Messages are in English and Japanese, in the language of each player's game

### Connections to other sites

- Downloads the Japanese item names from Mojang the first time somebody searches in Japanese (about 1 MB, once per Minecraft version). To turn it off, set `search.japanese-names: false`
- Sends anonymous usage statistics (server version, number of players and the like) to [bStats](https://bstats.org). To turn it off, set `enabled: false` in `plugins/bStats/config.yml`
- Asks [CraftShelf](https://shelf.aki.sh) twice a day whether a new version is out. It sends only the versions of this plugin and of Minecraft. To turn it off, set `update-check: false` in `config.yml`

This is a beta. If something is wrong, please report it on [GitHub](https://github.com/AxAce67/BoundPack/issues).
