# OSRSTools RuneLite plugin

Bridge plugin for [osrstools.net](https://www.osrstools.net/). Reads live account data from the RuneLite client (quests, skills, collection log, diaries, GE offers, worn gear) and sends it to the site on an explicit button click.

Opt-in HTTPS only. Nothing is uploaded on login, on a timer, or when the plugin starts — except GE completion history, which is recorded **locally in memory** while the plugin is enabled, and only POSTed when you click **Send GE offers**.

## Features

- **Send completed quests** — POSTs skills + quest states + quest points, opens the quest requirements tool with a short `code`
- **Send collection log** — POSTs category totals / unique counts / recent overview items, opens the collection log tool with a `code` (open Collection Log in-game first so counts sync)
- **Send diaries** — POSTs Easy–Elite claimed tiers for all 12 regions (+ live skills), opens the diary tracker with a `code`
- **Send GE offers** — tracks all 8 GE slots live; records bought/sold/partial-cancel completions while the plugin is running; POSTs open slots + session history and opens [GE tracker → My offers](https://www.osrstools.net/tools/ge-tracker) with a `code` (after-tax session P&L; completions can merge into the site Profit Log). History is **session-scoped** (not lifetime Jagex GE history) and only accumulates while the plugin is on
- **Send worn gear to DPS calculator** — opens the gear DPS tool with worn item ids and combat levels in the share URL (no POST)
- **Copy snapshot JSON** — clipboard-only fallback
- Quick links: collection log, GE tracker, diary tracker, player lookup, map at your tile, osrstools.net

## Setup

1. Install from Plugin Hub (when published) or sideload / run from source.
2. Enable sending via the sidebar **Enable send to site** button (or Configuration → **OSRSTools** → **Send snapshots to osrstools.net**; default off; RuneLite shows a third-party warning).
3. Log in to OSRS, open the OSRSTools sidebar, click a Send button.
4. For GE: leave offers running with the plugin enabled, then **Send GE offers** and check **My offers** on the site.

## Develop

Java 11+. From this repo:

```bash
./gradlew run          # macOS / Linux
.\gradlew.bat run      # Windows
```

Log in with a Jagex account: [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).

## API

`POST https://www.osrstools.net/api/runelite/snapshot`

- `Content-Type: application/json; charset=utf-8`
- `User-Agent: OSRSTools-RuneLite/1.0.0`
- Success: JSON with a short alphanumeric `code`; the plugin opens the matching tool with `?code=`

Quest payload (schema 1):

```json
{
  "schema": 1,
  "source": "osrstools-runelite",
  "capturedAt": "2026-12-05T22:00:00Z",
  "player": {
    "name": "Player",
    "accountType": "IRONMAN",
    "questPoints": 250
  },
  "skills": {
    "Attack": { "level": 75, "xp": 1210421 }
  },
  "quests": {
    "Dragon Slayer II": "FINISHED",
    "Cook's Assistant": "FINISHED",
    "Desert Treasure II": "IN_PROGRESS"
  }
}
```

Collection-log, diary, and GE sends use the same envelope with `kind` plus `collectionLog` / `diaries` / `ge` as appropriate. The site stores the upload briefly and the browser loads it by `code` — the plugin never talks to a database directly.

## License

BSD 2-Clause. See [LICENSE](LICENSE).
