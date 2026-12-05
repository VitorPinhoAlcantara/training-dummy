---
position: 4
---
# <ItemImage id="trainingdummy:scoreboard_dummy_spawner" />

A dummy variant that ranks the biggest hits landed on it on a leaderboard.


## Getting Started

- **Craft** one with a Dummy Spawner and a Diamond.
- **Place** it down like a regular dummy.
- **Hit it**, and if the hit is big enough to make the top 10, it's added to the leaderboard.
- **Right-click with a Stick** to open the leaderboard and see where you rank.

<br />

## Local vs Global

Every server keeps its own **local** leaderboard, top 10 hits only.

There's also a **global** leaderboard shared across every server running the same Minecraft version. It is **off by default**: the server owner has to turn on **globalLeaderboardEnabled** in the server config. When enabled, only your nickname and the damage of a record-breaking hit are sent. The global leaderboard resets every week; the local one never does.

The #1 player on whichever board is showing gets their skin rendered next to their name.
