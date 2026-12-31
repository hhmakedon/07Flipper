# 07Flipper

A RuneLite plugin for Grand Exchange flipping, with **live prices that refresh every minute** and **no server to pay for**.

**Live prices in your browser:** https://hhmakedon.github.io/07Flipper/ lets you search any item and see its live buy/sell prices, margin after tax, volume and price chart. It works on your phone too. The page fetches straight from the OSRS Wiki and refreshes every minute. Its source is [docs/index.html](docs/index.html).

## Where the live data comes from

| Data | Source | Refresh | Cost |
|---|---|---|---|
| Live buy/sell prices for every item | [OSRS Wiki real-time prices API](https://prices.runescape.wiki/), built from RuneLite players' GE trades | every 60 seconds | free |
| Price charts | OSRS Wiki `/timeseries` | when you open a chart | free |
| Your own offers, slot timers, profits, flips | Your RuneLite client (GE offer events) | instantly | free, stored on your computer |

The plugin calls the Wiki API straight from your client. You don't need an account, a login, or a server, and it sends no player or account data anywhere.

## Features

- **Live prices, every minute.** Prices refresh whenever you're logged in, even with the side panel closed. Settings → **Live prices**:
  - **Keep prices live** (default on). Turn it off to refresh only while the panel is open.
  - **Refresh every** (60–600 seconds). 60 is the fastest, since the Wiki updates about once a minute.
- **Live status line** at the top of the panel, e.g. `● Live prices · updated 23s ago`. It turns amber if updates stop arriving.
- **Flip tracking**: margins, profit per item and overall, GE slot timers, and stats, all stored on your computer.
- Item "search prices" links open the OSRS Wiki price page.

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

It builds on Java 17 or newer (tested on 27); the plugin targets Java 11, like all RuneLite plugins.

## License

BSD 2-Clause: see [LICENSE](LICENSE).
