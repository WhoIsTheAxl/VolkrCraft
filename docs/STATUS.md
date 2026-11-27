# VolkrCraft — Status

_Last verified: 2026-11-27_

## Where the project stands

| Milestone | State |
| --- | --- |
| M0 — baseline build | **done** |
| M1 — on-device touch shell | **done** |
| M2 — network gate | **done** |
| M3 — renderer on the tablet | **in progress**: EGL + GLES 3.1 clear-colour surface built, awaiting a device look |

The riskiest assumption in the whole port — that a Netty channel with Minecraft framing runs on
Android — is confirmed on hardware. The tablet received a live server's full status JSON over
Netty (Hypixel, protocol 758, 27k players), and its login attempt reached the encryption-request
packet of a premium server, which the client reports instead of failing. Offline-mode login and
compression are covered by the JVM tests.

| Check | Where | Result |
| --- | --- | --- |
| `:core` compiles | local + CI | **PASS** |
| `:core:boundaryCheck` | local + CI | **PASS** — 96 files of declared debt |
| `:input` compiles | local + CI | **PASS** |
| `:net` tests | local + CI | **PASS** — 8 tests (3 protocol, 5 address resolution) |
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
| `:app` | Android shell: network panel, touch debug surface, render test screen, manifest |
| `:render` | Android GL: EGL context, GL thread, `RenderBackend` seam, backends |

Our code lives under `de.volkrcraft`, never under `de.bixilon.minosoft`, so re-importing upstream
cannot overwrite it. `:net` exists separately from `:core` because `:core` would drag JNA, zstd
natives, jline and a JavaFX dependency into the APK.

## What the network gate does

Connects over Netty, sends a handshake, then either a status request or a login start (protocol
758, Minecraft 1.18.2). It handles Set Compression and both the compressed and uncompressed frame
paths. It stops at login success: play state, keepalive, chunk streaming and encryption are out of
scope deliberately.

Addresses behave like the Java client: an empty port means `_minecraft._tcp.<host>` SRV first, then
25565, and each SRV target is tried in turn. On Android dnsjava needs a `Context` to read the active
network's DNS servers, which `VolkrCraftApp` supplies; without it the lookup fails and the plain
address is used.

An online-mode server replies with an encryption request, which needs a Microsoft account login.
The app reports that plainly instead of failing obscurely.

Tests drive the client against a fake in-process server, so they need no internet and no real
Minecraft server: status JSON round-trip, login with an uncompressed frame, login with a threshold
of zero (forced zlib path).

## The render seam

`:render` owns the window side: `RenderSurfaceView` creates the EGL display, a 24-bit depth / 8-bit
stencil ES 3 window config, an ES 3.1 context (falling back to "highest ES 3.x" when a driver
rejects the minor version), the window surface and the thread all of it lives on. A `RenderBackend`
only ever sees a current context, in a fixed order: `create`, `resize`, `drawFrame`…, `close`.

That split is the Android answer to Minosoft's own `RenderSystem` + `RenderSystemFactory` +
`WindowFactory` seams: replacing the current `ClearColorBackend` with the real Minosoft
`RenderSystem` adapter later touches no surface code. The clear colour is Minosoft's default sky, so
the next step inherits the frame the game would have produced.

The render test screen shows what the driver reported (`GL_VERSION`, renderer, vendor, ES version)
on top of the cleared frame, which is what makes the tablet run diagnostic instead of decorative.
`GLSurfaceView` is deliberately not used: Minosoft's `Rendering.start()` owns its own loop, so the
port has to own the context too.

## The debt allowlist

`tools/boundary-allowlist.txt` lists every imported file still touching a desktop-only API
(`android.*` is banned outright; `javafx.*` and `org.lwjgl.*` are banned unless listed). The check
fails in both directions, so the list can only shrink deliberately.

## First device test (2026-11-27)

The panel ran on the tablet and reported `AnnotatedConnectException: Connection refused` for
`mc.play-pixelworld.co.uk:25704`. That server was offline at the time: its SRV record points at
port 25689, and an independent status API also failed to reach it. The error was therefore the
client telling the truth, not a crash — the JVM path had already been proven against a live server
(Hypixel returned its status JSON).

What the test did expose: the client ignored SRV records, so a hostname whose real port differs
would never have worked even with the server up. Fixed in `AddressResolver`.

## Next

1. **Optionally confirm an offline-mode login on the device.** The same code path is proven against
   the fake server (uncompressed and threshold-0 compressed frames), and the device proved the
   handshake, framing and read loop; this is now a nice-to-have, not a gate.
2. **Decide the fate of `:net`.** Either it stays the thin client while `:core`'s desktop
   dependencies are stripped, or `:core`'s own `StatusSession`/`ClientNetwork` replaces it once
   they can be packaged.
3. **Rendering, next steps:** look at the cleared frame on the tablet, then draw a quad through a
   shader, then a texture, then chunk sections through the same seam.
