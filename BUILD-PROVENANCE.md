# Build provenance

Ferrivoxel builds its Apple Silicon native library from source. The installable JAR includes that library and the source-built `mcopt-fps` module from this repository. The project and its upstream attribution are covered by [LICENSE](LICENSE) and [NOTICE](NOTICE).

## Tracked binary audit

The inventory covers tracked files in Git. Build output under `dist/` and Gradle's build directories is generated locally or in CI.

| Tracked file | Origin | SHA-256 |
| --- | --- | --- |
| [`gradle/wrapper/gradle-wrapper.jar`](gradle/wrapper/gradle-wrapper.jar) | Official Gradle wrapper inherited unchanged from mcopt. The checked-in wrapper properties select Gradle 9.6.0 and pin the distribution checksum. The wrapper JAR matches Gradle's official checksum. | `497c8c2a7e5031f6aa847f88104aa80a93532ec32ee17bdb8d1d2f67a194a9c7` |
| [`metal/src/main/resources/mcopt/metal/preload.txt.gz`](metal/src/main/resources/mcopt/metal/preload.txt.gz) | Compressed text list of Java class names inherited unchanged from mcopt. `Preload.java` reads it as text. | `8dc02e5301307947ec14fac35a00c84173743d82c851994b0768216aee8a3085` |

