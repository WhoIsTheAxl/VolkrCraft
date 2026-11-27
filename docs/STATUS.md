# VolkrCraft — Status

_Last verified: 2026-11-27_

## Where the project stands

| Milestone | State |
| --- | --- |
| M0 — baseline build | **done** |
| M1 — on-device touch shell | **done** |
| M2 — network gate | **built and tested; not yet run on a device** |

The riskiest assumption in the whole port — that a Netty channel with Minecraft framing runs on
Android — now has a working client behind it. Status ping and offline-mode login both work, with
compression. It has not been exercised on real hardware yet.

| Check | Where | Result |
| --- | --- | --- |
| `:core` compiles | local + CI | **PASS** |
| `:core:boundaryCheck` | local + CI | **PASS** — 96 files of declared debt |
| `:input` compiles | local + CI | **PASS** |
| `:net` protocol tests | local + CI | **PASS** — 3 tests |
| `:app:assembleDebug` | CI only | **PASS** — `volkrcraft-debug-apk`, ~2.0 MB |

No Android SDK exists on the development box, so `:app` is verified only by CI. `settings.gradle.kts`
includes it only when `ANDROID_HOME`/`ANDROID_SDK_ROOT` is set.

## Platform constraint discovered

**minSdk is 26 (Android 8.0), and it cannot be lowered while Netty 4.2 is in use.** R8 refuses to dex
Netty because it relies on `MethodHandle.invokeExact` and `VarHandle`, which Android only supports
from API 26. This is a platform requirement, not a build setting to tweak.

## Modules

| Module | What it is |
| --- | --- |
| `:core` | Imported Minosoft tree (protocol, data, physics, rendering) plus the boundary check |
| `:input` | Device-independent input layer. No dependencies |
| `:net` | Netty-only client: framing, varint/string/zlib primitives, status ping, offline login |
| `:app` | Android shell: network panel, touch debug surface, manifest |

Our code lives under `de.volkrcraft`, never under `de.bixilon.minosoft`, so re-importing upstream
cannot overwrite it. `:net` exists separately from `:core` because `:core` would drag JNA, zstd
natives, jline and a JavaFX dependency into the APK.

## What the network gate does

Connects over Netty, sends a handshake, then either a status request or a login start (protocol
758, Minecraft 1.18.2). It handles Set Compression and both the compressed and uncompressed frame
paths. It stops at login success: play state, keepalive, chunk streaming and encryption are out of
scope deliberately.

An online-mode server replies with an encryption request, which needs a Microsoft account login.
The app reports that plainly instead of failing obscurely.

Tests drive the client against a fake in-process server, so they need no internet and no real
Minecraft server: status JSON round-trip, login with an uncompressed frame, login with a threshold
of zero (forced zlib path).

## The debt allowlist

`tools/boundary-allowlist.txt` lists every imported file still touching a desktop-only API
(`android.*` is banned outright; `javafx.*` and `org.lwjgl.*` are banned unless listed). The check
fails in both directions, so the list can only shrink deliberately.

## Next

1. **Run the gate on the device.** Everything here is verified on a JVM and in an APK build; the
   claim "Netty works on Android" is still an inference until the panel reports a real server's
   status JSON on the tablet.
2. **Decide the fate of `:net`.** Either it stays the thin client while `:core`'s desktop
   dependencies are stripped, or `:core`'s own `StatusSession`/`ClientNetwork` replaces it once
   they can be packaged.
3. **Then rendering:** GLES 3.1 backend behind the existing `RenderSystem` factory seam.
