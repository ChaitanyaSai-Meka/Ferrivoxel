# Optimization review — 2026-11-16

This is a targeted review of primary project documentation and mcopt source, not an exhaustive audit
of every optimization mod. No comparative runtime benchmark was possible on the Linux development host.
A scope limit is not a defect, and an old issue is not proof of a current M3 regression.

| Project | Work it already does | Relevant limit / evidence | Implication |
|---|---|---|---|
| Sodium | Renderer replacement and frame-time optimization | Maintainer issue #2214 discusses Apple OpenGL limits and Rosetta overhead in 2023; it is historical evidence, not a current 26.3 test. | Benchmark a current 26.3 build; do not assume it fails on M3. |
| Lithium | General game/simulation optimization | Its stated focus does not replace the graphics backend. | Useful CPU work can coexist conceptually; compatibility with this fork remains untested. |
| FerriteCore | Memory representation/deduplication optimizations | Technical summary includes older, version-specific measurements. | Do not project those savings onto 26.3; this is not a Metal renderer. |
| C2ME | Concurrent chunk pipeline/world generation | Project documents compatibility considerations for custom generators. | Chunk throughput is not the same as steady render FPS; no M3 failure established here. |
| Dynamic FPS | Lower resource use when backgrounded, idle or on battery | Project moved from GitHub to Codeberg. | This has a different goal from increasing active gameplay FPS. |
| mcopt | Native Apple Metal backend, own terrain mesher and Apple-specific tuning | Requires Apple Silicon/macOS 26+/Java 25; alpha. Current own-renderer build excludes Sodium, and direct OpenGL mods cannot draw through Metal. | Most concrete starting point for a Metal fork; native runtime validation required. |

## Sources

* Fabric 26.3 toolchain: https://fabricmc.net/2026/09/15/263.html
* Sodium: https://github.com/CaffeineMC/sodium
* Historical Apple discussion: https://github.com/CaffeineMC/sodium/issues/2214
* Lithium: https://github.com/CaffeineMC/lithium
* FerriteCore technical summary: https://github.com/malte0811/FerriteCore/blob/main/summary.md
* C2ME: https://github.com/RelativityMC/C2ME-fabric
* Dynamic FPS: https://github.com/juliand665/Dynamic-FPS
* mcopt: https://github.com/noahdunnagan/mcopt

## Source finding behind this fork

At upstream commit 7b1d0fb49b4aa03f0a8ebd31a42f93c5fa1cbc6c:

* `metal/src/main/java/mcopt/metal/MetalBackend.java` creates an SDL Metal window and a MetalDevice.
* `metal/src/main/native/mcmetal.m` implements native Metal calls; `metal/build.gradle` links Apple's Metal framework.
* `OwnTerrain.growArena` uses max(capacity * 2, capacity + need * 2), allocates a new buffer,
  copies the old capacity and queues the old buffer for later release. The old/new overlap is intentional for correctness.
* `OwnArenaSizing` pre-reserves a larger buffer only under specific distance/layout/GPU conditions.
  Its condition uses `gpuCores < maxGpuCores`; an 8-core GPU does not meet a max of 8.
  Disabling that reservation therefore need not change behavior on an M3 with 8 or 10 GPU cores.
* The upstream profile already includes a compile-region release optimization and other memory work;
  it would be incorrect to describe it as ignoring memory.

Inference: a smaller arena growth ratio can reduce unused allocation capacity and individual growth peaks,
which may matter on a memory-constrained unified-memory system. Countervailing cost: more growth/copy events.
No confirmed bug or measured M3 performance failure is asserted.

## Metal assessment

A full renderer is required; a Fabric setting cannot translate arbitrary OpenGL calls to native Metal.
This fork reuses upstream's native Metal implementation. It does not add a second backend or wrap
OpenGL with a promise of automatic acceleration. Renderer identity must be checked at runtime.
Upstream also mentions Minecraft's Vulkan/MoltenVK path in MetalBackend's source comment;
this project does not benchmark or modify that alternative.

The fork changes arena sizing only. It does not claim broad shader support, universal mod compatibility,
reduced macOS memory pressure, thermal improvements, or superiority to upstream/Sodium without tests.

## Revision 2: source-level follow-up

Read Sodium's ArenaAggregator and DefragmentingBufferArena at commit
1d8b33dc01bfa365b0574eae082f15ac5b9be5b4. These balance buffer sharing, reuse,
fragmentation and copy budgets. The lesson is not to lower growth indiscriminately: a smaller allocation
can increase later copying. No Sodium source has been copied into this fork.

Read FerriteCore's technical summary at commit 0cef1f2add1f1329aa6e690e8e292acd625c5c6d:
compact representations and removing redundant objects are useful directions; historical savings cannot
be applied to 26.3. No FerriteCore source has been copied into this fork.

Reviewed Fabulously Optimized's README and INCLUDED-MODS.md:
https://github.com/Fabulously-Optimized/fabulously-optimized/blob/main/INCLUDED-MODS.md
It is a curated modpack, not one rendering algorithm. Its listed components span terrain rendering,
entity culling, immediate rendering, game logic, memory and background resource use. Its existing
Sodium-oriented integration is not evidence that all those mods work on this Metal backend.
This was a composition review, not a source audit of each included mod.

Concrete local source targets: OwnPosTable used boxed Integer keys/values in a repeated meshing lookup;
OwnVisible sorted objects with a capturing comparator; FrameLog allocated encoder arrays whenever frame
logging was enabled, despite encoder logging being a separate option. Revision 2 addresses these paths.
The first two are performance hypotheses until game benchmarks; the last is an exact 32 MiB reduction
in allocated array payload in the frame-logging-only configuration, verified by allocation-state tests.

No current Mac-specific defect in Sodium, Lithium or FerriteCore was established by this review.
The primitive table does not assume an M3 CPU instruction set and may also help other hardware;
this fork's renderer remains Apple Metal-specific. Optimizations need not be CPU-specific to benefit M3.


## macOS 15 API review (revision 3)

Apple's own game-porting sample describes residency sets as available starting in macOS 15:
https://github.com/apple/game-porting-toolkit/blob/main/samples/StartingAGamePortWithMetal/08%20-%20MetalRendering/README.md
Apple's MSL specification lists Metal 3.1 for macOS 14+:
https://developer.apple.com/metal/Metal-Shading-Language-Specification.pdf
Local native sources request Metal 3.0/3.1 and already target macOS 15.0. No MTL4 identifiers were found.
This is preliminary source/API evidence, not an exhaustive compatibility certificate. The build's new
availability-error flags and on-device probe provide the next checks. No Apple SDK was present on the Linux host.