Both files match [Noah Dunnagan's mcopt at commit `7b1d0fb49b4aa03f0a8ebd31a42f93c5fa1cbc6c`](https://github.com/noahdunnagan/mcopt/tree/7b1d0fb49b4aa03f0a8ebd31a42f93c5fa1cbc6c). The wrapper can also be checked against the [Gradle 9.6.0 release checksums](https://gradle.org/release-checksums/#9.6.0). The audit found no tracked prebuilt native libraries, compiled Metal libraries, loose bytecode, or Ferrivoxel release packages.

## Native source and packaging

- [`metal/src/main/native/`](metal/src/main/native) contains `mcmetal.m`, `mclod.m`, `lodseam.m`, `lodmesh.c`, `lodnoise.c`, `rec.m`, `mcown.m`, `mccap.m`, `mcmetal.h` and `lodmesh.h`. These are C and Objective-C.
- The source shaders are [`mcopt/lod/columns.metal`](metal/src/main/resources/mcopt/lod/columns.metal), [`mcopt/lod/seam.metal`](metal/src/main/resources/mcopt/lod/seam.metal), [`mcopt/own/terrain.metal`](metal/src/main/resources/mcopt/own/terrain.metal) and [`mcopt/rec/rec.metal`](metal/src/main/resources/mcopt/rec/rec.metal) under `metal/src/main/resources/`. Metal compiles them from source at runtime. [`tools/metal-probe.m`](tools/metal-probe.m) is a build-time test program.
- [`metal/build.gradle`](metal/build.gradle) uses Xcode Clang to build ARM64 `libmcmetal.dylib` for macOS 15 or newer. The resulting library is embedded at `natives/libmcmetal.dylib`. Its direct dynamic dependencies are Apple system frameworks and libraries provided by the macOS SDK and operating system. [Apple SDK documentation](https://developer.apple.com/documentation/metal)
- The Java modules live in [`metal/src/main/java`](metal/src/main/java) and [`fpshud/src/main/java`](fpshud/src/main/java). [`tools/bundle.py`](tools/bundle.py) combines the module JARs for distribution.

## Dependency pins

These are the build and Java dependencies Ferrivoxel uses directly or through Fabric Loader. Minecraft provides its own Java and native libraries at runtime, including the LWJGL bindings below. The Ferrivoxel JAR omits the launcher libraries and Gradle dependencies.

| Dependency | Exact version and upstream |
| --- | --- |
| Java toolchain in CI | [Eclipse Temurin ARM64 JDK 25.0.5+8](https://github.com/adoptium/temurin25-binaries/releases/tag/jdk-25.0.5%2B8) |
| Gradle and Fabric Loom | [Gradle 9.6.0](https://gradle.org/release-checksums/#9.6.0), [Fabric Loom 1.17.21 and its build dependency pins](https://maven.fabricmc.net/net/fabricmc/fabric-loom/1.17.21/fabric-loom-1.17.21.pom) |
| Minecraft Java, including Blaze3D and RenderPearl | [Minecraft Java 26.3 and its complete dependency manifest](https://piston-meta.mojang.com/v1/packages/4142ce6c33c3325c3da35162a1db19d4dc8b4677/26.3.json) |
| Fabric Loader | [0.19.5](https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.19.5/fabric-loader-0.19.5.jar), with [Sponge Mixin](https://github.com/FabricMC/Mixin) `0.17.4+mixin.0.8.7`, [MixinExtras](https://github.com/LlamaLad7/MixinExtras) `0.5.5`, and [OW2 ASM](https://asm.ow2.io/) `9.10.1` (`asm`, `asm-analysis`, `asm-commons`, `asm-tree`, `asm-util`) |
| Fabric API modules (compile only) | [fabric-renderer-api-v1 17.0.15+79385d0b5d](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-renderer-api-v1/17.0.15+79385d0b5d/), [fabric-api-base 2.0.6+fcdff87f5d](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api-base/2.0.6+fcdff87f5d/) |
| LWJGL renderer bindings supplied by Minecraft | [LWJGL 3.4.3](https://github.com/LWJGL/lwjgl3/releases/tag/3.4.3) for `lwjgl`, `lwjgl-sdl`, `lwjgl-spvc` and `lwjgl-shaderc`, including their macOS ARM64 native artifacts. The native upstream projects are [SDL 3.4.14](https://github.com/libsdl-org/SDL/releases/tag/release-3.4.14), [SPIRV-Cross 0.68.0 (commit `6328376`)](https://github.com/KhronosGroup/SPIRV-Cross/commit/6328376) via `lwjgl-spvc:3.4.3`, and [Shaderc 2026.3](https://github.com/google/shaderc/tree/v2026.3). |
| Java libraries supplied by Minecraft | [DataFixerUpper](https://github.com/Mojang/DataFixerUpper) `10.0.21`, [fastutil](https://github.com/vigna/fastutil) `8.5.18`, [JOML](https://github.com/JOML-CI/JOML) `1.10.9`, [JSpecify](https://github.com/jspecify/jspecify) `1.0.0`, [SLF4J API](https://github.com/qos-ch/slf4j) `2.0.17`, [Mojang Logging](https://libraries.minecraft.net/com/mojang/logging/1.7.12/logging-1.7.12.pom) `1.7.12` and [Mojang Text to Speech](https://libraries.minecraft.net/com/mojang/text2speech/1.19.12/text2speech-1.19.12.pom) `1.19.12`. |

The pinned Mojang manifest lists the rest of Minecraft's dependencies, including native classifiers, download URLs and checksums. [Minecraft 26.3 manifest](https://piston-meta.mojang.com/v1/packages/4142ce6c33c3325c3da35162a1db19d4dc8b4677/26.3.json)

## Public build verification

[Build Ferrivoxel release](.github/workflows/build-release.yml) runs on the GitHub-hosted Apple Silicon `macos-15` runner on pushes to `main` or `v*` tags, and by manual dispatch. It verifies the wrapper checksum and runs `./tools/build-m3-mac --allow-no-metal-device`. The Metal device probe is skipped only if the runner reports that no system Metal device is available. The native compile and disabled shader source parity check still run. The regular local build requires the Metal probe.

The **Verify packaged arm64 library and print SHA-256** step extracts the JAR's `natives/libmcmetal.dylib`, checks that it matches the just-built ARM64 library byte for byte, and prints SHA-256 checksums for both that library and the installable JAR. The run publishes the JAR as the `ferrivoxel-macos-arm64` artifact. For a distribution review, provide the run URL, its source commit and both logged checksums, and submit the JAR from that run.
