# What the tablet's hardware forces on the design

**The device's specs are in [`../TABLET_SPEC.md`](../TABLET_SPEC.md) (measured 2026-12-30): read that first.** It replaced the old spec list that stood here. This page keeps only
what the specs mean for this app, the owner's facts about the network, and what the owner's apps measured themselves.

| `TABLET_SPEC.md` | What it means here |
|---|---|
| Processor and graphics (section 3) | Keep main-thread work tiny, no startup JIT storms, ship a baseline profile if possible, keep hardware acceleration on, little overdraw. |
| Android 10 Go (sections 8, 9) | `minSdk 29`. Anything newer must be behind `Build.VERSION.SDK_INT` guards (the same APK should still run on Android 16). The low-memory killer is aggressive. |
| Memory (section 4) | No `largeHeap`; keep our own heap < ~25 MB. 1 live WebView (+1 for an opener), hibernate the rest. Handle `onRenderProcessGone`, `onTrimMemory`. |
| 32-bit only (section 3) | Ship **no native code** of our own. |
| Old security patch and WebView (sections 8, 11) | The app cannot fix either: detect, show in About, warn on the new-tab page. |
| Storage not encrypted (section 5) | Persist as little sensitive data as possible, `allowBackup=false`, a private window leaves nothing, recommend a screen lock. |
| Screen (section 6) | Compact width: vector icons, `sp` text, >=48 dp targets, honour the font scale. Frame budget 15.3 ms. |
| One user (section 8) | No multi-user handling needed. |
| Three-button navigation (section 6) | Still avoid edge-swipe gestures in our own UI: the setting can change. |
| **Internet only via phone hotspot** (owner) | Metered, variable latency, may drop or have "no internet"; carrier sits in the path. -> data-frugal defaults, cache-first when offline, never reload background tabs at start, HTTPS-first (cleartext can be tampered with), confirm large downloads, data-used counter, no background traffic except a tiny weekly conditional list refresh, helpful "hotspot has no internet" error page. |
| **No Google Play Store / Google services** (owner) | Never depend on GMS APIs. No Google Safe Browsing (our own malware list is the only protection), no WebView updates (Chromium 74 for good), manual APK updates, frozen system CA store (July 2021) -> SSL error screen hints at wrong clock / old CA list, About page says plainly what is missing. |
| Search | Owner wants **Google** for anything typed in the address bar that is not an address (default engine, first in the list). |
