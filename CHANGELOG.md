# Changelog

All notable changes to this project are documented here. Versions follow
[Semantic Versioning](https://semver.org/).

## Unreleased

## 0.1.0

First version.

- Backpack per player, opened with `/bp` or the backpack item; 1–6 rows per permission
- Contents stored in the player's data, saved together with the inventory
- Locked backpack item: a bundle on 1.21.2+ (a chest before) that never stores items itself
- Crafting recipe for the backpack item, configurable
- Auto-pickup into the backpack when the inventory is full (`/bp pickup`, off by default)
- Blocked items and shulker boxes
- Keep or drop the contents on death; `BackpackDeathDropEvent` for other plugins
- Works with HuskSync across servers (tested with 4.1.0); loads before HuskSync so the backpack is saved
  before HuskSync takes its snapshot on quit
- Admin commands: give, open another player's backpack, reload
- English and Japanese
- Unit tests and a bot test on real servers in CI
