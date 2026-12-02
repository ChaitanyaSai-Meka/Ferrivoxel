# Revision 2 validation — 2026-11-16

Host: Linux x86_64, JDK 25. No Apple GPU/SDK. No game launch performed.

Completed:

* Compiled all 229 production Java files (Metal and HUD) against actual Minecraft 26.3 dependencies,
  plus the four policy/primitive/parity/lookup test sources. Then compiled the diagnostic allocation test.
  Java exit 0. `-proc:none`: this is not a Mixin transformation or Gradle/native build test.
* Original growth/allocator suite passed: 1,835,121 assertions; deterministic seed.
* Primitive table: signed/raw float-bit keys, duplicate insertion, collisions, capacity exhaustion,
  concurrent readers/writers and stable values. Primitive ordering: empty, singleton, duplicates,
  negative/extreme positions, growth and reuse match stable object sorting.
* Actual OwnPosTable encode/decode parity: original boxed control and primitive variant each processed
  24,000 values, including exhaustion and special floats. Both returned digest 7868076667309938693,
  final table size 4096. This is deterministic behavioral evidence, not a full image test.
* Isolated lookup microbenchmark, five warm-up rounds and eight reported rounds, alternating order.
  All checksums matched. Boxed path allocated 16 bytes/hit; primitive path 0 bytes/hit in this workload.
  Linux x86_64 synthetic hits only; not JMH, not a Minecraft workload, not evidence of an M3 FPS gain.
  Raw timings vary substantially; no end-to-end speedup is inferred.
* Diagnostic allocation-state tests passed in separate JVMs: with frame logging on, encoder arrays
  were absent when encoder logging was off and present at original capacity when it was on.
* Frame comparison tool tested with a known 100 FPS synthetic trace and rejection of truncated captures.
* Shell syntax and Python compilation checks passed for the new tools.

Still required:

* Native Objective-C/C and Metal shader compilation on macOS, full Gradle/Loom build and Fabric launch.
* Real image correctness, thread/renderer lifecycle behavior and mod compatibility.
* M3 frame times, retained memory, allocation/copy costs, pressure/swap and thermal behavior.
* Validate no regressions across resource packs, level changes, transparency and many block entities.

Toolchain: Loom 1.17.21, Gradle 9.6.0 (distribution hash pinned), Loader 0.19.5,
Minecraft 26.3, Java 25. Native/framework requirements inherited from upstream.
No incomplete Java-only JAR is supplied as an installable Metal mod.


## Revision 3 — macOS 15.8.1 targeting, 2026-11-17

The source already used -mmacosx-version-min=15.0 and Metal language 3.0/3.1, but build and pre-launch
policies rejected macOS 15. Both policies now accept it. The native build uses xcrun and errors on
unguarded APIs newer than its 15.0 deployment target. A macOS SDK >=15 is required.

Tests: pure Java platform policy accepts 15.0, 15.8.1, 16 compatibility numbering and 26.x on arm64/aarch64;
rejects older versions, malformed versions, non-Mac OS and Intel Java. Shell build-gate tests use mocked
OS detection: 14.8 is blocked, 15.8.1 and 26.0 advance to the toolchain check. All existing pure Java tests pass.
Production Java recompiled against the actual 26.3 dependencies (230 sources; see JAVA-COMPILE-RESULT.txt).

Not run here: native compile/availability diagnostics, actual Metal probe, game launch and rendering on 15.8.1.
The new local smoke test checks a real Metal device, a 3.1 compute shader and GPU readback; it does NOT
validate the full renderer's mesh shaders, textures, presentation, windowing or third-party mods.
The upstream macOS 26 requirement is relaxed experimentally, not represented as upstream-supported.


## Revision 4 — Gradle test discovery fix, 2026-11-17

User's Mac output confirms the Metal probe passed on Apple M3 / macOS 15.8.1 / SDK 15.5,
then the build stopped at :metal:test because standalone main-method tests were not discoverable as
JUnit/TestNG tests. The deprecation notes were not the build failure.

Added gradle/m3-verification.gradle: seven JavaExec checks required by test/check/build. Framework
empty-discovery failure is disabled intentionally; explicit JavaExec checks still fail on nonzero exits.
Coordinate-table parity now asserts the known digest and size in both separate JVM runs.

Validated the EXACT verification script with Gradle 9.6.0 and JDK 25 in an isolated Java-plugin fixture,
using the real test sources, compiled production classes and actual 26.3 dependencies. The full
verification/test lifecycle passed (all seven checks executed). This fixture isolates test wiring from
the macOS-only native task; it does not claim a complete native/Loom build or game launch.

Negative test: forced an incorrect expected coordinate digest in the isolated fixture. Gradle stopped
at m3PositionOnCheck with AssertionError and exit 1, confirming that real failures remain fatal.
The forced mismatch is not included in the delivered project.
