# Ferrivoxel build and configuration guide

**Objective:** improve gameplay frame times and memory efficiency on an Apple Silicon M3,
using mcopt's existing native Metal renderer as the foundation. This is an unofficial experimental fork.
The Metal backend and many renderer optimizations come from Noah Dunnagan’s Apache-2.0-licensed mcopt. Ferrivoxel’s opt-in native shader and settings screen are fork additions. See NOTICE for attribution.

**Native shader v1:** built and playtested in Fabric 26.3 on an Apple Silicon M3 Mac.
The Linux measurements below apply to the earlier Java optimization checks. Gameplay performance varies by scene, settings, and installed mods.

## Gradle build fix in revision 4

The previous version reached `:metal:test` but failed because Gradle could not discover JUnit/TestNG tests.
Our tests are standalone main-method assertion programs. They now run explicitly as seven Gradle JavaExec
checks, required by `test`, `check` and therefore `build`. A failing check stops the build.
The empty framework-test discovery is allowed only because these explicit checks do the verification.
The coordinate checks now assert the known result in both modes rather than merely printing it.

Run the normal `./tools/build-m3-mac` command. No test-skipping flags are needed.

## macOS 15.8.1 changes in revision 3

* Both build-time and Java pre-launch checks admit native Apple Silicon macOS 15.x, including 15.8.1.
* Native compilation uses the selected Apple SDK via xcrun, targets 15.0, and treats unguarded newer API use as an error.
* Requires a macOS 15+ SDK, available through suitable Xcode Command Line Tools; a newer SDK is fine.
* Before the full build, a local Metal probe checks the actual device, MSL 3.1 compilation and GPU compute/readback.
  It reports residency-set creation. This smoke test does not validate the full renderer or all shaders.
* Java 25 and ARM64 requirements remain. Intel/Rosetta Java and macOS 14 or older remain blocked.

Re-download and extract this revision into a NEW folder to avoid overwriting any local edits.
Run `./tools/build-m3-mac` from the extracted ferrivoxel directory.
If the probe or native compiler fails, keep the entire error output; do not remove the checks.
This section describes the earlier macOS compatibility change.

## Optimization changes retained from revision 2

| Change | Target | Important scope |
|---|---|---|
| Primitive exact-position table | Repeated integer boxing / concurrent-map lookups during chunk meshing | Fixed 8192-slot atomic table, 64 KiB payload; preserves raw coordinate keys and existing 4096-code limit. More initial storage than an empty lazy map. |
| Primitive visible-list ordering | Capturing comparator and object sorting on the render path | Reuses key/reference buffers; stable tie order; clears references after use and resets on level changes. The JDK primitive sort may still allocate internal workspace for some inputs. |
| Allocate encoder-log buffers only when requested | Diagnostic memory overhead | Avoids 32 MiB array payload when frame logging is enabled but encoder logging is disabled. This does not save 32 MiB during normal logging-disabled gameplay. |
| Configurable frame-capture length and comparison tool | Reliable evaluation without excessive diagnostic memory | Measures submitted-frame intervals, CPU time and allocation from upstream FrameLog; does not measure displayed frames or total GPU memory. |

`profile=m3-balanced` enables the first two changes while retaining upstream arena growth.
`profile=indie` leaves both disabled for controlled comparisons.
The earlier `profile=m3-memory` experiment remains separate: 150% arena growth and no speculative
pre-reservation. Smaller growth can mean more copying and worse frame times; it is NOT automatically
combined with m3-balanced. No profile changes resolution, render distance, simulation or terrain geometry.

## Evidence so far

* Both coordinate-table implementations produced the same code/decode digest over 24,000 encodes,
  including table overflow, raw NaN payloads, signed zero and infinities.
* Deterministic tests cover table collisions, concurrent reads and writes, full-table termination,
  stable ordering, reused buffers and allocator fragmentation.
