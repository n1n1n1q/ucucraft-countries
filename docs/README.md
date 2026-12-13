# Countries

A Paper (26.4) plugin for creating and managing countries.

## Commands

| Command | Description |
| --- | --- |
| `/country create <name>` | Found a new country (you become the leader). |
| `/country` | Open the Charter Hall menu. |
| `/country invite <player>` | Invite an online, country-less player (valid 60s). Needs the `invite` rank permission. |
| `/accept <player>` | Accept a pending invite from that inviter. |
| `/country leave` | Leave your country (leaders must disband instead). |
| `/country disband` | Disband your country (leader only). |
| `/country rename <name>` | Rename your country (leader only). |
| `/country info [name]` | Show name, leader, members and land. |
| `/country list [page]` | Browse all countries in chat, 10 per page. |
| `/country registry` | Open the country registry: every country's flag card, with search and sorting. |
| `/country promote <player>` | Raise a lower-ranked citizen one rank. |
| `/country demote <player>` | Lower a lower-ranked citizen one rank. |
| `/country kick <player>` | Exile a lower-ranked citizen. |
| `/country flag` | Make the banner in your main hand the country flag (leader only). |
| `/country era` | Show era progress and requirements. |
| `/path` | Show your path, its tiers and abilities. |
| `/path list` | List every path with a short pitch. |
| `/path info <path>` | Show all tiers and buffs of a path. |
| `/path choose <path>` | Pick the country's path (leader only, final by default). |
| `/path use <ability>` | Fire an unlocked path ability. |
| `/country claim [x z]` | Claim the chunk you are standing in, or the given chunk within `claim.remote-radius`. |
| `/country unclaim [x z]` | Release the chunk you are standing in, or the given chunk. |
| `/country map` | Open the land office map. |

`/c` is an alias for `/country`, `/cpath` for `/path`, and every `/path ...` form also
works as `/country path ...`. Country names may contain spaces and tab-complete word by word.

Admin: `/countryadmin <complete|revoke|setera|setpath|reload> ...`.

## Configuration

- `config.yml` — language, message prefixes, invite and diplomacy timings, name rules, ranks,
  announcements, page size, vault size, claim limits and protection, titles, placeholders,
  dynmap, menu map sizes and textures (full reference: [CONFIG.md](CONFIG.md)).
- `eras.yml` — the era ladder, its requirements and material gating.
- `paths.yml` — the paths, the eras that unlock their tiers and every buff number
  (full reference: [PATHS.md](PATHS.md)).
- `lang/<language>.yml`, `lang/eras/<language>.yml`, `lang/paths/<language>.yml` —
  every player-facing message (MiniMessage formatted).

Countries persist to `countries.yml`, land to `claims.yml`; invites live in memory only.

### Land claims

A country's chunk allowance comes from its era when that era defines one
(`base-chunk-limit + additional-chunks-per-player × members` in `eras.yml`), otherwise from
`claim.base-limit + claim.per-member-bonus × members` in `config.yml`; path `claim-limit`
buffs are added on top. A base limit of `0` means unlimited. With `claim.require-adjacent`
enabled the first claim can go anywhere and every later one must touch existing land.

Claimed land is protected out of the box (`claim.protection.*`: building, containers,
buckets, explosions, fire, mob griefing, and PvP in `war-only` mode by default) and the same
data is exposed through the API — use `CountriesAPI#canBuild` from other plugins.

### Paths

