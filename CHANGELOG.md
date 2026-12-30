# Changelog

All notable changes to this project are documented here. Versions follow
[Semantic Versioning](https://semver.org/).

## 0.4.3 - 2026-12-30

### Fixed

- Included the bStats license in the plugin jar

## 0.4.2 - 2026-12-30

Start the server once with your existing upgrade settings before editing the steps. Include `plugins/BoundPack/legacy-upgrade-rows.txt` in your backups.

### Fixed

- Editing the upgrade list could change the number of rows players had already bought
- The upgrade screen could offer six storage rows on a page with room for only five
- Invalid item costs could let players buy an upgrade for less than intended

## 0.4.1 - 2026-12-27

### Fixed

- The backpack item showed a bundle's own text, which said it was empty. Items that players already have keep it until they get a new one

## 0.4.0 - 2026-12-25

### Added

- Admins and the console are told when a new version is out, with a link to what changed. `update-check: false` turns that off

## 0.3.1 - 2026-12-25

### Fixed

- `/bp reload` with a mistake in `config.yml` put every setting back to its default

## 0.3.0 - 2026-12-24

### Added

- `/bp find <item>` tells you which pages an item is on, with buttons that open them. Without a name it looks for the kind of item in your hand
- The search knows English and Japanese names and names given on an anvil
- `/bp <number>` opens the backpack at that page
- The Japanese names are downloaded from Mojang (about 1 MB, once per Minecraft version); `search.japanese-names: false` turns that off

## 0.2.0 - 2026-12-24

### Added

- `/bp sort auto` sorts the backpack each time it is opened. It starts off, and each player can switch it on
- `auto-sort` in `config.yml` sets whether that can be used, and whether it starts on
- `/bp upgrade` has a button to buy the next size

### Changed

- New look for the chat: a mark shows whether something worked, and commands can be clicked
- `/bp upgrade` names the items in the language of your game

## 0.1.2 - 2026-12-23

### Changed

- The title of the backpack and the name of its item are in the language of each player's game, unless you set your own

### Fixed

- Opening the backpack while it was already open, for example with a held right click on a slow connection, could duplicate items or lose them
- An item left-clicked onto the backpack bundle went inside it and could not be taken out. Items stuck there come out when the bundle is used or its owner dies
- Auto-pickup took items meant for another player, and items another plugin does not let the player pick up
- With `on-death: drop`, the contents were lost when another plugin kept the inventory by emptying the drops
- Leaving and joining again ended the `combat-seconds` wait
- `/bp upgrade` took payment for a size that a permission or the 5 rows of paged backpacks already covered
- A blocked item could be put into a bundle inside the backpack
- The locked backpack item could be put on armor stands, into other bundles and, with the rest of the hotbar, into shelves
- The backpack item was not given back after a death when the server restarted before the respawn

## 0.1.1 - 2026-12-23

### Added

- Sends anonymous usage statistics to bStats; turn it off in `plugins/bStats/config.yml`

### Fixed

- Auto-pickup deleted the item on the ground when the backpack could not be read
- With `on-death: DROP`, a death cancelled by another plugin emptied the backpack
- Sorting could lose items when a stack was larger than usual

## 0.1.0 - 2026-12-02

First version.

### Added

- Backpack per player, opened with `/bp` or the backpack item; 1–6 rows per permission
- Up to 10 pages per backpack (`backpack.pages`, `boundpack.pages.<n>`)
- Upgrades with `/bp upgrade` for levels and items
- `/bp sort` over all pages
- Auto-pickup into the backpack when the inventory is full (`/bp pickup`, off by default)
- Contents stored in the player's data, saved together with the inventory
- The backpack item is locked: a bundle on 1.21.2 and newer, a chest before
- A crafting recipe for the backpack item, which you can change
- Items and shulker boxes that may not be put in
- Worlds where it cannot be opened, and a wait after a fight
- Keep or drop the contents on death
- Works with HuskSync across servers
- Custom model data and item models (1.21.4+) for resource packs
- Admin commands: give, open another player's backpack, reload
- English and Japanese