* An isolated Linux x86_64/JDK 25 lookup microbenchmark measured **16 allocated bytes per boxed-map hit
  versus zero per primitive-table hit** in its synthetic workload. Primitive lookup was faster in those trials.
  This is NOT a Minecraft, Apple Silicon or FPS result. See LOOKUP-MICROBENCH-LINUX.csv and the benchmark source.
* The earlier Java compile and benchmark record is documented in VALIDATION.md.

## Build on your Mac

Requirements: Apple Silicon, macOS 15+ (15.8.1 is the requested experimental target), ARM64 JDK 25, Xcode Command Line Tools, Python 3 and network access.
This fork lowers the upstream macOS 26 policy to a macOS 15 deployment target.
The build and launch version gates admit macOS 15.8.1, which was used for the M3 shader checks.

From this extracted directory:

```sh
./tools/build-m3-mac
```

If executable permissions were lost:
`chmod +x gradlew tools/release tools/test-m3 tools/build-m3-mac`.

Output: `dist/ferrivoxel-0.3.0-alpha.2-ferrivoxel.3.jar`.
The script checks architecture/JDK, runs pure-Java and comparison-tool tests, builds native and Java code,
then verifies package contents. It does not install mods or modify an instance.

Create a separate Fabric 26.3 instance using Loader 0.19.5 or newer, with a copy of a test world.
This renderer cannot be combined with Sodium or another mcopt JAR; its upstream mod ID is retained.
Sodium-dependent Iris and Better Block Entities are not supported. Begin without other rendering mods.
This fork does not bundle Fabric API. Do not paste a Fabulously Optimized mod list into this instance:
that pack's Sodium-based integration is a separate compatibility combination.

For manual performance-profile setup, edit `config/ferrivoxel.properties`:

```properties
profile=m3-balanced
```

Restart when switching profiles. Individual config keys override profiles; JVM flags override both.
For isolated tests, use `profile=indie` plus ONE of:

```properties
mcopt.m3.primitivePositions=true
mcopt.m3.primitiveVisibleOrder=true
```

Remove both overrides before comparing indie against m3-balanced. Retain the same explicit settings in both runs.

## Native Metal shader

Open **Options → Video Settings → Ferrivoxel Shaders…**, set **Native Shader** to **ON**, and choose a preset. **Done** saves and applies changes. **Escape** discards unsaved edits. A new configuration uses the `m3-balanced` performance profile on the next launch. If the terrain renderer or Metal was disabled at launch, enable it and restart Minecraft.

For manual setup, add these lines to `config/ferrivoxel.properties` and relaunch.

```properties
profile=m3-balanced
mcopt.own.shader=true
mcopt.own.shader.preset=balanced
```

Turn **Video Settings → Improved Transparency** **OFF** for native water and SSR. When Improved Transparency is enabled, Minecraft uses its OIT water draw. Ferrivoxel displays a notice in the shader screen and logs a warning once per session.

`profile=m3-balanced` selects the renderer performance profile. `mcopt.own.shader.preset` selects shader quality. Choose `fast`, `balanced`, or `ultra` in the config or with `-Dmcopt.own.shader.preset=fast`. Individual settings in the config override preset defaults. A JVM flag overrides the same key in the config. For example, `-Dmcopt.own.ssr=true` enables SSR with the fast preset.

| Setting | Fast | Balanced (default) | Ultra |
| --- | --- | --- | --- |
| `mcopt.own.shadowRes` | 512 | 1024 | 2048 |
| `mcopt.own.shadowRange` | 48 | 64 | 96 |
| `mcopt.own.ssr` | false | true | true |
| `mcopt.own.godrays` | false | true | true |
| `mcopt.own.ssao` | false | true (6 taps) | true (8 taps) |
| `mcopt.own.glowingOres` | false | true | true |
| `mcopt.own.entityShadows` | false | true | true |
| `mcopt.own.shadows`, `mcopt.own.post`, `mcopt.own.clouds`, `mcopt.own.bloom`, `mcopt.own.waving`, `mcopt.own.wetness` | true | true | true |

Use the keys above in the config, or prefix each key with `-D` in the JVM arguments.

