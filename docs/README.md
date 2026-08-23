# Countries

A Paper (26.2) plugin for creating and managing countries.

## Commands

| Command | Description |
| --- | --- |
| `/country menu` | Open the inventory menu (also `/cmenu`, or `/country` with no arguments). |
| `/country create <name>` | Found a new country (you become the leader). |
| `/country invite <player>` | Invite an online, country-less player (valid 60s). |
| `/accept <player>` | Accept a pending invite from that inviter. |
| `/country leave` | Leave your country (leaders must disband instead). |
| `/country disband` | Disband your country (leader only). |
| `/country rename <name>` | Rename your country (leader only). |
| `/country info [name]` | Show name, leader, members and land. |
| `/country list [page]` | Browse all countries, 10 per page. |
| `/country era` | Show era progress and requirements. |
| `/path` | Show your path, its tiers and abilities. |
| `/path list` | List every path with a short pitch. |
| `/path info <path>` | Show all tiers and buffs of a path. |
| `/path choose <path>` | Pick the country's path (leader only, final by default). |
| `/path use <ability>` | Fire an unlocked path ability. |
| `/country claim` | Claim the chunk you are standing in. |
| `/country unclaim` | Release the chunk you are standing in. |

`/c` is an alias for `/country`, `/cpath` for `/path`, and every `/path ...` form also
works as `/country path ...`. Country names may contain spaces and tab-complete word by word.

Admin: `/countryadmin <complete|revoke|setera|setpath|menu|reload> ...`.

## Configuration

- `config.yml` — language, message prefixes, invite and diplomacy timings, name rules,
  announcements, page size, vault size, claim limits and protection, titles, placeholders,
  dynmap (full reference: [CONFIG.md](CONFIG.md)).
- `eras.yml` — the era ladder, its requirements, the existence gates, the quality gradient
  and the class caps.
- `paths.yml` — the paths, the eras that unlock their tiers and every buff number
  (full reference: [PATHS.md](PATHS.md)).
- `gui.yml` — menu sizes, slots, icons and sounds (full reference: [GUI.md](GUI.md)).
- `lang/<language>.yml`, `lang/eras/<language>.yml`, `lang/paths/<language>.yml`,
  `lang/gui/<language>.yml` — every player-facing message (MiniMessage formatted).

Every command above is also reachable from the inventory menu — see [GUI.md](GUI.md).

Countries persist to `countries.yml`, land to `claims.yml`; invites live in memory only.

### Eras

The era belongs to the country, not to the player, and the shipped ladder is eight eras:

| # | Era | Chunks | Debuffs | Classes (cap) | Path tier |
|---|-----|--------|---------|---------------|-----------|
| 0 | Paleolithic | none | mining, weapons, wear | — (0) | — |
| 1 | Mesolithic | none | + bow, fishing | hunter (1) | — |
| 2 | Neolithic | 4 + 1/member | + hoe | (1) | Foundation |
| 3 | Copper | 8 + 2/member | all eight | warrior (2) | — |
| 4 | Bronze | 12 + 2/member | all eight | (2) | Growth |
| 5 | Iron | 16 + 3/member | none (vanilla) | blacksmith, thief, runesmith (3) | — |
| 6 | Diamond | 20 + 3/member | none | all five (4) | Capstone |
| 7 | Netherite | 24 + 4/member | none | all five (4) | — |

Eras 0-5 catch up to vanilla and their lever is the **quality gradient**: every axis in
`debuffs` is a multiplier against vanilla, so mining, melee damage, rate of fire, arrow
power, fishing wait, fishing luck, tilling and durability all start bad and converge on
`1.00` by the iron age. Nothing is written onto an item — the multiplier is decided from the
era of the player holding it, so removing the plugin leaves no residue. Eras 6-7 go beyond
vanilla and their lever is what is **unlocked** instead; they carry no debuffs.

The four `unlocks*` lists in `eras.yml` are existence gates over vanilla content only:
materials (craft, place, use, attack) plus taming, breeding and trading by entity type.
Anything unlisted is always allowed, and `"*"` in an entity list is a catch-all that an
explicit entry in another era overrides.

`classes` maps a skill class to the era that invents the thing the class is about, and caps
how far it can be taken — the country gates the player instead of the player outrunning the
country. The skills plugin reads it through `CountriesAPI#getUnlockedClasses` and
`#getClassLevelCap`.

### Land claims

A country's chunk allowance comes from its era when that era defines one
(`base-chunk-limit + additional-chunks-per-player × members` in `eras.yml`), otherwise from
`claim.base-limit + claim.per-member-bonus × members` in `config.yml`; path `claim-limit`
buffs are added on top. A base limit of `0` means unlimited and `none` forbids claiming
altogether — the two nomadic eras use that. With `claim.require-adjacent` enabled the first
claim can go anywhere and every later one must touch existing land.

Claimed land is protected out of the box (`claim.protection.*`: building, containers,
buckets, explosions, fire, mob griefing, and PvP in `war-only` mode by default) and the same
data is exposed through the API — use `CountriesAPI#canBuild` from other plugins.

### Paths

The founder picks one path for the country (`/path choose <path>`); by default the choice is
final (`settings.allow-change` in `paths.yml`). A path grants buffs in tiers, and a tier is
keyed by an era id from `eras.yml` — the shipped cadence is every second era from the first one
that owns land, so buffs land on Neolithic (Foundation), Bronze (Growth) and Diamond (Capstone).
Move a milestone by renaming a tier key to another era id.

New countries have **no path** until the leader picks one; nothing is assigned automatically.

Five paths ship by default: War, Shadows, Industry, Trade and Diplomacy. Adding a sixth is a
`paths.yml` edit — no code. Each tier lists `effects`, and every effect type is generic:

| Type | Effect |
| --- | --- |
| `attribute` | Any Bukkit attribute (attack damage, armor, max health, sneaking speed, ...). |
| `potion` | A potion effect kept up while the scope holds. |
| `damage` | Multiplies damage dealt or taken, optionally only for listed damage causes. |
| `drops` | Multiplies block yields, optionally only for listed blocks. |
| `claim-limit` | Extra chunks, flat and per member. |
| `era-cost` | Multiplies the resource requirements of the next era. |
| `ability` | Activated buff on a cooldown, fired with `/path use <id>`. |

Every effect takes an optional `scope` — one condition or a list that must all hold:
`always`, `own-claims`, `foreign-claims`, `enemy-claims`, `any-claims`, `wilderness`,
`at-war`, `at-peace`, `day`, `night`, `sneaking`, `underground`. That is how "+2 hearts on
your own land" or "invisible while sneaking on foreign soil" are expressed without code.

Admins can override a choice with `/countryadmin setpath <country> <path|none>`;
`/countryadmin reload` re-reads `paths.yml` live.

**Full configuration reference: [PATHS.md](PATHS.md)** — every setting, every effect field and
its default, stacking rules, and recipes for adding a path or moving a milestone.

### Location titles

Entering another country's land shows its name across the screen, in the style of
Elden Ring / Hollow Knight area titles. The same happens on login for the land the
player is standing on (`show-on-join` in the Titles plugin's own config).

Requires the separate `Titles` plugin (`../ucucraft-titles`) in the server's `plugins/`
folder. Without it the rest of the plugin works and titles are skipped, with a note in
the startup log.

Titles is a general location-title plugin: this plugin only tells it that a chunk belongs
to a country, and Titles handles movement detection, the repeat cooldown (default 120s, so
pacing across a border does not spam) and the animation. Leaving claimed land shows the
wilderness title; disable it with `titles.wilderness.enabled: false`.

Texts live in `lang/<language>.yml` (`title-country`, `subtitle-country`,
`title-wilderness`, `subtitle-wilderness`). `config.yml` picks which style Titles renders
them with (`titles.style`, default `country`) and the priority used when another plugin
names the same spot. Animations, timings and the cooldown live in `plugins/Titles/config.yml`
— see `../ucucraft-titles/README.md`.

## PlaceholderAPI

Installed automatically when PlaceholderAPI is present. The namespace is
configurable via `placeholders.identifier` (default `country`).

| Placeholder | Value |
| --- | --- |
| `%country%` / `%country_name%` | Country name, or `placeholder-no-country`. |
| `%country_leader%` | Leader's name. |
| `%country_members%` | Member count. |
| `%country_member_names%` | Comma-separated member names. |
| `%country_allies%` / `%country_wars%` | Ally / enemy count. |
| `%country_era%` / `%country_era_index%` | Current era display / index. |
| `%country_path%` / `%country_path_id%` | Chosen path display / id. |
| `%country_path_tiers%` | Number of unlocked path tiers. |
| `%country_chunks%` / `%country_chunk_limit%` | Chunks owned / allowance. |
| `%country_here%` | Country owning the chunk the player stands in. |
| `%country_has_country%` | `true` / `false`. |

Output uses legacy colour codes, so it drops straight into tab, scoreboard and
chat plugins.

## API

Other plugins read country and chunk data through `CountriesAPI`. Add
`depend: [Countries]` to your `plugin.yml` and grab the service:

```java
CountriesAPI api = CountriesProvider.get();

api.getCountryOf(player).ifPresent(country ->
        getLogger().info(player.getName() + " leads " + country.claims().size() + " chunks"));

// Who owns the ground under the player?
String owner = api.getCountryAt(player.getLocation())
        .map(CountryView::name)
        .orElse("wilderness");

// Protection hook
if (!api.canBuild(player, event.getBlock().getLocation())) {
    event.setCancelled(true);
}

Relation relation = api.getRelation(attacker, victim); // SELF / ALLY / WAR / NEUTRAL

// Era progression: what the player's country has unlocked and how far it lets them go.
if (!api.getUnlockedClasses(player).contains("blacksmith")) {
    return; // the era has not invented the forge yet
}
int cap = api.getClassLevelCap(player);              // -1 when no era sets one
double swing = api.getEraDebuff(player, "mining-speed"); // 1.0 is vanilla
```

The class and debuff lookups are player-based, not country-based: a player without a country
counts as the era `settings.no-country-era` in `eras.yml` names.

`CountriesProvider.get()` is a thin wrapper over the Bukkit `ServicesManager`, so
`Bukkit.getServicesManager().getRegistration(CountriesAPI.class)` works too.
Every `CountryView` collection is unmodifiable — the API is read-only.

## Building

Requires JDK 25 (the Gradle toolchain auto-provisions it if it isn't already installed).
`../ucucraft-titles` is a composite build, so that folder must sit next to this one; it
produces its own `Titles` plugin jar, which `./gradlew build` builds alongside this one and
`./gradlew runServer` installs into the test server automatically.

```
./gradlew build
```

The jar is produced at `build/libs/countries-<version>.jar`. Drop it into a
Paper server's `plugins/` folder, together with
`../ucucraft-titles/build/libs/ucucraft-titles-<version>.jar` if you want location titles.

### Note: non-ASCII project path

If the project path contains non-ASCII characters (e.g. Cyrillic), the
`gradlew` / `gradlew.bat` launcher scripts fail to resolve the wrapper
classpath. Build with a relative classpath instead:

```
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain build
```

Or clone the project to an ASCII-only path.

## Testing on a live server

```
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain runServer
```

`run-paper` downloads and launches Paper 26.2 with the plugin installed.
