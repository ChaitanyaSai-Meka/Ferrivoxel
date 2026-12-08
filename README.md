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

Version `.2` adds ice and tinted or stained glass SSR, a Fresnel sheen on opaque ice and clear glass, and low Overworld mist at dawn or during local rain. Puddles and wet sheen respect biome precipitation. Placed torches and lanterns preserve block colors, and held light sources illuminate nearby terrain with a warm MakeUp-inspired falloff or a cool soul-light tint. First-person emissive items are lit in dark caves.

| Shader preset | Shadow resolution | Shadow range | SSR, god rays, entity shadows |
| --- | ---: | ---: | --- |
| `fast` | 512 | 48 blocks | Off |
| `balanced` (default) | 1024 | 64 blocks | On |
| `ultra` | 2048 | 96 blocks | On |

Shadows, post-processing, clouds, bloom, foliage waving, and wetness default to on in all three presets. Individual settings in `config/ferrivoxel.properties` override preset defaults, and `-Dmcopt.own.<option>=<value>` overrides the config. [Full list of settings](START-HERE.md#native-metal-shader)

Version `.3` adds backlit foliage subsurface scattering (SSS) and tighter depth-only ambient occlusion (SSAO) for torch-lit interiors. The live **Glowing Ores & Sculk** toggle in **Ferrivoxel Shaders…** uses `mcopt.own.glowingOres`. It defaults to `false` on Fast and `true` on Balanced and Ultra. Only mineral flecks, selected crystal pixels, and sculk details emit light.

Cold Overworld nights gain 360° aurora curtains that sweep overhead, ease across biome borders, and stay visible in regular snowfall. Daytime underwater sunbeams are anchored in 3D world space and stop at scene depth. They share the `mcopt.own.godrays` toggle with surface sunbeams.

The Balanced shader was verified on M3 at 120 Hz VSync and 1600×1000. Peak shader texture allocation was **17.30 MiB** (18,137,088 bytes) enabled and **0 B** disabled. [Capture setup](START-HERE.md#native-metal-shader)

## Credits and license

The upstream Metal renderer and much of the optimization work are by Noah Dunnagan. Ferrivoxel is an independent fork distributed under [Apache 2.0](LICENSE). See [NOTICE](NOTICE) for attribution and fork changes.
