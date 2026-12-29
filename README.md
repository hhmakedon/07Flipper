# 07Flipper

A RuneLite plugin for Grand Exchange flipping, with **live prices that refresh every minute** and **no server to pay for**.

07Flipper is a fork of [Flipping Utilities](https://github.com/Flipping-Utilities/rl-plugin) (BSD 2-Clause). It keeps everything that runs inside your RuneLite client and removes the parts that need a paid backend.

**Live prices in your browser:** https://hhmakedon.github.io/07Flipper/ lets you search any item and see its live buy/sell prices, margin after tax, volume and price chart. It works on your phone too. The page fetches straight from the OSRS Wiki and refreshes every minute. Its source is [docs/index.html](docs/index.html).

## Where the live data comes from

| Data | Source | Refresh | Cost |
|---|---|---|---|
| Live buy/sell prices for every item | [OSRS Wiki real-time prices API](https://prices.runescape.wiki/), built from RuneLite players' GE trades | every 60 seconds | free |
| Price charts | OSRS Wiki `/timeseries` | when you open a chart | free |
| Your own offers, slot timers, profits, flips | Your RuneLite client (GE offer events) | instantly | free, stored on your computer |

The plugin calls the Wiki API straight from your client. You don't need an account, a login, or a server.

## What changed from Flipping Utilities

- **Renamed to 07Flipper.** It has its own settings group (`07flipper`) and its own data folder, so it doesn't clash with Flipping Utilities if both are installed.
- **Prices stay live.** The original only refreshed prices while its side panel was open. 07Flipper refreshes every minute whenever you're logged in. Settings → **Live prices**:
  - **Keep prices live** (default on). Turn it off to refresh only while the panel is open.
  - **Refresh every** (60–600 seconds). 60 is the fastest, since the Wiki updates about once a minute.
- **Live status line** at the top of the panel, e.g. `● Live prices · updated 23s ago`. It turns amber if updates stop arriving.
- **Removed the `api.osrs.cloud` account features**: the token login, and uploading your GE slots to Flipping Utilities' servers every 10 seconds (that's what powered their website and Discord alerts). These need a hosted backend, which is what you wanted to avoid.
- Item "search prices" links now open the OSRS Wiki price page.
- The build now uses Gradle 9.9.4 and Lombok 1.18.48, so it builds on current Java (17 or newer, tested on 27). The plugin still targets Java 11, like all RuneLite plugins.

## Run it

You need a JDK, version 17 or newer (`brew install openjdk`).

```bash
./gradlew runPlugin
```

This starts RuneLite in developer mode with 07Flipper loaded. Log in, open the 07Flipper panel (the green chart icon in the sidebar) and make some GE offers.

Run the tests:

```bash
./gradlew test
```

## Sharing it with others

RuneLite only loads outside plugins through the [Plugin Hub](https://github.com/runelite/plugin-hub), which is free. Put this project in a public GitHub repo, then open a pull request to `runelite/plugin-hub` that adds a file pointing at your repo and commit. RuneLite reviews every submission, and they may push back on a plugin that is very close to one already on the Hub, so it helps to list what's different (see above).

## Credits and license

Based on Flipping Utilities by Belieal, Gamersriseup, Anyny0 and contributors. Released under the BSD 2-Clause License: see [LICENSE](LICENSE). Keep the original copyright notice when you redistribute.
