# Release inputs and open provenance gates

- Android 2.3.1 (12), `com.example.pickleballscoreboard`, min 26 and target/compile
  35. JDK 17, Gradle 8.9, AGP 8.6.1 (the [8.6 series](https://developer.android.com/build/releases/agp-8-6-0-release-notes)
  supports API 35 and needs Gradle 8.7 or later), Kotlin 1.9.25, Compose compiler
  1.5.15. AGP 8.5.1 was not a supported pairing. The wrapper distribution and
  JAR hashes were compared with `services.gradle.org/distributions/gradle-8.9-bin.zip.sha256`
  and `gradle-8.9-wrapper.jar.sha256`; the distribution pin and CI JAR check encode
  those values. `android/app/gradle.lockfile` locks the resolved release runtime
  coordinates; the direct graph/test versions remain in `android/app/build.gradle.kts`.
  Version locks are not transitive artifact checksum verification. Test and build
  plugin artifacts are not locked by that runtime file.
- ESP32: PlatformIO 6.1.19, `espressif32` 6.13.0 resolved Arduino
  `3.20017.241212+sha.dcc1105b`, Xtensa `8.4.0+2021r2-patch5`, esptool
  `2.41100.0` (4.11.0). HUB75 3.0.15 and GFX 1.12.6 use BusIO 1.17.4;
  the native platform is 1.2.1 with Unity 2.6.1. The latter pins record the
  existing resolution, not dependency upgrades. Historical SDK support and resolved
  artifacts need separate attestation before a firmware release; no SDK migration.
- Windows: `bleak==3.0.1`, `pyserial==3.5`. PyPI version metadata reported no
  entries in `vulnerabilities` for these two pins; that is not a comprehensive
  advisory check. Bleak includes Windows WinRT requirements with lower bounds
  (`winrt-runtime` and Bluetooth, Enumeration, Radios, Foundation and Streams
  bindings); this session did not attest the closure or exercise native adapters.
- CI action revisions are pinned in `.github/workflows/ci.yml`; runner/JDK patch,
  system image revision, ESP package binaries and full development closure remain
  environment inputs. Preserve the tool/SDK inventories with each candidate.

No full advisory clearance, dependency-verification manifest, license grant,
release signer continuity or production certification is claimed. Complete
lock/hash provenance and advisory triage for the owner-selected release profile
before shipping. See [NOTICE](../../NOTICE.md) for the unresolved rights gate.
