# VolkrCraft — Status

_Last verified: 2026-11-27_

## Where the project stands

**Milestone M0 (baseline build) is done.** The entire Minosoft source tree is imported into a
single JVM module, `:core`, and it compiles cleanly.

| Check | Command | Result |
| --- | --- | --- |
| Kotlin compile | `./gradlew :core:compileKotlin` | **PASS** — 0 errors (warnings only) |
| Desktop-boundary check | `./gradlew :core:boundaryCheck` | **PASS** — 96 files of declared debt |
| CI | `.github/workflows/build.yml` | runs both of the above on JDK 17 |

Nothing is running on Android yet. There is no `:app` module, no GLES backend and no APK.

## Provenance of the imported code

- Upstream: <https://github.com/Bixilon/Minosoft> (GPL-3.0)
- Commit: `18a17f311c8a0f52185a9065d096416b9bf2885d` (`master`, fetched 2026-11-27)
- Import: `tools/import-minosoft.sh <path-to-Minosoft-checkout>` copies the upstream
  `de/bixilon` tree, the root `example/` package (required by
  `gui/rendering/system/base/texture/.../TextureBuffer.kt`) and upstream resources.
- Files imported: ~2,996. Nothing is excluded at the baseline — excluding `gui` was tried and
  produced ~7,700 errors, because core backbone classes (`PlaySession`, `ChatComponent`,
  `BlockState`, …) reference the GUI tree. Subtraction happens later, guided by the boundary
  allowlist, not by deleting directories up front.

## The debt allowlist

`tools/boundary-allowlist.txt` lists every imported file that still touches a desktop-only API
(`android.*` is banned outright; `javafx.*` and `org.lwjgl.*` are banned unless listed).
`boundaryCheck` fails the build in **both** directions:

- a file that imports a banned package but is not on the list fails the build, and
- a file that is on the list but no longer needs it also fails the build.

That second rule is what keeps the debt from rotting: the list can only shrink by accident-free
conviction, never silently grow. Regenerate with `tools/refresh-allowlist.sh` when a change is
genuinely intended.

Real coupling to remove, measured on the imported tree:

- JavaFX: 59 upstream files import it (50 of them in `gui/`). Only a handful of symbols actually
  survive in core code: `javafx.scene.text.Text`, `TextFlow`, `javafx.scene.image.Image`,
  `javafx.application.Platform`.
- LWJGL: `org.lwjgl.system.MemoryUtil` in `util/KUtil.kt` and
  `util/collections/{MemoryOptions,BufferFloatList,FragmentedFloatList,BufferIntList}.kt`.
  These want a plain-Java primitive-buffer replacement, not an Android shim.

## Known Android-hostile dependencies in the tree

`oshi-core` (JNA), `zstd-jni`, `jcl-core`, `clikt`/`jline` (terminal), Netty epoll natives,
LWJGL, JavaFX. Each is either replaced, made optional, or isolated behind a boundary.

## Next steps

1. **Write `docs/` + plan artifact fixes** — record the `local/` package finding
   (`LocalConnection`, `LocalChunkManager`, `FlatGenerator`, `MemoryStorage`): an integrated
   local world does exist upstream, so a single-player flat world is a realistic M1 target.
2. **M1 — `:app` module skeleton**: Android application module, minSdk 24, AGP + Gradle wrapper,
   CI job that builds a debug APK (`assembleDebug`) and uploads it as a workflow artifact.
3. **M2 — login + chat on device, no GL** (the CI gate that must pass before any rendering work):
   Netty over Android sockets, MS auth token flow, chat text rendered in a plain Android view.
4. After that: GLES 3.1 rendering backend, shader porting, then world rendering.

## Constraints to keep in mind

- No Android SDK on the development box, so only `:core` can be verified locally. APK builds
  are proven in CI.
- Bash backgrounding does not survive a command returning; long builds run in the foreground
  under `timeout`, incrementally.
- Kotlin 2.4.0 requires Gradle ≥ 8.14.4 (wrapper is pinned to 8.14.4, `gradle-8.7` in the local
  tools dir is only used to bootstrap the wrapper).