- `mcopt.own.shader` defaults to false. It requires the native Metal backend and `mcopt.own=true`, supplied by `profile=m3-balanced`.
- `mcopt.own.shadows` controls the directional shadow map. `mcopt.own.entityShadows` also requires shadows. Shadow resolution is rounded down to a power of two in 512–2048, and shadow range is a half-extent in blocks clamped to 32–160.
- `mcopt.own.ssr` controls screen-space reflections on the classic transparency path for water, translucent ice, stained glass and panes, and tinted glass. Packed and blue ice plus clear glass use a Fresnel sheen. `mcopt.own.waving` requires the quad-record path (`mcopt.own.mesh.qrec=true`).
- `mcopt.own.post` controls fullscreen grading and atmospheric fog. `mcopt.own.clouds`, `mcopt.own.bloom`, and `mcopt.own.godrays` require post-processing.
- **Ambient Occlusion (SSAO)** in **Ferrivoxel Shaders…** updates `mcopt.own.ssao` live and requires post-processing. Version `.3` narrows contact shading and softens it on already-dark surfaces to preserve detail in torch-lit corners.
- **Glowing Ores & Sculk** in **Ferrivoxel Shaders…** updates `mcopt.own.glowingOres` live. It lights mineral flecks, crystal details, and sculk tendrils using the original textures. Torches, lava, and other standard emitters have their own path.
- Backlit foliage subsurface scattering (SSS) gives leaves and plants a warm, albedo-tinted glow in Overworld sunlight. Skylight and shadow visibility limit the effect in sheltered areas.
- Cold and snowy Overworld biomes get 360° Northern Lights that cross the zenith. Biome transitions ease over about 2.5 seconds. The aurora stays visible in regular snowfall and dims further during thunderstorms.
- `mcopt.own.godrays` also controls daytime underwater sunbeams. The beams stay anchored in 3D as you swim and use scene depth to stop behind terrain.
- The Overworld composite adds height-weighted valley mist at dawn and during local rain. `mcopt.own.wetness` separately controls rain darkening and puddle sheen using local biome precipitation.
- Placed block light uses a warm-white palette that preserves block colors. MakeUp-inspired dynamic light from held torches, lanterns, and other emitters tapers smoothly into darkness, and first-person emissive items remain lit.

The balanced shader was verified at 120 Hz VSync on an Apple M3 with 8 GB of unified memory, macOS 15.8.1, a 4 GiB Java heap, and a 1600×1000 framebuffer at render distance 17 and simulation distance 12. Peak shader texture allocation was **17.30 MiB** (18,137,088 bytes), with **0 B** for shader textures when disabled. In a matched 12-second sunset canopy scene, version `.3` recorded 119.3 submit FPS and a 9.39 ms p99. FrameLog measures frame submissions, and performance will vary with the scene and settings.

## Verify Metal

Check Minecraft's renderer/debug/system report for `Metal` / `Metal 3 (mcopt)`.
A loaded mod is not proof of backend selection. OpenGL/Vulkan runs must not be labeled native Metal runs.
Upstream creates an SDL Metal window, Metal device and native Metal buffers. Direct OpenGL drawing mods
remain a compatibility limitation; Distant Horizons configured for OpenGL may trigger upstream fallback.
Do not force Metal past that safeguard.

## Capture comparable measurements

For BOTH profiles use identical world, route, resolution, render distance, power mode and background apps.
Use fresh game processes; alternate A–B–B–A. Test standing scenes, pre-generated flight, new terrain,
block-entity-heavy scenes and repeated level changes. Visually check water/transparency, block entities and menus.

Add these identical diagnostic settings for both profiles:

```properties
mcopt.own.int.frameLog=true
mcopt.m3.frameLogMaxFrames=65536
mcopt.own.growthStats=true
```

Do not enable encoder logging unless investigating GPU encoders. The frame log retains the FIRST 65536
submitted intervals, then stops recording; choose a larger cap (up to 524288) for long/high-FPS runs.
Quit normally to write `framelog.csv` in the game directory. Copy it after EACH run; the next run overwrites it.
The capture includes startup/menus; select matching in-world windows rather than treating all rows as gameplay.
Record the timing of route start in each run. The comparison tool's skip is seconds after the first CSV row.

