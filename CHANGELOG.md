# Changelog

All notable changes to this mod are documented here.

## [1.13] - 2026-12-22

### New textures
The Dummy, Scoreboard Dummy, Lure Bait and Guidebook items have a brand new look.

### Added
- Operator commands for the Scoreboard Dummy:
  - `/trainingdummy scoreboard global reload` fetches the global leaderboard again right away.
  - `/trainingdummy scoreboard local reset` permanently clears the world's local leaderboard.
  - `/trainingdummy scoreboard local remove <player>` removes one player from the local leaderboard.
- The guidebook is now available in Brazilian Portuguese.

### Changed
- Dummies now snap to the nearest of 8 directions when placed. Sneak while placing to face exactly where you want.
- Shorter, easier to read guidebook texts.

## [1.12] - 2026-12-13

### Added
- Dummy settings: a new gear button in the dummy menu, next to the health "Set" button, opens a settings screen where you can rename the dummy, hide its name, reload its player skin from Mojang, or give it a skin from a local PNG file (64x64).

## [1.11] - 2026-12-08

### Added
- JEI integration: searching the English item names (like "dummy") finds the mod's items in any language.
- A new easter egg that turns dummies into NPCs.

### Changed
- Dummies without a player nickname now wear the mod's own skin instead of Steve. This also applies to the Scoreboard Dummy.
- Portuguese (pt_br): "Dummy" is now translated as "Boneco" in item names and texts.

## [1.10] - 2026-12-07

### Added
- Built-in guidebook. Craft it from a Book and a plain Dummy Spawner.

### Removed
- Removed the GuideMe integration and dependency.

### Changed
- A single block can now hold at most 24 dummies.

### Fixed
- The Scoreboard Dummy now records the full damage of a hit. Weapons that split one swing into several damage instances (for example Apotheosis affixes) were only scoring the biggest instance, so the leaderboard showed less than the on-screen Per Hit number. The number on screen and the one on the board are now always the same.
- A Scoreboard Dummy can no longer be turned into a Jack o' Lantern.
- The Jack o' Lantern despawned when no player was nearby.

## [1.9] - 2026-10-09

### Changed
- The global (cross-server) leaderboard is now **off by default** (`globalLeaderboardEnabled`). With it off the mod makes no network requests at all. The scoreboard dummy's Global tab stays visible and tells players to enable it in the server config.
- When enabled, the only data sent to the leaderboard worker is the player's nickname and the damage of a record-breaking hit (no UUID, inventory, armor, held items, Curios, effects or attributes). The server-side attribute-tampering check and the weapon blacklist still apply; the worker no longer validates attributes.
- The global leaderboard is now fetched on demand (when a player opens the scoreboard dummy's screen and the cached copy is older than `leaderboardRefreshSeconds`) instead of on a timer, so nothing is requested while nobody uses it.
- Submitting a record now takes a single request (was three).
- The mod's network protocol version was bumped: client and server must both run 1.9.

### Fixed
- Leaderboard network requests no longer run on the server thread. A slow or offline worker can no longer stall the server tick; repeated failures log at most one warning every few minutes.

- When the global leaderboard has not loaded yet, a hit no longer claims a provisional rank; it just triggers loading it and the record is confirmed afterwards.
- Connection timeout to the leaderboard worker raised from 5 to 10 seconds.
- On a leaderboard communication error the player now also gets a second message suggesting to check that the mod is up to date on the server and client.

- Every request to the leaderboard worker is now logged with its full URL, outcome and duration (and the exact JSON body for submissions) in the server log.

### New
- New hidden nickname easter egg: Jazarinha (same hurt and placement sounds as JazaraGamer).
- New hidden nickname easter egg: EqisEdu (dies in one hit to the Occultism Iesnium Butcher Knife, with its own death message).
- The Forbidden Butcher Knife (Occultism Extra Spirits) can no longer score leaderboard hits (always blocked, like the Morgan Sword).
- README now has a Privacy section describing exactly what is sent, when, and where.

## [1.8] - 2026-10-02

### Fixed
- Fixed the mod crashing dedicated servers on load.
- Fixed the Scoreboard Dummy's crafting recipe.
- Fixed the #1 leaderboard player always showing the default skin instead of their real one.
- Hidden nickname easter eggs are now case-insensitive, matching the audio ones.
- BrunimNeets and ForeverPlayerG no longer share the same hurt sound.

### New
- 3 new hidden nickname easter eggs with their own hurt sounds: Topiinho, getoxyz, and Le_Rai (3 variants).
- BrunimNeets got 4 new sound variants, replacing the old single one.

### Changed
- Normalized and increased the volume of every sound in the mod.

## [1.7] - 2026-09-22

### New
- Added a Scoreboard Dummy: craft one from a Dummy Spawner + Diamond, and it tracks the single biggest hit landed on it instead of a running total, with both a local (this server) leaderboard and an optional global (cross-server) leaderboard.
- The #1 player on whichever leaderboard is showing gets their real skin rendered next to their name, click and drag it to spin it around.
- Global leaderboard can be turned off entirely from config (globalLeaderboardEnabled, on by default); the local leaderboard keeps working either way.
- A weapon blacklist keeps specific items from ever scoring a leaderboard hit, by exact item ID, by whole mod ("modid:*"), or by a name fragment matched against any item's ID. Every Avaritia and Modern Industrialization item, the Morgan Sword, and anything with "infinity" or "quantum" in its ID are banned by default and can't be overridden; servers can ban more on top from config.
- In-game guide integration: if GuideMe is installed, a Training Dummy Guide item is added with a full walkthrough of the mod, getting started, damage display modes, and Lure Bait, readable straight from GuideMe's book.

## [1.6] - 2026-09-19

### New
- Fire damage now actually affects dummies, they used to be fire-immune, which silently blocked any attack tagged as fire damage too, not just environmental fire.
- The Per Hit display now shows the damage type (Fire/Freezing/Explosive/Lightning/Magic) whenever a hit isn't plain physical damage, including a full breakdown when a single swing lands more than one type at once.
- Damage that can't be attributed to a specific attacking player (some magic mods' indirect/summoned spells never do) is now shown to everyone who's actually hit that dummy in the last 30 seconds, instead of being silently dropped.
- Dummy Spawner and Lure Bait now stack up to 64 (was 16).
- Placing a single loaded Dummy Spawner alone in any crafting grid now "resets" it: keeps the equipment/curios it remembers, but clears its customized health, damage display, and name.
- A couple more hidden nickname easter eggs.

