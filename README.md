# Optium

**Adaptive server performance control for Minecraft 1.21.11.**

Optium measures the server's rolling tick time and automatically lowers view distance during sustained lag, then gradually restores it when the server recovers. This reduces chunk delivery and tracking work under load without permanently locking the server to a low distance.

### Features

- Server-side only; clients do not need to install the mod.
- Adaptive view distance: defaults to 10 chunks, scales down to 6 during sustained slow ticks, and slowly climbs back after recovery.
- Adaptive simulation distance: lowers simulation distance together with view distance (default floor 4) and restores it after recovery.
- Adaptive random tick speed: reduces the world's `randomTickSpeed` in step with view-distance reductions (default floor 1) to lower crop, fire and random block work under load.
- Configurable simulation distance (default 6 chunks) to cap nearby active simulation.
- Staggers block-entity ticking across game ticks (default: each block entity ticks once every 10 ticks), spreading work across the interval. This deliberately slows block-entity machines and is configurable. This behavior is server-wide, including modded block entities.
- Hysteresis and consecutive sample thresholds prevent rapid distance oscillation.
- `/optium status` reports active distances, adaptive state, random tick speed, and average server tick time.
- `/optium reload` reloads settings live. `/optium` without arguments shows status.
- Invalid settings are reported and do not replace the active configuration.
- Auto-updater: creates `config/optium-updater.json` and checks for updates every 10 minutes (configurable).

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
  "blockEntityTickInterval": 10,
  "adaptiveSimulationDistance": true,
  "minimumSimulationDistance": 4,
  "adaptiveRandomTickSpeed": true,
  "minimumRandomTickSpeed": 1
}
```

View and simulation distances must be from 2 to 32; simulation distance cannot exceed the configured maximum view distance. Set `adaptiveViewDistance` to `false` to keep the configured view distance fixed. Tick thresholds are in milliseconds. Distances are evaluated every `sampleIntervalTicks` (100 ticks, about five seconds by default), and require the configured number of consecutive overloaded or healthy samples before changing by one chunk. The minimum distance cannot exceed the configured view distance. `blockEntityTickInterval` must be from 1 to 20: at 10, block entities are distributed across ten phases and each ticks once every ten game ticks. This reduces per-tick spikes but makes furnaces, hoppers, redstone-adjacent machines, and other block-entity behavior run more slowly; set it to `1` to retain vanilla tick frequency.

`minimumSimulationDistance` must be between 2 and the configured simulation distance. `minimumRandomTickSpeed` must be between 0 and 100. When adaptive random tick speed is enabled, the original `randomTickSpeed` gamerule is restored on reload and reduced only while view distance is scaled down.

### Auto-updater

When the updater is installed, Optium creates `config/optium-updater.json` on startup:

```json
{
  "enabled": true,
  "checkIntervalMinutes": 10,
  "updateUrl": "https://raw.githubusercontent.com/passingthekey/optium/main/update.json",
  "downloadUrl": "https://github.com/passingthekey/optium/releases/latest/download/optium-1.0.1.jar"
}
```

The updater checks on startup and every `checkIntervalMinutes` minutes (minimum 1). If the remote `version` is newer, it downloads the JAR and its detached `.sig`, verifies the Ed25519 signature with the embedded public key, and stages the update to replace the mod JAR when the server stops. Updates that are unsigned or fail verification are discarded. The mod requires the updater to be present; without it, restricted modules and optimization features do not initialize.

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
