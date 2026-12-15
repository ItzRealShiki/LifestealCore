# RaftSurvival

RaftSurvival is a standalone Paper plugin that turns a dedicated ocean world into a cooperative raft-survival mode. It is maintained separately inside this repository and does not replace or modify LifestealCore.

## Current release: 0.3.1

- Generated endless-ocean world with a layered seabed: sand, gravel, clay, mud, stone and deep layers.
- A continuous deepslate layer at the bottom of the world replaces bedrock and is protected from player mining.
- One-time migration reset for the RaftSurvival ocean world and its own profile/team files.
- Persistent profiles with individual thirst and hunger.
- Ten original fish species, fishing loot, floating salvage and a reusable drift net.
- A crafting GUI opened with `/raft craft`.
- Craftable raft planks, railings, storage barrels, lanterns, a water purifier and a grill.
- Collect a bottle of ocean water with an empty glass bottle, then purify it using one piece of driftwood.
- Cook custom fish at the grill using one piece of driftwood. Cooked fish restores hunger.
- Fresh water restores thirst. Drinking salt water and eating raw custom fish are blocked.
- Cooperative raft teams: invite players, share the raft/build area/salvage, and retain personal hunger and thirst.
- Existing players with an empty starter barrel receive a one-time starter-supply repair the next time they use `/raft start`.

## Important: one-time world reset

On the first startup of 0.3.1, the plugin deletes and regenerates **only its own configured ocean world** (default: `raft-ocean`). It also clears the RaftSurvival-only `profiles.yml` and `teams.yml`, so RaftSurvival raft positions, team memberships and progress restart cleanly.

The reset is protected by `plugins/RaftSurvival/ocean-world-reset-0.3.1.done`. Once that marker exists, later restarts never delete the ocean world or its player data again. Do not remove the marker unless you intentionally want to trigger the reset again.

The server's main world, Nether, End, and worlds belonging to other plugins are deliberately **not** deleted. A plugin cannot safely wipe all loaded server worlds while they are in use. Back up the entire server before any manual full-server world wipe.

## Requirements

- Paper 26.2
- Java 25
- No paid plugins or external runtime dependencies

## Build

From the repository root:

```bash
mvn -B -f RaftSurvival/pom.xml clean package
```

The output is `RaftSurvival/target/RaftSurvival-0.3.1.jar`.

## Player commands

- `/raft start` – Create your raft or return to your team's shared raft.
- `/raft info` – View thirst, hunger, raft progress and team.
- `/raft craft` – Open the crafting interface.
- `/raft invite <player>` – Invite an online player (raft owner only).
- `/raft accept` – Accept your pending invite. If you have multiple invites, use the owner's first eight UUID characters.
- `/raft team` – List team members.
- `/raft leave` – Leave your team or disband your own team.

Admins with `raft.admin` can use `/raft give <player> <item-id> [amount]` to test resources, stations and fish.

## First test loop

1. Run `/raft start` and open the starter barrel.
2. Collect floating salvage with the drift net and fish with the fishing rod.
3. Use `/raft craft` to make the purifier and grill.
4. Collect ocean water using an empty glass bottle. Hold the salt water and right-click the purifier; it also consumes one driftwood.
5. Hold a caught custom fish and right-click the grill; it consumes one driftwood.
6. Drink the fresh water and eat the cooked fish to restore personal thirst and hunger.
7. Craft planks, railings, storage and lanterns to expand the raft.
8. Invite a friend with `/raft invite <player>`; they accept with `/raft accept` and travel to you with `/raft start`.

## Configuration

The generated `plugins/RaftSurvival/config.yml` controls world generation, raft spacing/build radius, the one-time ocean-world reset, thirst/hunger drain, fishing/salvage rates, and team size/invitation expiry.

## Design note

The plugin uses original item names, descriptions and fish concepts. It does not include assets, music, copied interface artwork or proprietary files from the commercial Raft game.
