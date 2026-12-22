![Training Dummy](docs/title.png)

*A combat dummy you can dress up, rename and hit as hard as you want.*

[Download on CurseForge](https://www.curseforge.com/minecraft/mc-mods/training-dummy)

![Training Dummy standing in a training yard](docs/banner.png)

---

## About

Training Dummy adds a stationary target for testing weapons, armor and builds. Every hit shows how much damage you dealt, the dummy can wear any gear and any player's skin, and it never dies, so you can keep hitting it for as long as you need. The Scoreboard Dummy keeps a leaderboard of the biggest hits landed on your server.

---

## Features

### Damage readout

Every hit shows the damage you dealt, on your screen above the XP bar or in chat. Each dummy has its own display mode, picked from its menu:

* Total adds up a combo and starts over after a few seconds without hits.
* DPS shows your damage per second over the combo.
* Per Hit shows the last hit alone, with its damage type (fire, freezing, explosive, lightning or magic) when it isn't plain physical damage.

Several damage instances from one swing, like a crit plus an enchantment bonus or an Apotheosis affix, are added into a single number. Spells from magic mods that don't credit a player still show up, for everyone who hit that dummy in the last 30 seconds.

### Gear and settings

Right-click a dummy with a Stick to open its menu. It has slots for armor, main hand and offhand, plus accessory slots when [Curios API](https://www.curseforge.com/minecraft/mc-mods/curios) is installed. The same menu sets the dummy's max health, switches the readout between Total, DPS and Per Hit and between screen and chat, and has a Clear Effects button that removes every effect on the dummy.

The gear button opens the dummy's settings, where you can rename it, hide its name, reload the player skin or use a skin from a PNG file on your computer. Everyone on the server sees that skin.

![The dummy's menu with armor, hand and Curios slots](docs/menu.jpg)

### Real player skins

Rename a dummy with a Name Tag, or in its settings, and it wears that Minecraft account's skin, with slim or wide arms. Without a player name it wears its own skin.

![The default dummy next to one renamed to Topiinho, wearing that player's skin](docs/skin.jpg)

### Built to stay put

Hits never kill the dummy, and only a Stick can remove it. The spawner it drops remembers its name, skin, health, display mode, armor and accessories, so placing it again brings back the same dummy. Rename a spawner in an anvil to name the dummy before placing it, or put a loaded spawner alone in a crafting grid to clear everything except the gear.

### Lure Bait

Put Lure Bait in a dummy's main hand and hostile mobs nearby (32 blocks by default) go after the dummy, even if they were already fighting you. Handy for testing mob AI or recording combat footage.

### Scoreboard Dummy

This dummy records the single biggest hit each player lands on it. Right-click it with a Stick to see the top 10, with the first place player's skin standing next to the list (click and drag to spin it). The board belongs to your world or server. Server owners can also turn on a global leaderboard shared by every server running the same modpack.

Some weapons are blocked from scoring because they would break the board, such as Avaritia and Modern Industrialization items, and servers can add their own entries to the blacklist.

Operators have three commands to manage the boards:

* `/trainingdummy scoreboard local reset` clears the local leaderboard.
* `/trainingdummy scoreboard local remove <player>` removes one player from it.
* `/trainingdummy scoreboard global reload` updates the global leaderboard right away.

### Guidebook

Craft the Training Dummy Guidebook for in-game tips and tricks about the mod.

---

## Getting started

* Dummy Spawner: an Armor Stand on top of a Hay Block.
* Scoreboard Dummy: a Dummy Spawner and a Diamond.
* Lure Bait: five food items and four Bone Meal, food in the corners and center.
* Training Dummy Guidebook: a Book and an unused Dummy Spawner.

Place the spawner, open the dummy's menu with a Stick to set it up, and start hitting.

---

## Compatibility

* [Curios API](https://www.curseforge.com/minecraft/mc-mods/curios) (optional) adds accessory slots to the dummy, saved with it when you pick it up.
* [JEI](https://www.curseforge.com/minecraft/mc-mods/jei) (optional) finds the items when you search "dummy" in any language.
* Damage from other mods is counted, including elemental and magic damage, multi-instance weapons and indirect spells.
* The mod is needed on both the client and the server.

---

## Configuration

The client config controls where the readout appears (screen or chat), its position and color, how long it stays on screen, and how many seconds without a hit start a new combo.

The common config has the Lure Bait radius, the leaderboard settings (modpack ID and name, refresh and record timings, worker URL and API key, and the global leaderboard toggle), the weapon blacklist, and which guidebook pages to hide or show.

---

## Privacy

The global leaderboard is off by default, and while it's off the mod sends nothing to it. The local leaderboard works either way.

If a server owner turns it on (`globalLeaderboardEnabled = true` in the common config), this is what happens:

* What is sent: the player's nickname and the damage of the record hit, along with the `modpackId`.
* When: only for hits that qualify for the top 10, after `recordDebounceSeconds` (20 by default) without a bigger hit from the same player.
* Where: the server set in `workerBaseUrl`, or the mod's own if it is blank. You can point it to your own endpoint.
* Reading: the top 10 is cached for `leaderboardRefreshSeconds` (600 by default) and only fetched when it is needed, such as when a player opens the leaderboard.
* Performance: requests run in the background, so a slow or offline leaderboard never lags the server.

To show player skins, the game looks up the dummy's name on Mojang's servers, the same way it does for player heads.

---

## FAQ

**How do I remove a dummy?**

Hit it with a Stick. Nothing else can break it.

**The damage shows in chat, can I move it to the screen?**

Yes, use the Screen/Chat button in the dummy's menu. The client config also lets you move the on-screen text and change its color.

**Why didn't my hit go on the leaderboard?**

Only the Scoreboard Dummy records hits, and weapons on the blacklist never score.

---

## Support

Enjoying the mod? You can support me on Ko-fi.

[![ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/topiinho)
