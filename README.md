# Optium

**Adaptive server performance control for Minecraft 1.21.11.**

Optium measures the server's rolling tick time and automatically lowers view distance during sustained lag, then gradually restores it when the server recovers. This reduces chunk delivery and tracking work under load without permanently locking the server to a low distance.

### Features

- Server-side only; clients do not need to install the mod.
- Adaptive view distance: defaults to 10 chunks, scales down to 6 during sustained slow ticks, and slowly climbs back after recovery.
- Configurable simulation distance (default 6 chunks) to cap nearby active simulation.
- Staggers block-entity ticking across game ticks (default: each block entity ticks once every 10 ticks), spreading work across the interval. This deliberately slows block-entity machines and is configurable. This behavior is server-wide, including modded block entities.
- Hysteresis and consecutive sample thresholds prevent rapid distance oscillation.
- `/optium status` reports active distances, adaptive state, and average server tick time.
- `/optium reload` reloads settings live. Both commands require operator permission level 2.
- Invalid settings are reported and do not replace the active configuration.
- Built-in auto-updater: checks `update.json` on startup and downloads a newer release JAR when available, applying it on the next server restart.

### Configuration

The server creates `config/optium.json` on its first start:

```json
{
  "viewDistance": 10,
  "simulationDistance": 6,
  "adaptiveViewDistance": true,
  "minimumViewDistance": 6,
  "highTickTimeMs": 45.0,
  "recoveryTickTimeMs": 32.0,
  "overloadedSamplesToReduce": 2,
  "healthySamplesToIncrease": 6,
  "sampleIntervalTicks": 100,
  "blockEntityTickInterval": 10
}
```

View and simulation distances must be from 2 to 32; simulation distance cannot exceed the configured maximum view distance. Set `adaptiveViewDistance` to `false` to keep the configured view distance fixed. Tick thresholds are in milliseconds. Distances are evaluated every `sampleIntervalTicks` (100 ticks, about five seconds by default), and require the configured number of consecutive overloaded or healthy samples before changing by one chunk. The minimum distance cannot exceed the configured view distance. `blockEntityTickInterval` must be from 1 to 20: at 10, block entities are distributed across ten phases and each ticks once every ten game ticks. This reduces per-tick spikes but makes furnaces, hoppers, redstone-adjacent machines, and other block-entity behavior run more slowly; set it to `1` to retain vanilla tick frequency.

### Auto-updater

On startup, Optium fetches the release metadata from:

`https://raw.githubusercontent.com/passingthekey/optium/main/update.json`

If the `version` in that file is newer than the installed mod version, the updater downloads the JAR from `download_url` (or the configured fallback release URL) together with the detached signature file at `<download_url>.sig`, verifies the Ed25519 signature against the public key embedded in the updater, checks that it is a Fabric mod JAR, and stages it next to the installed JAR. Unsigned or incorrectly signed downloads are discarded. The staged JAR replaces the old one when the server stops (using a small detached helper if the file is locked), and the new version loads on the next restart.

### Requirements

- Minecraft Java Edition 1.21.11
- Fabric Loader
- Fabric API
- Java 21 or newer

Optium adjusts server distance settings; it does not promise a specific FPS or TPS increase. Results depend on the server, world, player count, and chosen distances.

### Build

Run `gradlew.bat build` on Windows (or `./gradlew build` on macOS/Linux). The built mod JAR is written to `build/libs/`.

### License

MIT
