# Changelog

All notable changes to this project are documented here. Versions follow
[Semantic Versioning](https://semver.org/).

## 0.3.1 - 2026-12-25

- Fixed: `/bp reload` with a mistake in `config.yml` put every setting back to its default. Now the settings stay as
  they were, and the console says where the mistake is

## 0.3.0 - 2026-12-24

- `/bp find <item>` tells you which pages an item is on, with buttons that open them. It knows English and Japanese
  names and names given on an anvil. Without a name it looks for the kind of item in your hand
- `/bp <number>` opens the backpack at that page
- For Japanese names, the first search in Japanese downloads them from Mojang (about 1 MB, once per Minecraft version).
  `search.japanese-names: false` turns that off

## 0.2.0 - 2026-12-24

- New look for the chat: a mark shows whether something worked, lists and help are easier to read, and commands can be clicked
- `/bp upgrade` has a button to buy the next size, and names the items in the language of the game
- `/bp sort auto` sorts the backpack each time it is opened. Each player switches it on or off; `auto-sort` in `config.yml` sets whether it can be used and whether it starts on (it starts off)
- Messages you changed in `lang/` keep working

## 0.1.2 - 2026-12-23

- The title of the backpack and the name of its item are in the language of each player's game, unless you set your own in `config.yml`
- Fixed: opening the backpack while it was already open, for example with a held right click on a slow connection, could duplicate items or lose them
- Fixed: a left click with an item on the backpack bundle put the item inside it, where it could not be taken out. Items already stuck there come out when the bundle is used or its owner dies
- Fixed: auto-pickup took items meant for another player, and items another plugin does not let the player pick up
- Fixed: with `on-death: drop`, the contents were lost when another plugin kept the inventory by emptying the drops
- Fixed: leaving and joining again ended the `combat-seconds` wait
- Fixed: `/bp upgrade` took payment for a size that a permission or the 5 rows of paged backpacks already covered
- Fixed: a blocked item could be put into a bundle inside the backpack
- Fixed: the locked backpack item could be put on armor stands, into other bundles and, with the rest of the hotbar, into shelves
- Fixed: the backpack item was not given back after a death when the server restarted before the respawn

## 0.1.1 - 2026-12-23

- Sends anonymous usage statistics to bStats; turn it off in `plugins/bStats/config.yml`
- Fixed: auto-pickup deleted the item on the ground when the backpack could not be read
- Fixed: with `on-death: DROP`, a death cancelled by another plugin emptied the backpack
- Fixed: sorting could lose items when a stack was larger than usual

## 0.1.0 - 2026-12-02

First version.

- Backpack per player, opened with `/bp` or the backpack item; 1–6 rows per permission
- Contents stored in the player's data, saved together with the inventory
- Locked backpack item: a bundle on 1.21.2+ (a chest before) that never stores items itself
- Crafting recipe for the backpack item, configurable
- Auto-pickup into the backpack when the inventory is full (`/bp pickup`, off by default)
- Blocked items and shulker boxes
- Up to 10 pages per backpack (`backpack.pages`, `boundpack.pages.<n>`); the save format keeps reading
  backpacks saved before pages
- Upgrades with `/bp upgrade` for levels and items
- `/bp sort` over all pages
- Disabled worlds and a combat cooldown
- Custom model data and item models (1.21.4+) for resource packs
- Keep or drop the contents on death; `BackpackDeathDropEvent` for other plugins
- Works with HuskSync across servers (tested with 4.1.0); loads before HuskSync so the backpack is saved
  before HuskSync takes its snapshot on quit
- Admin commands: give, open another player's backpack, reload
- English and Japanese
- Unit tests and a bot test on real servers in CI
