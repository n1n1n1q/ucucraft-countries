# Building Dynmap with Paper 26.x support

Upstream Dynmap (`webbukkit/dynmap`) does not support Paper 26.x yet — its
NMS helper layer doesn't recognize 26.x internals and the plugin disables
itself on load. A community fork adds a `paper-helper-26x` module built
against Paper's real 26.x mappings via paperweight userdev. This doc
covers building that fork yourself.

Fork used: `taranovegor/dynmap`, branch `feat/paper-26.1`
(fork of `webbukkit/dynmap`, real dev, coherent commit history — reviewed
before building).

Our own fork: `annastasyshyn/dynmap` (fork of `taranovegor/dynmap`) — this
is where local patches go. Cloned at `/Users/anya/UCUCRAFT/dynmap`.

Branch layout, as of 2026-08-20:

| Branch | On our fork | On taranovegor | `paper-helper-26x` |
| --- | --- | --- | --- |
| `v3.0` | yes | yes | no |
| `feat/paper-26.1` | not yet | yes | yes |

Only `feat/paper-26.1` can build a jar that runs on Paper 26.x — `v3.0`
tops out at `bukkit-helper-121-11` and disables itself on load. Any patch
meant for the live server has to land on `feat/paper-26.1`, so our fork
needs that branch pulled in from upstream before patching.

## Option A: use the already-built jar

A verified build already exists at:
```
/Users/anya/UCUCRAFT/ucucraft-countries/notes/Dynmap-3.9-SNAPSHOT-spigot.jar
```
(the same jar is deployed at `ucucraft-countries/run/plugins/`; both copies
are byte-identical, `md5 9a20c6c610e16917f1f1fde3c399281e`)
Built from the fork branch above, tested live on Paper 26.2 (see
`## Deploying` / `## Rendering` below for how to install and confirm it).
Just copy it into your server's `plugins/` folder — skip straight to
"Deploying".

Note: the fork has no GitHub Releases or CI artifacts of its own, so
there's no official "download" link for newer commits — if the branch
moves forward, Option B is the only way to get an updated jar. Don't
substitute a jar from somewhere else (e.g. a PR comment attachment) —
those have no verifiable provenance; anyone can attach a file to a
comment. This local jar is trustworthy specifically because it was
compiled here from a reviewed source branch, not downloaded.

## Option B: build from source

Use this if the fork has new commits, you need a different Paper 26.x
build number, or you just don't trust a jar you didn't compile yourself
(reasonable default).

## Requirements

- JDK 25 (the `paper-helper-26x` module compiles with
  `sourceCompatibility/targetCompatibility = VERSION_25`)
- Network access (first build pulls a full Paper 26.x mapped dev bundle
  via paperweight, plus dependency jars for every legacy MC version
  Dynmap still supports — expect a large download on first run)

Check available JDKs:
```
/usr/libexec/java_home -V
```

If Gradle's own launcher is pinned elsewhere (e.g. via
`~/.gradle/gradle.properties` → `org.gradle.java.home`), override it
per-command with `-Dorg.gradle.java.home=...` rather than changing the
global setting — the launcher JDK and the project's toolchain are
independent knobs.

### Steps

1. Clone the branch:
   ```
   git clone --branch feat/paper-26.1 --single-branch \
     https://github.com/taranovegor/dynmap.git
   cd dynmap
   ```

2. Build the Paper 26.x helper module (validates against real Paper
   26.x mappings via paperweight):
   ```
   ./gradlew -Dorg.gradle.java.home=<path-to-jdk25> \
     :paper-helper-26x:build --console=plain
   ```
   First run takes a while (downloads vanilla server jar, runs
   codebook/mache remapping, applies Paperclip + dev bundle patches).

3. Build the full plugin jar (spigot module bundles every version
   helper, including `paper-helper-26x`):
   ```
   ./gradlew -Dorg.gradle.java.home=<path-to-jdk25> \
     :spigot:shadowJar --console=plain
   ```
   Output: `target/Dynmap-<version>-spigot.jar`

   Known flake: this module also fetches mapped jars for old
   Spigot/Bukkit versions (1.13 through 1.21) from `repo.mikeprimm.com`.
   A slow/timed-out fetch fails the whole build with a `Read timed out`
   — just rerun the same command, Gradle resumes from cache.

4. Verify the jar is the right one before deploying:
   ```
   unzip -p target/Dynmap-*-spigot.jar plugin.yml
   ```
   Confirms `main: org.dynmap.bukkit.DynmapPlugin` and the version
   string.

## Local patches

Fixes we carry on our own fork on top of upstream.

### Campfire modellist version predicate

`DynmapCore/src/main/resources/models_1.txt`, line 1640:

```diff
-[1-14-]modellist:id=campfire,data=12,data=13,data=14,data=15,box=...
+[1.14-]modellist:id=campfire,data=12,data=13,data=14,data=15,box=...
```

One character. `[1-14-]` is not a valid version range, so the line was
skipped and the campfire `data=12` modellist never registered; the
`patchrotate` on line 1642 then had no model to rotate and logged this on
**every** server start:

```
[dynmap] Invalid rotate error - line 1642 of file: models_1.txt
```

Bug is upstream in `webbukkit/dynmap` (present on both `v3.0` and
`feat/paper-26.1`), not something the Paper 26.x fork introduced. Exactly
one occurrence of the malformed predicate in the file, against 141 correct
`[1.14-]` ones. Cosmetic — it only breaks one campfire orientation on the
web map — but it is noise on every boot.

The jar in `notes/` predates this patch, so it still logs the error.

## Deploying

Drop the jar into your server's `plugins/` folder and restart (Dynmap
only loads at boot — hot-dropping the jar into a running server's
`plugins/` dir does nothing until restart).

Confirm it actually enabled on 26.x by checking the log for:
```
[dynmap] version=26.x-...-... (MC: 26.x)
...
[dynmap] Enabled
```
No `Enabled` line, or an `unsupported platform` message, means the
fork's version check didn't match your exact Paper build — check the
fork's commit log for newer patches.

## Rendering

Fresh worlds have no map tiles until chunks are visited or a full
render is triggered. In-game (needs op or `dynmap.*` perm) or console:
```
/dynmap fullrender <world>
/dynmap cancelrender      # abort an in-progress fullrender
/dynmap stats             # progress / tile-render throughput
```
Web UI defaults to `http://<server-ip>:8123`.
