# Marfy

A client-side Fabric mod for **Hypixel SkyBlock** that shows your **global slayer leaderboard rank** in a movable HUD widget,
and how much XP you need to pass the players right above you.

Leaderboard data comes from [**eliteskyblock.com**](https://eliteskyblock.com/) (the Elite API).

## Features

- Widget with your global rank on the leaderboard you pick: Revenant, Tarantula, Sven, Voidgloom, Inferno, Riftstalker or
  total slayer XP
- Shows **1 to 10 players above you**, each with the exact XP gap
- Rank change since the leaderboard's last snapshot (▲ / ▼), your slayer level and XP
- Background on/off
- Full settings menu (`/marfy`) with the global top 10 and the players right above you
- Drag-and-scroll widget editor (Move widget button)
- No API key needed

## Commands

| Command | What it does |
|---|---|
| `/marfy` | Open the menu |
| `/marfy refresh` | Reload your rank now |
| `/marfy slayer <name>` | `zombie`, `spider`, `wolf`, `enderman`, `blaze`, `vampire` or `total` (boss names work too) |
| `/marfy above <1-10>` | How many players above you the widget shows |
| `/marfy toggle` | Widget on/off |

## Requirements

- Minecraft **26.2** or **26.1.2** (separate jars)
- Fabric Loader 0.20.1+ and Fabric API
- Java 25

## Building

```
gradlew build
```

This builds both jars into `build/libs/`: `marfy-<version>+26.2.jar` and `marfy-<version>+26.1.2.jar`.
`gradlew build -Pmc=26.1.2` builds only the 26.1.2 one. The few calls that differ between versions are in
`src/mc26_2` / `src/mc26_1` (`com.marfy.compat.Compat`). Gradle picks an installed JDK 25 automatically (`gradle/gradle-daemon-jvm.properties`).

## Data and API use

Rankings are loaded from the [Elite API](https://api.eliteskyblock.com) and follow its
[terms](https://eliteskyblock.com/apiterms):

- Marfy only requests **your own** rank (plus the players right above you) and, while the menu is open, the top 10.
  It never loops over other players.
- At most one request every 1.5 seconds; results are reused for the refresh interval (5 minutes minimum).
- Nothing is stored on disk except your settings (`config/marfy.properties`).
- Free and non-commercial. All leaderboard data © eliteskyblock.com.

Not affiliated with Hypixel, Mojang or eliteskyblock.com.
