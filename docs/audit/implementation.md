# Readiness implementation checkpoint

**Decision: keep Court 1 as installed; merge verified offline fixes, not a release.**
Preserve the recorded `court-hardened-006` (`ota_1`), valid fallback
`court-headroom-005` (`ota_0`) and signed controller 2.2.1 (code 10).
Limit reliance to level 1. The record is historical, not a new device probe.
No hardware, serial, AP, release signing, physical installation or deployment
occurred. The source for a possible successor is not approved for shipment.

| Package | Source result and remaining gate |
|---|---|
| W0 / Q0 | Main `91e2810` contained the audit and intended baseline; no old feature branches needed integration. PR #19 at `eb142e0` consolidated Android and host fixes; the firmware follow-up starts there. First consider an **Android-only private local release, on the recorded firmware at level 1** once rights, exact APK identity, upgrade and device qualification are verified. Do not roll firmware and Android together just because both sources changed. No store distribution, compact-window promise, maintenance-tool shipment or higher-brightness reliance is approved. |
| W1 / A01–A04 | Android source and emulator verified. Intent is separate from the reported value and ATT backlog; tested both endpoint reversals, color with a missing report, stale equal reports, and no replay after session clear. Reserved settings slots preserve up to 32 scoring records. A game-action guard prevents stale Resume while keeping normal scoring active. Scan completion retains results; fake platform cleanup failures and late callbacks were tested. Physical lifecycle and the approved API/OEM matrix remain open. |
| W2 / F01–F02 | Offline firmware source and fault tests: generation-bound Manual→Brightness→Color submission, retries that preserve initial order, and independent NVS byte outcomes including uncertain writes and a racing maintenance request. Wire framing, ATT admission, scoring journal, NVS schema and save delay unchanged. Spare-device durability and actual BLE delivery remain unverified. |
| W3a / M01, M05, M06 (firmware) | Offline firmware source and fault tests: exact runtime table and opposite-slot check; failed trial never confirms, requires service without an eligible fallback, and waits for the existing watchdog only when armed and still eligible. Scan error paths release the SDK list or refuse maintenance if release fails. Mock browser checks show reset position and distinguish acknowledgements from boot or BLE recovery. No migration, bootloader installation, or fallback trial was performed. |
| W3b–c / M02–M04, M06 (host) | Host regressions verified: bounded read-only candidate observations, no mutator replay, independent cleanup outcomes, explicit static IPv4 consent, verified 4 MiB create-only backup, and no recursive historical export. Live Windows network, installed bootloader equivalence and spare recovery remain unverified. |
| W4 / D01–D02 | Supported API 35 build pairing, official wrapper hashes and locked shipping runtime graph. See [dependency record](dependencies.md). An aligned, non-debuggable **unsigned** APK builds. A fresh detached checkout with a new isolated Gradle home reproduced the same gates and the same unsigned release SHA-256 `782af9fb…1236`, including after an offline `--rerun-tasks` rebuild. Missing full checksum/advisory/license dispositions, release cert evidence and prior-signed APK upgrade remain Q0/Q5 hold points. |
| W5 / A05, F03, T01 | Confirmed score and serve expose polite live semantics; captured normal and 135% layout on API 35. A 320×240 dp / 200% stress capture clipped the playing controls and header; do not claim support. Actual TalkBack and the physical matrix are unverified. [Logical occupancy](../reports/display-load-analysis.md) corrects the test patterns; it does not certify any level or supply. There are 96 full-pixel fixtures including the missing digit glyphs and bounding patterns. |
| W6 | Offline source consolidation only. Do not close the qualification matrix or mark historical OpenSpec items done. [Qualification](qualification.md) still governs any promotion. |

## PR #19 verification (before the firmware follow-up)

- Windows isolated Gradle home, JDK 17 and API 35 ATD emulator only:
  `testDebugUnitTest lintDebug lintRelease assembleDebug assembleRelease
  assembleDebugAndroidTest connectedDebugAndroidTest`: 52 JVM, 16 Compose,
  zero failures or skips. `zipalign -c -v 4` passed on the unsigned APK;
  `aapt dump badging` confirmed package identity, code 12, min 26, target 35,
  and no `application-debuggable` flag. Hosted CI for this exact head passed both
  `firmware` and `android`. Screenshots are external evidence, not included in
  the repository or signed release artifacts.
- `python -B -m unittest discover -s tools` (104), and
  `python -B -m unittest discover -s scripts -p test_check_ota_build.py` (2)
  passed with mocked devices, filesystem fixtures and no live maintenance.
- `pio test -d firmware -e native` passed all 109 cases. `pio run -d firmware
  -e esp32dev -e ota -e ota_b` and `check_scoring_build.py` passed (`39,612 B`
  static DRAM for `esp32dev`; `62,636 B` in each OTA variant, no change from
  baseline). `test_ota_tool.py` passed 15 cases with disposable test keys only.
- `check_glyphs.py`, `check_brightness_levels.py`, `check_display_load.py` and
  `check_display_snapshots.py --cpp-tool <fresh-host-exporter>` passed. The
  load report has 120,000 states; pixel parity executes the real C++ renderer.
  Both spare diagnostics passed as standalone C++ host tests, without panels.
- The 109 native cases and numbers above are the PR #19 baseline, not current
  firmware qualification. See the follow-up below. No private backups were accessed.

## Firmware follow-up verification

- `pio test -d firmware -e native`: 124 tests. New cases exercise initial
  notification ordering with both subscription orders, retry and generation
  changes; partial NVS save/reload, reversal and admission; table field faults,
  watchdog and rollback decisions, and Wi-Fi scan release failures.
- `pio run -d firmware -e esp32dev -e ota -e ota_b` and
  `python -B scripts/check_scoring_build.py`: linked ATT ingress and the same
  96-byte journal. Static DRAM: 39,636 B (+24) for `esp32dev` and 62,668 B (+32)
  for both OTA variants, below the unchanged 63,000 B OTA gate. No change to
  partitions, display timing, heap floors or installed firmware.
- `scripts/test_ota_tool.py` passed 15 tests with disposable keys and checked
  generated 4 MiB partition geometry and flags. Generated bootloader SHA-256
  `3d234a74…abf8` and SDK ELF `a22955bf…a5a3` match the [recorded build
  evidence](../reports/browser-softap-ota-verification.md). The linked ELF
  disassembly contains NEW→PENDING_VERIFY and PENDING_VERIFY→ABORTED paths.
  No live bootloader, chip contents or legacy app binary were verified.
- Built the separately named `bench-rollback-check` diagnostic, never run on
  hardware. All 104 host-tool and 2 build-audit tests, brightness/glyph checks,
  and 96 host pixel comparisons passed.
- `node --test scripts/test_ota_web.cjs`: five tests exercise the embedded script
  with fake responses. A loopback-only browser run also checked Tab/Enter,
  rejected-login focus, successful login focus and the distinct close/recovery
  message. No live network maintenance was used.

## Continuation

Keep the installed pair and the release hold. For the proposed Android-only
route, obtain rights and signing confirmation, pin the previous signed APK
and verify the in-place upgrade on an isolated emulator. Qualify the supported
phones with a separately authorized spare. Qualify any firmware/update-tool
shipment separately against Q2–Q4, including bootloader provenance, actual
rollback, storage recovery, and RF/heap margins. Above-level-1 electrical
qualification and compact/200% support remain excluded. Do not infer a new
installation, physical acceptance, or permission to retry an uncertain write
from this checkpoint or from CI.
