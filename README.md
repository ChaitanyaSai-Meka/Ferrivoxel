# Ferrivoxel

Ferrivoxel is a Fabric client mod for Minecraft Java 26.3 that renders through Metal on Apple Silicon. It continues M3 Metal Lab and builds on [mcopt](https://github.com/noahdunnagan/mcopt) by Noah Dunnagan.

The fork adds opt-in native Metal shaders and a balanced performance profile that reduces allocation during chunk meshing and block entity sorting. When its terrain buffer grows, it skips copying large unused ranges. The native shader and its in-game controls have been playtested on an M3 with 8 GB of unified memory. Performance varies with the world, settings and installed mods.

## Build and install

On an Apple Silicon Mac with macOS 15 or newer, an ARM64 JDK 25 and Xcode Command Line Tools, run:

```sh
./tools/build-m3-mac
```

Copy the Ferrivoxel JAR from `dist/` into the `mods` folder of a Minecraft Java 26.3 instance with Fabric Loader 0.19.5 or newer. The game requires native ARM64 Java 25. Remove any previous mcopt or M3 Metal Lab JAR first. Ferrivoxel uses the same Fabric IDs and uses `config/ferrivoxel.properties`. On upgrade it copies your existing `mcopt.properties` settings if the new file is absent. Set `profile=m3-balanced` for the balanced profile.

Sodium and Iris are unsupported. Ferrivoxel's native shader runs on its own Apple Metal renderer. See the setup guide for the separate, limited MakeUp block-damage experiment. [Setup and benchmark guide](START-HERE.md)

## Native Metal shader

Open **Options → Video Settings → Ferrivoxel Shaders…**, set **Native Shader** to **ON**, and choose a preset. **Done** saves and applies changes. **Escape** discards unsaved edits. A new configuration uses the `m3-balanced` performance profile on the next launch. If the terrain renderer or Metal was disabled at launch, enable it and restart Minecraft.

For manual setup, add these lines to `config/ferrivoxel.properties` and relaunch.

```properties
profile=m3-balanced
mcopt.own.shader=true
mcopt.own.shader.preset=balanced
```

Turn **Video Settings → Improved Transparency** **OFF** for native water and screen-space reflections (SSR).

| Shader preset | Shadow resolution | Shadow range | SSR, god rays, entity shadows |
| --- | ---: | ---: | --- |
| `fast` | 512 | 48 blocks | Off |
| `balanced` (default) | 1024 | 64 blocks | On |
| `ultra` | 2048 | 96 blocks | On |

Shadows, post-processing, clouds, bloom, foliage waving, and wetness default to on in all three presets. Override individual settings in the config or with `-Dmcopt.own.<option>=<value>`. Shader options are `shader`, `shader.preset`, `shadows`, `shadowRes`, `shadowRange`, `entityShadows`, `ssr`, `post`, `clouds`, `bloom`, `godrays`, `waving`, and `wetness`. JVM flags override file settings and individual settings override preset defaults.

Matched rainy scenes on M3 averaged 119.5–119.8 submit FPS at 120 Hz VSync and 1600×1000. With the Balanced shader preset, peak shader texture allocation was **17.30 MiB** (18,137,088 bytes) with shaders enabled and **0 B** with shaders disabled. [Option details and capture setup](START-HERE.md#native-metal-shader)

## Credits and license

The upstream Metal renderer and much of the optimization work are by Noah Dunnagan. Ferrivoxel is an independent fork distributed under [Apache 2.0](LICENSE). See [NOTICE](NOTICE) for attribution and fork changes.