The founder picks one path for the country (`/path choose <path>`); by default the choice is
final (`settings.allow-change` in `paths.yml`). A path grants buffs in tiers, and a tier is
keyed by an era id from `eras.yml` — the shipped cadence is every second era, so buffs land on
Copper (Foundation), Golden (Growth) and Netherite (Capstone) while Stone, Iron and Diamond
stay buff-free. Move a milestone by renaming a tier key to another era id.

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
```

`CountriesProvider.get()` is a thin wrapper over the Bukkit `ServicesManager`, so
`Bukkit.getServicesManager().getRegistration(CountriesAPI.class)` works too.
Every `CountryView` collection is unmodifiable — the API is read-only.

## Building

Requires JDK 25 (the Gradle toolchain auto-provisions it if it isn't already installed).
To include the optional location-title adapter, place the Titles checkout in `../ucucraft-titles` before building. Gradle includes it as a composite build when present, and `runServer` installs its jar into the test server.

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

`run-paper` downloads and launches Paper 26.4 with the plugin installed.

## Charter Hall menus

`/country` opens the Charter Hall. Buttons run the same checks as the chat commands; their
replies appear at the top of the next screen instead of in chat, so nothing sends you to the
command line. Every screen except the treasury is drawn one of two ways:

- **With [MC GUI](https://github.com/resourcepack-ai/mcgui)** (0.9.1 or newer) installed, as an
  HTML page in front of the player, who points with the mouse and clicks; hover shows each
  button's tip, the wheel scrolls, sneaking closes it. Flags are drawn from the banner's patterns,
  faces are the players' own skins, and the land office is a grid of chunk squares. Pages cannot
  take typing, so a search box or name field opens a small dialog to type in, and the page comes
  back with the result.
- **Without it** (or with `menu.pages.renderer: dialog`), as dialogs: the same screens datapack
  dialogs use, with vanilla sprites and faces drawn inside the text, and no resource pack.

MC GUI pages are written to `plugins/MCGUI/pages/countries/`: `theme.css` (replaced on every
start), one `<uuid>.html` per player that MC GUI reloads as screens change, and an optional
`custom.css` of your own, loaded after the theme. MC GUI's `live-reload` must stay on. For the
game's own textures on the pages (block and item icons, map squares), copy them from a client jar
with MC GUI's `examples/vanilla/VanillaTextures.java` into `plugins/MCGUI/pages/vanilla/`
(`menu.pages.textures`); without them, icons show as swatches of their colour. `menu.pages.overlay`
sets the tint over the world round the menu (blank fills the whole screen; "blur" also blurs the world,
at a cost in frame rate). `menu.pages.size` is the page size in maps, 14x8 by default: smaller pages
draw faster and send less on each click, but are softer. Each screen is laid out to fit that page
without scrolling: when its text and buttons would not fit one under the other, the buttons (or the
land map) move to a column on the right. The theme's spacing, colours and column width are CSS
variables at the top of `theme.css`, so `custom.css` can change them in one place. In MC GUI's own `config.yml`, set
`views.hover-layers` to 32 or so: players' clients then draw button hovers themselves instead of waiting
for the server to draw and send every hover (MC GUI ships it off).

- **Country registry** — flag cards, six per page, with the search box on top: each country's banner with its
  ruler, era, citizens, land, path and your relation. One search box finds countries by name and
  by any citizen's name, and wanderers without a country (with an invite button if you may
  invite). Sort by citizens, era, land or name. A button per country opens its record, where
  rulers propose or end alliances, declare war and offer peace.
- **My country** — the flag, the hierarchy drawn as a tree from the ruler down, and the era
  ladder with progress to the next era. Citizens, invitations, the flag (from the banner in the
  leader's hand), renaming, leaving and disbanding all happen here; each citizen's card has
  promote, demote, vault access and exile buttons for those allowed to use them.
- **Land office** — a map of the chunks around you, north up, coloured by owner. Click wild
  land to claim it and your own land to release it; `−` / `+` resize the map. The header shows
  how much of the chunk allowance is used.
- **Treasury** — an ordinary chest showing the vault's real slots, one vault page at a time.
  Left-click a stack to take it, right-click to take half, shift-click to take every item of that
  kind; shift-click items in your own inventory to store them. Era reserve caps still apply.
  Everyone looking at the same vault sees changes at once. The ruler's tripwire hook opens vault
  access, where clicking a citizen's head grants or revokes withdrawals.
- **Embassy** — offers waiting for an answer, allies and enemies.
- **Era & path** — every era's icon in order, the current and next era, each requirement with a
  progress bar, what the next era unlocks, and the path list with tier details and abilities.

The optional datapack (`build/distributions/countries-dialogs.zip`) now only carries the
regional enchanting-table recipe; the menus no longer need it.

Current era payments and the regional enchanting-table recipe are in the [progression guide](../../ucucraft-map/PROGRESSION.md).

## BlockShips fleet access

Use the UCUCraft BlockShips build with DefCoreLib. The mapping under `blockships.eras` in Countries config applies to player recipes, claimed crafters, launch, assembly and piloting. Wilderness crafters and players without a country use the first era. Unknown configured era IDs lock their entries. Passengers can ride at any era. [Fleet tiers](https://github.com/n1n1n1q/ucucraft-map/blob/main/PROGRESSION.md#ships-on-the-current-ladder)