### Changed
- The "Clear Negative Effects" button is now "Clear Effects" and removes every active effect (positive and negative), not just harmful ones.

## [1.5] - 2026-09-12

### New
- Added a few hidden easter eggs, some dummies will play a special hurt sound instead of the usual one.

## [1.4] - 2026-09-11

### New
- New "Per Hit" display option, alongside Total and DPS, shows just the damage of the last hit, without summing or averaging.
- Damage display (Total/DPS/Per Hit) is now a setting on each individual dummy instead of a shared client setting, different dummies can show different metrics, set from that dummy's own inventory screen.
- The loaded spawner item's tooltip now shows a Ctrl-held breakdown of what's actually customized on that dummy (health, damage display, armor, curios).

### Fixed
- Hitting two dummies back and forth no longer mixes their damage totals into one streak, each dummy now tracks its own hits independently.

### Changed
- Removed the global "Display metric" client config option, since it's now set per dummy instead.

## [1.3] - 2026-08-19

### New
- Breaking a dummy now saves its name, configured health, armor and curios onto its own spawner item, placing it back down recreates the dummy just as it was (negative effects are not saved).
- The spawner item can be renamed in an anvil to set the name of the dummy it creates.
- New button in the dummy's inventory to remove negative effects on the spot, instead of waiting for them to run out.
- Lure bait now takes priority over the player, mobs will prefer attacking the dummy even if they're already fighting you.

### Fixed
- The lure bait recipe was broken and didn't work at all.
- Fixed a crash/disconnect that could happen when breaking a dummy that had Curios items equipped.
- The DPS number no longer shows absurd values on the first hit of a streak.
- Multiple hits landing together (a crit plus a bonus hit, for example) now show as a single number instead of several separate lines.

### Changed
- The dummy's hurt sound is now its own, instead of the game's generic one.
- Updated the spawner and bait item icons.

## [1.2] - 2026-08-14

### Novidades
- Suporte à versão 26.1.2 do Minecraft/NeoForge.
- Vida máxima do dummy agora é configurável (inclusive por dummy individual, direto no inventário dele).
- Texto de dano na tela agora tem posição, cor e formatação (separador de milhar) configuráveis.
- Botões no inventário do dummy pra trocar rapidamente entre dano Total/DPS e exibição em Chat/Tela, sem precisar mexer em arquivo de config.

### Correções
- Mobs agora realmente param de atacar quando você tira a isca da mão do dummy.

### Mudanças
- Vida máxima padrão agora é 20 (antes era um valor bem alto).
- Exibição de dano por padrão agora é no chat (antes era na tela).

## [1.1.0] - 2026-08-13

### Fixed
- Multiplayer: joining a server that doesn't have this mod installed no longer fails the connection handshake. The mod's network channels are now marked optional, so you connect fine and simply lose access to the mod's features on that server.
- Removing the dummy (hitting it with a Stick) no longer deletes its equipped items. Armor, held items, and Curios accessories are now dropped on the ground, along with a Dummy spawner item for the dummy itself.
- Shift-clicking an item from your inventory into the dummy's screen now prioritizes Curios slots first, then armor, then hands, instead of always preferring the main hand.
- Fixed a crash (NPE from the Relics mod's Piglin Mask) when removing an item from the dummy's hand, caused by the dummy missing several attributes (attack speed, luck, mining-related, etc.) that other mods assume any living entity has. The dummy's attribute set now mirrors a real player's.
- Fixed a Curios inventory crash ("Slot X not in valid range") that could happen after a relic granting extra Curios slots was removed mid-session.
- Lure Bait no longer attracts naturally passive/neutral mobs (bees, wolves, foxes), only genuinely hostile mobs are affected now.
- Lure Bait now works reliably against "brain"-based hostile mobs (Piglins, Piglin Brutes, Breezes, etc.), which mostly ignored the old targeting logic. Piglins/Piglin Brutes specifically no longer target-then-immediately-forget the dummy in a loop, they're now made "angry" at it the same way vanilla does when they're actually hurt, which is the only channel they honor outside their normal target whitelist.
  - Note: Phantoms remain untargetable by the bait, their attack AI is hardcoded in vanilla to only ever go after a real Player, with no clean way to override it.
- Installed the correct NeoForge build of JEI for dev testing (was accidentally pulling the Fabric build via an ambiguous Modrinth version number).

### Added
- Dedicated "Training Dummy" creative-mode tab for the mod's items, instead of dumping them into the vanilla Combat tab.
- Tooltip on Lure Bait explaining what it's for (matching the existing Dummy spawner tooltip).

### Changed
- JEI added as a dev-only test dependency so item/recipe tooltips can be checked during development.
