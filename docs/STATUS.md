# VolkrCraft — Status

_Last verified: 2026-11-27_

## Where the project stands

**M0 (baseline) and M1 (on-device shell) are done.** The imported Minosoft tree compiles as a
JVM library, and an installable Android app now runs the touch pipeline and the intent bus on a
real device. There is still no renderer and no network.

| Check | Where | Result |
| --- | --- | --- |
| `:core` compiles | local + CI | **PASS** — 0 errors |
| `:core:boundaryCheck` | local + CI | **PASS** — 96 files of declared debt |
| `:input` compiles | local + CI | **PASS** |
| `:app:assembleDebug` | CI only | **PASS** — `volkrcraft-debug-apk`, ~0.9 MB |

No Android SDK exists on the development box, so `:app` is verified only by CI. `settings.gradle.kts`
includes it only when `ANDROID_HOME`/`ANDROID_SDK_ROOT` is set, which keeps local JVM work fast.

## Modules

| Module | What it is |
| --- | --- |
| `:core` | Imported Minosoft tree (protocol, data, physics, rendering) plus the boundary check |
| `:input` | VolkrCraft's own device-independent input layer. No dependencies at all |
| `:app` | Android shell: manifest, activity, canvas debug surface, touch source |

`:input` is deliberately separate from `:core`. The APK must not package Minosoft's desktop
dependencies (JNA, zstd natives, Netty, LWJGL) just to reach the intent layer, and `:core` can
depend on `:input` later without a cycle. Our code lives under `de.volkrcraft`, never under
`de.bixilon.minosoft`, so re-importing upstream cannot overwrite it.

## What the shell actually does

`TouchInputSource` turns pointer events into intents: a stick gives movement, buttons give held
actions, the hotbar strip gives a slot, and any pointer that misses a control becomes a look drag.
`IntentBus` converts that into one snapshot per tick with press/release edges derived centrally.
`ControlSurfaceView` draws the controls and a live readout of the bus (axes, held/pressed/released,
hotbar slot, pointer count, frame rate) on a plain canvas.

Everything drawn is throwaway debug chrome. The layout data, the geometry mapping and the intent
layer are not.

## Provenance of the imported code

- Upstream: <https://github.com/Bixilon/Minosoft> (GPL-3.0)
- Commit: `18a17f311c8a0f52185a9065d096416b9bf2885d` (`master`, fetched 2026-11-27)
- Import: `tools/import-minosoft.sh <path-to-Minosoft-checkout>` copies the upstream `de/bixilon`
  tree, the root `example/` package (required by a texture-buffer helper) and upstream resources.

## The debt allowlist

`tools/boundary-allowlist.txt` lists every imported file still touching a desktop-only API
(`android.*` is banned outright; `javafx.*` and `org.lwjgl.*` are banned unless listed). The check
fails in both directions, so the list can only shrink deliberately. Regenerate with
`tools/refresh-allowlist.sh` when a change is genuinely intended.

## Next

1. **Wire the intent layer to a player.** Right now intents are displayed, not consumed. The
   consumer belongs in `:core`, not `:app`.
2. **Network gate (M2).** Netty over Android sockets, login, chat — the piece no one has verified
   on ART and the highest risk in the whole project.
3. **Rendering.** GLES 3.1 backend behind the existing `RenderSystem` factory seam.
