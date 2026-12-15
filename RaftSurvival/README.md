# RaftSurvival

RaftSurvival is a standalone Paper plugin that adds an original ocean-survival and raft-building game mode to the server.

It is maintained as a separate plugin project inside this repository. It does not modify or replace the existing LifestealCore plugin.

## Current release: 0.2.0

- Dedicated generated ocean world with a stable water surface and no vanilla land, structures, or natural mob spawning.
- A separate starting raft location for every player.
- Starter raft with a supply barrel, raft planks, fishing rod, drift-net tool, and fresh water.
- Persistent player profiles for raft coordinates, raft block count, and thirst.
- Configurable thirst drain, warnings, and dehydration damage.
- Custom raft-plank placement restricted to each player's building radius.
- Fishing loot with ten original custom fish species and ocean debris resources.
- Floating salvage packages spawn around a player's raft over time.
- Right-click with the custom drift net to collect nearby salvage packages.
- Per-player salvage ownership, spawn limits, and net cooldown.
- Admin test command for spawning resources and fish.

## Requirements

- Paper 26.2
- Java 25
- No paid plugins or external runtime dependencies

## Build

From the repository root:

```bash
mvn -B -f RaftSurvival/pom.xml clean package
```

The output is:

```
RaftSurvival/target/RaftSurvival-0.2.0.jar
```

Install the JAR in the server's `plugins/` directory and start the server. Use `/raft start` to enter the ocean survival world.

## Player commands

- `/raft start` – create or return to your starter raft.
- `/raft info` – view your thirst and raft progress.
- `/raft help` – command help.

Admins with `raft.admin` can use `/raft give <player> <item-id> [amount]` to test resources and fish. The `drift_net` item can also be granted this way.

## Configuration

The generated `plugins/RaftSurvival/config.yml` controls the ocean world name, sea level, raft spacing, build radius, starting supplies, thirst timing, fishing debris chance, floating-salvage spawn interval, per-player limit, and collection radius/cooldown.

## Design note

The plugin uses original names, item descriptions, and fish concepts. It does not include assets, music, copied interface artwork, or proprietary files from the commercial Raft game.
