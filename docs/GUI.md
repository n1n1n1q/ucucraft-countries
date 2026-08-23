# Inventory UI

Chest-inventory front end covering every feature the plugin exposes: countries, membership,
eras, paths, abilities, land claims, the vault, diplomacy and the admin commands. Chat
commands stay; the menus are a second entry point over the same managers. **Implemented** —
this document doubles as the reference for the shipped screens.

No new game logic: every button calls the matching subcommand or manager. The only additions
to non-GUI files are optional `icon:` keys in `eras.yml` and `paths.yml`.

## Contents

- [Entry points](#entry-points)
- [Menu map](#menu-map)
- [Screens](#screens)
- [Framework](#framework)
- [gui.yml](#guiyml)
- [lang/gui/en.yml](#langguienyml)
- [Files](#files)
- [Coverage table](#coverage-table)

## Entry points

| Command | Opens |
| --- | --- |
| `/country` (no args) | Main menu, when `settings.open-on-bare-command: true`; otherwise chat help. |
| `/country menu` | Main menu. |
| `/cmenu` | Alias. |
| `/country vault` | Vault menu (existing GUI, gains a back button). |
| `/countryadmin menu` | Admin menu (`countries.gui.admin`). |

Permission `countries.gui` (default `true`) gates the player menus, `countries.gui.admin`
(default `op`, child of `countries.admin`) the admin ones. With `settings.enabled: false`
the commands behave exactly as today.

## Menu map

```
main ─┬─ info ────┬─ members ──── (click head = toggle trust)
      │           ├─ invite-picker
      │           └─ confirm            (leave / disband / rename)
      ├─ era ─────┬─ era-list
      │           └─ (click resource = deposit from inventory)
      ├─ path ────┬─ path-list ── path-info ── confirm (choose)
      │           └─ abilities
      ├─ land ──── land-map
      ├─ vault ─── vault-trust
      ├─ diplomacy ┬─ diplo-list (allies / wars / offers)
      │            └─ diplo-country ── confirm (war / break alliance)
      ├─ country-list ── country-info (read-only + diplo actions)
      └─ admin ─── admin-country ─┬─ admin-era-picker
                                  ├─ admin-path-picker
                                  └─ admin-criteria
```

Players without a country get `main-no-country` instead of `main`.

## Screens

Slot numbers are the defaults in `gui.yml`; every one is configurable. Rows are 0-indexed
in the diagrams as `0..53` for a 6-row chest.

### `main` — 6 rows

```
. . . . . . . . .
. c . m . e . p .      c=country info  m=members  e=era  p=path
. . . . . . . . .
. l . v . d . a .      l=land  v=vault  d=diplomacy  a=abilities
. . . . . . . . .
b . . . x . . . A      b=browse countries  x=close  A=admin (permission only)
```

| Slot | Item | Lore | Click |
| --- | --- | --- | --- |
| 10 | `WHITE_BANNER` Country | name, leader, members, era, path, land | open `info` |
| 12 | `PLAYER_HEAD` (leader skin) Members | member count, online count, trusted count | open `members` |
| 14 | era icon Era | current era, next era, `x/y` requirements met | open `era` |
| 16 | `COMPASS` Path | path display, unlocked tiers `x/y`, next tier | open `path` |
| 28 | `GRASS_BLOCK` Land | `used/limit`, era limit, path bonus, chunk you stand in | open `land` |
| 30 | `CHEST` Vault | pages, filled slots, withdraw access yes/no | open `vault` |
| 32 | `BELL` Diplomacy | allies, wars, pending offers (amount badge) | open `diplomacy` |
| 34 | `BLAZE_POWDER` Abilities | ready count, next cooldown | open `abilities` |
| 45 | `BOOK` Countries | total countries | open `country-list` |
| 49 | `BARRIER` Close | | close |
| 53 | `COMMAND_BLOCK` Admin | | open `admin` |

Items whose feature is disabled (`paths.settings.enabled: false`, empty `eras.yml`,
`claim.base-limit` unlimited, …) are replaced by the configured filler rather than shown
as dead buttons.

### `main-no-country` — 3 rows

| Slot | Item | Click |
| --- | --- | --- |
| 11 | `WRITABLE_BOOK` Found a country | text input → `CreateSub` logic |
| 13 | `PAPER` Pending invites (amount = count) | open `invites` |
| 15 | `BOOK` Browse countries | open `country-list` |
| 22 | `BARRIER` Close | close |

### `invites` — 3 rows

One `PLAYER_HEAD` per pending inviter, lore = country, seconds left. Click accepts
(`InviteManager.take` path). Rebuilt on every open; expiring entries just vanish.

### `info` — 3 rows

| Slot | Item | Click |
| --- | --- | --- |
| 4 | `WHITE_BANNER` summary (name, leader, era, path, members, land, allies, wars) | — |
| 19 | `NAME_TAG` Rename | leader only → text input |
| 21 | `PLAYER_HEAD` Invite player | open `invite-picker` |
| 23 | `OAK_DOOR` Leave | member only → `confirm` |
| 25 | `TNT` Disband | leader only → `confirm` |
| 22 | `ARROW` Back | back |

Leader sees Disband and not Leave; members the reverse — same rule as `LeaveSub`.

### `invite-picker` — 6 rows, paginated

Heads of online players without a country. Lore: name, ping/world. Click invites them
(`InviteManager`), item greys out with "invited, {seconds}s left". Hidden entirely when
`country.invite-leader-only: true` and the viewer is not the leader.

### `members` — 6 rows, paginated

One head per member, sorted leader → trusted → rest.

Lore lines: role, online/offline, "can withdraw from vault" flag.
Click (leader only) toggles vault trust (`Country#getTrusted`), plays success sound and
refreshes in place. Non-leaders get a read-only list.

Nav row: `45` prev, `49` page `x/y`, `53` next, `48` back, `50` invite.

### `era` — 6 rows

```
. . . . E . . . .        E = current era
. . . . N . . . .        N = next era, lore = full requirement list
. r r r r r r r .        r = one requirement each
. . . . . . . . .
. . . . ^ . . . .        ^ = ascend
L . . . . . . . b        L = era ladder   b = back
```

Requirement items:

| Requirement | Item | Lore | Click |
| --- | --- | --- | --- |
| `resource` | the material itself, amount = amount still needed | `have/needed` per material, path discount note | deposit matching items from your inventory (up to what is missing), then `EraManager.checkAuto` |
| `statistic` | `PAPER` | statistic, target, progress | — |
| `time` | `CLOCK` | hours required, time in era | — |
| `members` | `PLAYER_HEAD` | target, current | open `members` |
| `admin` | `WRITTEN_BOOK` | task text, approved yes/no | — |

Met requirements get the enchant glow and a green name; unmet stay plain. The deposit
click is what makes the era screen useful — it is the one place resources actually move,
and it reuses `CountryVault#add` and the existing auto-advance check.

Ascend button (slot 40): `LIME_DYE` "Ready to ascend" when `EraManager.isReady`, else
`GRAY_DYE` with the unmet count; leader-only, calls `tryAdvance`, refreshes. Hidden when
`eras.settings.auto-advance` is true and the country would ascend by itself anyway —
config `menus.era.hide-ascend-on-auto`.

### `era-list` — 6 rows, paginated

One item per era in ladder order. Passed eras use their icon with a green name, the
current era glows, future eras show `GRAY_STAINED_GLASS_PANE`. Lore: requirements,
`base-chunk-limit` / `additional-chunks-per-player`, and the materials it unlocks
(first 8, then "+n more").

Uses an optional new key in `eras.yml`:

```yaml
eras:
  - id: copper
    display: "<gold>Copper Age"
    icon: COPPER_INGOT        # new, optional; defaults to AMETHYST_SHARD
```

### `path` — 6 rows

Without a path: a single `COMPASS` "Choose your country's path" opening `path-list`, plus
the hint line from `path-choose-hint`.

With a path:

```
. . . . P . . . .        P = path icon + description
. t t t t t t t .        t = one tier per configured tier, in era order
. . . . . . . . .
. . . n . a . . .        n = next unlock  a = abilities
L . . . . . . . b        L = all paths    b = back
```

Tier items: unlocked = `LIME_DYE` + glow, locked = `GRAY_DYE`, lore = tier display, the
era that unlocks it, the description lines, then one line per effect rendered from the
buff type (`attribute`, `potion`, `damage`, `drops`, `claim-limit`, `era-cost`, `ability`)
and its scope. The effect lines come from `lang/gui`, so the wording stays translatable.

### `path-list` — 6 rows, paginated

One item per path (icon from `paths.yml`, default `COMPASS`), lore = `description` +
tier count + "yours" marker. Left click opens `path-info`; shift-click chooses it
straight away. Both route through `PathManager.choose`, so `leader-only`,
`allow-change` and `announce-choice` behave exactly as with the command. When
`allow-change: false` the choose action goes through `confirm` first, worded as final.

### `path-info`

The `path` screen opened on another path: same tier track, plus a "Choose this path" button
that is only enabled when `PathManager.choose` would succeed (leader, not already locked in).

### `abilities` — 3–6 rows, sized to the ability count

One item per `AbilityBuff` (icon from `paths.yml`, default `BLAZE_POWDER`). Lore:
effects (`type` `amplifier` for `seconds`), target (`SELF` / `NEARBY` + radius /
`COUNTRY`), cooldown, scope conditions, broadcast flag.

- ready → glow, green name
- cooling → `GRAY_DYE`, amount = seconds left clamped to 1..64, red name with `mm:ss`
- out of scope → `BARRIER`, lore says which condition fails

Click closes the menu and calls `PathManager.use` so the player sees the effect and the
chat feedback. Cooldown counters tick via the shared refresh task
(`settings.refresh-interval-ticks`).

### `land` — 6 rows

| Slot | Item | Click |
| --- | --- | --- |
| 4 | `GRASS_BLOCK` summary: `used/limit`, era base, per-member bonus, path bonus, adjacency rule | — |
| 20 | `GRASS_BLOCK` Claim this chunk | `ClaimManager.claim` on the chunk the player stands in |
| 22 | `FILLED_MAP` Chunk map | open `land-map` |
| 24 | `BARRIER` Unclaim this chunk | `ClaimManager.unclaim`, via `confirm` when `menus.land.confirm-unclaim` |
| 49 | `ARROW` Back | back |

Both buttons respect `claim.leader-only` and show the reason in the lore when disabled,
so the failure is visible before the click.

### `land-map` — 6 rows

A 9×5 chunk grid (slots 0–44) centred on the viewer's chunk, north up, one pane per chunk:

| Pane | Meaning |
| --- | --- |
| `LIME_STAINED_GLASS_PANE` | your country |
| `LIGHT_BLUE_STAINED_GLASS_PANE` | ally |
| `RED_STAINED_GLASS_PANE` | at war |
| `ORANGE_STAINED_GLASS_PANE` | other country |
| `GRAY_STAINED_GLASS_PANE` | wilderness |
| glow on the centre pane | the chunk you stand in |

Lore per pane: `x, z`, world, owner. Left click on wilderness claims it, left click on
your own chunk unclaims it, right click recentres the map on that chunk. Adjacency,
limits and disabled worlds are enforced by `ClaimManager`, so the map cannot bypass any
rule — the only new capability is claiming a chunk you are not standing in, gated by
`menus.land-map.remote-claim` (default `true`; set `false` to make the map read-only and
keep claiming to the chunk under your feet).

Nav row: `45` re-centre on player, `49` legend, `53` refresh, `48` back.

### `vault`

The existing `VaultGui`, unchanged in behaviour. Two additions to the nav row:

- slot `contentSlots + 3`: `ARROW` back to `main`
- slot `contentSlots + 5`: `PLAYER_HEAD` Trusted members → `vault-trust` (leader only)

`vault-trust` is the `members` screen opened in trust mode: same list, click toggles
`Country#getTrusted`, lore states withdraw access first. Deposit and withdraw stay what
they already are — dragging items in and out of the vault window.

### `diplomacy` — 6 rows

| Slot | Item | Click |
| --- | --- | --- |
| 10 | `BLUE_BANNER` Allies (amount = count) | open `diplo-list` in ally mode |
| 12 | `RED_BANNER` Wars (amount = count) | open `diplo-list` in war mode |
| 14 | `PAPER` Pending offers (amount = count) | open `diplo-list` in offer mode |
| 16 | `BOOK` All countries | open `country-list` |
| 49 | `ARROW` Back | back |

`diplo-list` is one paginated screen with three modes; each entry is a country banner
opening `diplo-country`. Offer entries carry the seconds left and accept on click.

### `diplo-country` — 3 rows

Header banner with the target's leader, era, path, members, land and current relation.
Buttons appear only when the corresponding command would succeed:

| Relation | Buttons |
| --- | --- |
| neutral | Invite alliance · Declare war (`confirm`) |
| pending ally offer from them | Accept alliance · Declare war |
| ally | Break alliance (`confirm`) · Declare war (`confirm`) |
| at war | Offer peace / Accept peace |

Every button calls the same manager methods as `AllianceSub`, `WarSub` and `PeaceSub`,
including the leader check, the expiry check and the `announce.*` broadcasts.

### `country-list` — 6 rows, paginated

Every country as a `WHITE_BANNER`, sorted like `ListSub`, lore = leader, era, path,
members, land, relation to you. Click opens `country-info` — the `info` screen in
read-only mode with the `diplo-country` buttons appended for leaders. A `HOPPER` filter
button cycles all / allies / wars / neutral, and a `NAME_TAG` search button opens a text
input for a name fragment.

### `confirm` — 3 rows

| Slot | Item |
| --- | --- |
| 11 | `LIME_CONCRETE` Confirm |
| 13 | subject item, lore = what will happen (irreversible warnings in red) |
| 15 | `RED_CONCRETE` Cancel → back |

Used for disband, leave, declare war, break alliance, unclaim (optional), and choosing a
path when `allow-change: false`.

### `admin` — 6 rows (`countries.gui.admin`)

| Slot | Item | Click |
| --- | --- | --- |
| 11 | `BOOK` Countries | paginated country list → `admin-country` |
| 13 | `CLOCK` Eras overview | read-only `era-list` for the whole ladder |
| 15 | `COMPASS` Paths overview | read-only `path-list` |
| 31 | `COMMAND_BLOCK` Reload | `AdminCommand#reload` behind `confirm` |
| 49 | `BARRIER` Close | close |

### `admin-country` — 6 rows

| Slot | Item | Click |
| --- | --- | --- |
| 4 | banner, full country dump | — |
| 20 | current era + `←`/`→` at 19/21 | `setera` one step, or open `admin-era-picker` |
| 22 | current path | open `admin-path-picker` (includes a "none" entry) |
| 24 | `WRITTEN_BOOK` Admin criteria | open `admin-criteria` |
| 40 | `CHEST` Open their vault | opens `VaultGui` for that country |
| 49 | `ARROW` Back | back |

`admin-criteria` lists every `AdminRequirement` of the country's next era; click toggles
complete/revoke through the same code path as `/countryadmin complete|revoke`, which
also re-runs `checkAuto`.

## Framework

Twelve small classes, no scripting layer, no external GUI library.

```
gui/
  Menu.java          abstract InventoryHolder: services + viewer + parent menu, build() fills
                     the inventory, clicks are bound to slots while building, refresh()
                     redraws in place, openLater() defers opening to the next tick
  ListMenu.java      abstract paginated list; every browsable screen extends it, or uses
                     ListMenu.of(...) for the lambda form
  MenuListener.java  one listener: cancels everything in a Menu top inventory and forwards
                     the slot to the menu
  MenuRegistry.java  id -> factory, open(player, id, parent), tracks open menus for the
                     refresh task, owns Actions and TextInput
  Actions.java       one method per button, each delegating to the matching subcommand
  GuiConfig.java     gui.yml: settings, defaults, layout lookup
  Layout.java        one menus.<id> section; missing keys fall back to the coded defaults
  Icons.java         ItemStack builder (name, lore, amount, head owner, glint) + MiniMessage
  Lore.java          lore from language keys, multi-line keys split on newlines
  Materials.java     material name -> Material with a fallback
  ConfirmMenu.java   generic yes/no with a Runnable
  TextInput.java     chat capture with a timeout, then reopens the menu
gui/menu/
  MainMenu, InfoMenu, MembersMenu, InvitePickerMenu, InvitesMenu,
  EraMenu, EraListMenu,
  PathMenu, PathListMenu, AbilitiesMenu, PathEffects,
  LandMenu, LandMapMenu,
  DiplomacyMenu, OffersMenu, DiploCountryMenu, CountryListMenu,
  AdminMenu, AdminCountryMenu, AdminCriteriaMenu,
  Texts
```

Rules the framework enforces:

- **Buttons call subcommands.** `Actions` runs `CreateSub`, `LeaveSub`, `EraSub`, `PathSub`,
  `ClaimSub`, `VaultSub`, `AllianceSub`, `WarSub`, `PeaceSub` and the rest with the arguments
  a player would have typed, so permissions, rules and messages cannot drift from the command
  path. The admin screens run `/countryadmin ...` for the same reason. Only two actions are
  GUI-only: depositing from the era screen and claiming a chunk from the map.
- **Every screen re-reads state on build.** Menus hold a country id, never a `Country`
  instance, and close with `gui-country-gone` when it disappears while the menu is open.
- **All clicks in the top inventory are cancelled** except in `VaultGui`, which keeps its own
  deposit/withdraw handling.
- **One listener.** `getHolder() instanceof Menu` is the only dispatch check.
- **A shared refresh task** redraws open menus that report `live()` (abilities, offers,
  invites) every `settings.refresh-interval-ticks`; `0` disables it.
- **Back stack per viewer** through the `parent` reference, so `Back` works from any depth.

## gui.yml

Full file ships as `src/main/resources/gui.yml`. Shape:

```yaml
settings:
  enabled: true
  open-on-bare-command: true      # /country with no args opens the menu
  input-timeout-seconds: 30
  refresh-interval-ticks: 20      # 0 disables live redraws
  back-button: true
  sounds: { click: ..., success: ..., error: ..., volume: 1.0, pitch: 1.0 }
  filler: { enabled: true, material: GRAY_STAINED_GLASS_PANE }

defaults:
  era-icon: AMETHYST_SHARD
  path-icon: COMPASS
  ability-icon: BLAZE_POWDER
  country-icon: WHITE_BANNER
  nav:                            # column 0-8 on the bottom row, any menu height
    previous: { column: 0, material: ARROW }
    next: { column: 8, material: ARROW }
    page: { column: 4, material: PAPER }
    back: { column: 3, material: ARROW }
    close: { material: BARRIER }

menus:
  main:
    rows: 6
    title: menu-main-title        # optional; defaults to menu-<id>-title
    items:
      info: { slot: 10, material: WHITE_BANNER }
      # ...
  era:
    deposit-on-click: true
    hide-ascend-on-auto: false
    requirement-slots: [28, 29, 30, 31, 32, 33, 34]
    requirement-icons: { statistic: PAPER, time_in_era: CLOCK, members: PLAYER_HEAD, admin: WRITTEN_BOOK }
  land:
    confirm-unclaim: false
  land-map:
    width: 9
    height: 5
    remote-claim: true
    colours: { own: ..., ally: ..., war: ..., other: ..., wilderness: ... }
  path:
    tier-slots: [19, 20, 21, 22, 23, 24, 25]
```

Item names and lore come from `lang/gui/<language>.yml` under `item-<key>-name` and
`item-<key>-lore` — `gui.yml` owns the layout, the language file owns the words.
Paginated menus accept `content-slots` to place their entries, and may pin any navigation
button to an absolute slot with `items.<name>.slot` instead of the shared column.

Per-era, per-path, per-tier and per-ability icons live with the thing they describe:

```yaml
# eras.yml
eras:
  - id: copper
    icon: COPPER_INGOT

# paths.yml
paths:
  war:
    icon: NETHERITE_SWORD
    tiers:
      copper:
        icon: COPPER_INGOT
        effects:
          - type: ability
            id: rally
            icon: BLAZE_POWDER
```

All of them are optional; `defaults:` covers anything missing.

## lang/gui/en.yml

A fourth `Messages` instance (`lang/gui`) with its own prefix (`prefix.gui` in `config.yml`,
falling back to `prefix.default`), so menu text is translated in one file and never mixed
into the chat-command files. Titles are `menu-<id>-title`, buttons `item-<key>-name` and
`item-<key>-lore`, plus the state lines (`member-role-leader`, `path-tier-locked`,
`ability-cooling`, `land-chunk-own`, `confirm-war`, …).

Result messages — claim failures, invite errors, era not ready, ability cooldowns — reuse the
existing keys in `lang/en.yml`, `lang/eras/en.yml` and `lang/paths/en.yml`, because the
buttons run the same subcommands. The GUI adds no duplicate wording.

## Files

Added:

| File | Purpose |
| --- | --- |
| `src/main/resources/gui.yml` | layouts, icons, slots, sounds |
| `src/main/resources/lang/gui/en.yml` | menu-only strings |
| `src/main/java/.../gui/*.java` | framework (12 classes) |
| `src/main/java/.../gui/menu/*.java` | screens (21 classes) |
| `src/main/java/.../command/sub/MenuSub.java` | `/country menu` |

Changed:

| File | Change |
| --- | --- |
| `CountriesPlugin` | loads `gui.yml` and `lang/gui`, registers `MenuListener`, `TextInput` and the refresh task |
| `Services` | carries `guiConfig`, `guiMessages` and the `MenuRegistry` |
| `CountryCommand` | `menu` subcommand; a bare `/country` opens the menu |
| `AdminCommand` | `menu` action; `reload` also re-reads `gui.yml` and `lang/gui` |
| `VaultGui` / `VaultListener` | back and "members with access" buttons on the navigation row |
| `Era`, `Path`, `PathTier`, `AbilityBuff` | optional `icon` field |
| `Claims`, `Messages`, `BuffScope` | made three helpers public for the menus |
| `plugin.yml` | `cmenu` alias, `countries.gui`, `countries.gui.admin` |
| `config.yml` | `prefix.gui` |

## Coverage table

| Feature | Command | Screen |
| --- | --- | --- |
| Create country | `/country create` | `main-no-country` → chat input |
| Invite / accept | `/country invite`, `/accept` | `invite-picker`, `invites` |
| Leave / disband | `/country leave`, `disband` | `info` → `confirm` |
| Rename | `/country rename` | `info` → chat input |
| Info | `/country info` | `info` (own or any country) |
| List | `/country list` | `country-list`, with filter and search |
| Era progress | `/country era` | `era` |
| Era ladder | `/country era list` | `era-list` |
| Ascend | `/country era advance` | `era` ascend button |
| Path overview | `/path` | `path` |
| Path list / info | `/path list`, `/path info` | `path-list`, `path` on another path |
| Choose path | `/path choose` | `path-list` shift-click or `path` → `confirm` |
| Use ability | `/path use` | `abilities` |
| Claim / unclaim | `/country claim`, `unclaim` | `land`, `land-map` |
| Vault | `/country vault` | `vault` (existing window, new buttons) |
| Deposit / withdraw | `/country vault deposit/withdraw` | drag in `vault`; deposit also from `era` |
| Vault trust | `/country vault trust/untrust/trusted` | `members` |
| Alliances | `/country ally ...` | `diplomacy`, `offers`, `diplo-country` |
| War / peace | `/country war`, `peace` | `diplo-country`, `offers` |
| Admin criteria | `/countryadmin complete/revoke` | `admin-criteria` |
| Set era / path | `/countryadmin setera/setpath` | `admin-country` |
| Reload | `/countryadmin reload` | `admin` → `confirm` |
