# Ferrivoxel

Ferrivoxel is a Fabric client mod for Minecraft Java 26.3 that renders through Metal on Apple Silicon. It continues M3 Metal Lab and builds on [mcopt](https://github.com/noahdunnagan/mcopt) by Noah Dunnagan.

The fork adds a balanced profile that reduces allocation during chunk meshing and block entity sorting. When its terrain buffer grows, it skips copying large unused ranges. Revision 5 has been playtested on an M3 with 8 GB of unified memory. Performance varies with the world, settings and installed mods.

## Build and install

On an Apple Silicon Mac with macOS 15 or newer, an ARM64 JDK 25 and Xcode Command Line Tools, run:

```sh
./tools/build-m3-mac
```

Copy the Ferrivoxel JAR from `dist/` into a Fabric 26.3 instance. Remove any previous mcopt or M3 Metal Lab JAR first. Ferrivoxel uses the same Fabric IDs and uses `config/ferrivoxel.properties`. On upgrade it copies your existing `mcopt.properties` settings if the new file is absent. Set `profile=m3-balanced` for the balanced profile.

Sodium, Iris and MakeUp Ultra Fast shader packs are currently unsupported. See [the setup and benchmark guide](START-HERE.md) for configuration and performance comparisons.

## Credits and license

The upstream Metal renderer and much of the optimization work are by Noah Dunnagan. Ferrivoxel is an independent fork distributed under [Apache 2.0](LICENSE). See [NOTICE](NOTICE) for attribution and fork changes.
