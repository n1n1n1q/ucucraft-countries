# Testing and known bugs

This file feeds the repo's GitHub issues. Each `###` entry under **Known bugs** becomes a Bug issue, and each one under **To test** a Testing issue. After adding entries, run `python3 scripts/sync_issues.py <path to this checkout>` from [ucucraft/.github](https://github.com/ucucraft/.github). It opens the missing issues and writes their numbers after the headings. When an issue is closed, remove its entry.

## Known bugs

No known bugs. Recent fixes covered menu icons facing the viewer, banners and heads on the overlay, and the player's own model behind an open menu.

## To test

### Countries, ranks and diplomacy · #5

**Kind:** Needs testing · **Environment:** scratch Paper 26.4 server, two or three real clients

- [ ] Create, invite (expires after 60 s), accept, leave, disband and rename, with a Ukrainian name and an apostrophe
- [ ] Promote, demote and kick follow rank permissions from `config.yml`
- [ ] Flags from a held banner and from `/country flag design`
- [ ] Diplomacy: war and peace change PvP on claimed land in `war-only` mode

### Land claims and protection · #6

**Kind:** Needs testing

- [ ] Claim, remote claim within `claim.remote-radius`, unclaim, the adjacency rule and the era-based chunk allowance
- [ ] Protection for building, containers, buckets, explosions, fire and mob griefing
- [ ] `/country map` and the Dynmap claims layer agree
- [ ] `CountriesAPI#canBuild` answers correctly for Farming and Skills

### Raids, breach charges and social rating · #7

**Kind:** Needs testing · **Environment:** two countries with real players

- [ ] Land opens to outsiders only while a non-AFK citizen is near and for 5 minutes after
- [ ] Chests stay locked; doors open; the intruder alert is anonymous and delayed by Shadows and Thief
- [ ] Grace for new countries, the shield after a raid, and damage restored 30 minutes later, also across a restart
- [ ] A breach charge opens closed land but never chests, and the owners hear it
- [ ] Social rating drops for griefing and recovers; `/country rating` and the placeholders show it

### Eras and paths · #8

**Kind:** Needs testing

- [ ] Era requirements and the vault; `/country admin complete`, `revoke` and `setera`
- [ ] Material gating per era, and BlockShips ship recipes unlocking by era
- [ ] Each of the five paths: choose, buffs at Copper, Golden and Netherite, scopes such as own claims, night and sneaking, and `/path use`

### Charter Hall menus · #9

**Kind:** Needs testing · **Environment:** real client with the Countries pack

- [ ] `/country`, the registry, the land map and the flag menu with mouse, keyboard and controller-like input
- [ ] `/country ui size` and leaving a menu by walking, taking damage or teleporting
- [ ] `/country admin uitest` finds no leftovers after switching to `/climate` and back
- [ ] A player who declines the pack gets a clear message
