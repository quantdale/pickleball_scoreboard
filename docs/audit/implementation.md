# Readiness implementation checkpoint

**Decision: hold new releases.** No successor profile is approved. Preserve the
recorded Court 1 firmware `court-hardened-006` (`ota_1`), valid fallback
`court-headroom-005` (`ota_0`) and signed controller 2.2.1 (code 10). That is
historical evidence, not a fresh device probe. No hardware, serial, AP,
release signing, physical installation, or production deployment occurred.

| Package | Source result and remaining gate |
|---|---|
| W0 / Q0 | Main `91e2810` contained the audit and all intended baseline implementation; no old feature branches needed integration. The proposed next profile is **Android-only, private local distribution, recorded firmware at level 1**. Owner must approve exact version/artifact, channel, phone/API and accessibility envelope, rights and separately authorized qualification. No store distribution, compact-window promise, maintenance-tool shipment or higher-brightness reliance is approved. |
| W1 / A01–A04 | Android source and emulator verified. Intent is separate from the reported value and ATT backlog; tested both endpoint reversals, color with a missing report, stale equal reports, and no replay after session clear. Reserved settings slots preserve up to 32 scoring records. A game-action guard prevents stale Resume while keeping normal scoring active. Scan completion retains results; fake platform cleanup failures and late callbacks were tested. Physical lifecycle and the approved API/OEM matrix remain open. |
| W2 / F01–F02 | Frozen production firmware unchanged. Successor Manual→Brightness→Color sequencing and per-key storage fixes require explicit successor scope, then spare durability and BLE sync qualification. Pixel fixture expansion is verified separately; it is not evidence for either firmware fix. |
| W3a / M01, M05, M06 (firmware) | Pending successor authorization: exact runtime partition table, watchdog/rollback failure outcomes, driver scan disposal, browser copy and keyboard/focus tests. No migration or boot/recovery policy change made. |
| W3b–c / M02–M04, M06 (host) | Host regressions verified: bounded read-only candidate observations, no mutator replay, independent cleanup outcomes, explicit static IPv4 consent, verified 4 MiB create-only backup, and no recursive historical export. Live Windows network, installed bootloader equivalence and spare recovery remain unverified. |
| W4 / D01–D02 | Supported API 35 build pairing, official wrapper hashes and locked shipping runtime graph. See [dependency record](dependencies.md). An aligned, non-debuggable **unsigned** APK builds. A fresh detached checkout with a new isolated Gradle home reproduced the same gates and the same unsigned release SHA-256 `782af9fb…1236`, including after an offline `--rerun-tasks` rebuild. Missing full checksum/advisory/license dispositions, release cert evidence and prior-signed APK upgrade remain Q0/Q5 hold points. |
| W5 / A05, F03, T01 | Confirmed score and serve expose polite live semantics; captured normal and 135% layout on API 35. A 320×240 dp / 200% stress capture clipped the playing controls and header; do not claim support. Actual TalkBack and the physical matrix are unverified. [Logical occupancy](../reports/display-load-analysis.md) corrects the test patterns; it does not certify any level or supply. There are 96 full-pixel fixtures including the missing digit glyphs and bounding patterns. |
| W6 | Offline source consolidation only. Do not close the qualification matrix or mark historical OpenSpec items done. [Qualification](qualification.md) still governs any promotion. |

## Verification available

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
- The checked-in firmware source did not change. Applicability of the legacy
  immutable public pre-OTA build assets and match to the installed bootloader
  were not established. No private backups were accessed.

## Continuation

Ask for a signed-off profile and rights decision before any release handling.
For Android-only, pin the approved previous signed APK/certificate and use an
isolated upgrade emulator; then qualify the approved phones with a separately
authorized spare. For wider scope, approve the successor firmware and recovery
policy before W2/W3a, and arrange the Q2–Q4 bench gates with fresh authorizations.
No one should infer a new installation, physical acceptance, or permission to
retry an uncertain write from this checkpoint or from CI.