Example ONLY if each route starts 60 seconds after its first captured row:

```sh
python3 tools/compare-frames.py baseline.csv balanced.csv --skip-seconds 60 --duration-seconds 180
```

The tool rejects captures too short for that window. It reports average submit FPS, nearest-rank p95/p99,
1% low (reciprocal of mean slowest 1% intervals), CPU time, allocated KiB/frame and long-frame counts.
If routes start at different offsets, trim the captures to matching route starts first; do not compare unlike phases.
Frame instrumentation itself has cost. Capture with it identically on both sides, then confirm with it disabled.

Record Activity Monitor memory pressure and swap alongside Java heap and process memory.
Optional read-only process sampler (replace PID with the GAME's Activity Monitor PID):

```sh
python3 tools/sample-mac-memory.py --pid 12345 --seconds 180 --out run-A-memory.csv
```

RSS is not total unified GPU memory. vm_stat and swap are system-wide and affected by other apps.
Do not interpret reduced allocations per frame as an equal reduction in retained RAM.

## Next work depends on the capture

If chunk compilation dominates: inspect mesher costs, temporary object rates and queued builds.
If render submission dominates: inspect passes, state changes and visible-list work.
If GPU time dominates: inspect overdraw/culling/encoder timing at fixed visual settings.
If memory pressure dominates: inspect live geometry, staging and retired-buffer overlap before changing reuse budgets.
A new multi-arena allocator or occlusion rewrite requires separate correctness and M3 measurement work;
neither is claimed implemented in this revision.

## For the coding agent on your Mac

Read START-HERE.md and VALIDATION.md, run tools/build-m3-mac, and resolve actual build failures
without removing compatibility guards or tests. Create a separate instance, verify native Metal,
then compare indie, each isolated toggle, and m3-balanced. Return macOS version, M3 GPU core count,
RAM, renderer identity, build output, latest.log, per-run framelog.csv and memory samples.
Do not install over an existing instance or overwrite worlds. Report measurements, not predicted FPS.

Upstream: https://github.com/noahdunnagan/mcopt
Pinned commit: 7b1d0fb49b4aa03f0a8ebd31a42f93c5fa1cbc6c.
Fork version: 0.3.0-alpha.2-ferrivoxel.3. See LICENSE, NOTICE, UPSTREAM-README.md and RESEARCH.md.

## MakeUp Ultra Fast 9.6 block damage milestone

Place the original MakeUp-UltraFast-9.6.zip from [Modrinth release 9.6](https://modrinth.com/shader/makeup-ultra-fast-shaders/version/t4YRxQug)
in the instance's shaderpacks folder. Keep it zipped. Add the following to config/ferrivoxel.properties and restart:

```properties
profile=m3-balanced
mcopt.makeup96.damage=true
```

The Metal backend compiles the pack's Low gbuffers_damagedblock vertex and fragment programs for the ordinary
crumbling draw. The destroy-stage sampler, transformed UVs, projection, block depth and multiplicative
blend come from Minecraft. Color attachment zero serves as the pass's single draw buffer.
The pack does not sample scene depth, a previous frame or a screen-sized intermediate in this pass.
The game supplies alpha testing for the destroy-stage overlay through the compatibility wrapper.
The separate translucent OIT variants and all other pack programs use the stock renderer.

In Survival in the Overworld, hold attack on a stone block with an empty hand, then release before it breaks.
Watch the crack pattern advance and disappear. Vanilla draws cracks too. For a visual A/B,
repeat under the Blindness effect about 3.3 blocks from the face. The stock fragment program fogs the crack
overlay, whereas the pack's damage fragment uses the destroy texture directly. Check latest.log for
"Loaded MakeUp 9.6 Low gbuffers_damagedblock". Set mcopt.makeup96.damage=false and restart to compare.
