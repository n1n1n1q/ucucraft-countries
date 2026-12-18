# UCUCraft Countries agent guide

Start with `src/main/resources/eras.yml` for milestones and reserves. Ship IDs map to era IDs under `blockships.eras` in `src/main/resources/config.yml`. `BlockShipsGate` handles recipes and provides `ShipEraAccess` to the fleet plugin. Keep stable era IDs when reordering the progression.

[Country commands and configuration](docs/README.md) · [Menu framework and its tests](docs/UI.md) · [Datapack recipes](datapack) · [Plugin conventions](https://github.com/ucucraft/ucucraft-map/blob/main/CONVENTIONS.md) · [Workspace map](https://github.com/ucucraft/ucucraft-map/blob/main/WORKSPACE_MAP.md)

Build from this checkout with Java 25 and `sh gradlew build`.
