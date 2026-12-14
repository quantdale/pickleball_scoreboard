# AGENTS.md

## Development Philosophy: Product First, Engineering Second

MT Pickle Park's scoreboard is a commissioned court-side product: instant legibility from across the court, unmistakable scoring feedback, effortless controller ergonomics, and rock-solid reliability in live play are what matter. Engineering rigor protects live court hardware and OTA safety — it never substitutes for a great court-side experience.

1. **Vision over prescription** — Understand the live court and operator experience deeply; exercise independent judgment instead of mechanically following checklists.
2. **Creative autonomy** — Think ambitiously about readability, responsiveness, and controller UX. Make bold creative and implementation calls on offline/experimental work without waiting for approval on ordinary decisions.
3. **Exceptional design** — Reject generic, cluttered UI on both the LED matrix and the Android controller. Research strong scoreboard and sports-controller references, keep layouts crisp and instantly scannable, and cut taglines, redundant labels, and helper text — if a screen needs them, fix the layout.
4. **Experience over metrics** — Judge success by live court readability, responsiveness, and operator clarity — not by commit counts, test counts, or spec-doc volume.
5. **Radical transformation** — Nothing in the offline implementation is sacred. Freely simplify or replace inadequate code while preserving approved Court 1 production contracts and hardware safety.
6. **Product discovery before engineering hardening** — Prototype, render pixel snapshots, and critique the controller/display experience rapidly offline before writing heavy OpenSpec or campaign paperwork. Once an exceptional direction is established and approved, harden and qualify it without compromising its clarity.
7. **Deep independent thinking** — Be relentlessly self-critical. Challenge your own layout, contrast, timing, and UX choices; never settle for technically working but hard-to-read results.
8. **Efficient autonomy** — Use available tools, pixel renderers, emulators, skills, and subagents opportunistically; parallelize independent work and keep context lightweight and durable.
9. **Quality over quota conservation** — Never compromise meaningful product quality or safety to conserve subscription usage.

Improve **UX, DX, and AX** together without altering approved production behavior unintentionally.

### Experimental Product Development vs. Production Hardening & Hardware Deployment

- **Experimental / offline product work** (display prototypes, controller UX exploration, readability refinements): iterate rapidly in an isolated worktree using host pixel snapshots, unit tests, and emulators — no hardware access, no upfront OpenSpec ceremony required.
- **Production integration, hardening & live court deployment**: [Specs 01–04](docs/specs) govern approved Court 1 behavior; keep firmware/asset pixel parity checks, host + Android test suites, and strict hardware/OTA authorization gates intact.

## Preserve production

Read [README.md](README.md) for the current Court 1 checkpoint and [docs/development.md](docs/development.md) for architecture and offline test commands. The owner approved landscape gameplay; do not change scoring, layout, DMA mapping/timing, heap floors, rollback policy, or operator settings as incidental cleanup. [Specs 01–04](docs/specs) are authoritative for approved production behavior (cite the governing section in comments for spec-defined behavior). Historical reports and OpenSpec deltas are not current contracts.

The latest deployed Court 1 record is `court-hardened-006` (`ota_1`, VALID, Mode B USB app-only write); the valid fallback is `court-headroom-005` (`ota_0`). The prior portrait release is preserved at `portrait-1.3.1-court-undo-003` and `archive/portrait-1.3.1-court-undo-003`. Never infer live state or fresh hardware permission from a report or Git ref.

## Hardware and OTA safety (non-negotiable)

- **Ordinary work is strictly offline.** Do not activate the AP, connect to a real board, issue scoring commands, open serial, install an APK on an owner's phone, or write flash/NVS without separate, explicit authorization.
- **Authorized hardware/OTA operations** must follow [Mode A/Mode B](docs/agent-ota-deployment.md): pin source/destination, exact signed package, expected downtime, and recovery. Upload can erase the inactive slot even without install. Never retry an uncertain write or switch to USB automatically. USB service requires fresh isolation: panels unpowered and discharged, HUB75 disconnected while unpowered, and no external 5 V at the USB-powered ESP32.
- **Secrets & artifacts**: keep provisioning data, owner credentials, private keys, and complete flash images outside Git. Test keys are disposable and must never be provisioned.
- **Protocol boundaries**: scoring BLE intentionally remains open to one central (Spec 02 §8). Authenticated BLE maintenance grants a local OTA window, not firmware transfer over BLE (Spec 04 §8). Signed update verification is not hardware Secure Boot.
- `hardware-tests/p10-bringup/` is standalone, spare-only diagnostic code. A successful build is not authorization to flash it.

## Development workflow

- **Explicit targets**: always select explicit PlatformIO targets (`pio test -d firmware -e native`); bare `pio test` can wait for hardware. Keep build output out of Git. On Windows, isolate `GRADLE_USER_HOME` rather than touching the global Gradle init file (see [docs/development.md](docs/development.md)).
- **Code & parity**: match firmware C++ and Kotlin official styles, avoid duplicate scoring logic in the production Android app, and keep `shared/` glyph/snapshot parity checks passing before merging. Update cross-IDE skill copies together if a skill changes.
- **OpenSpec**: use `openspec` when working on an existing tracked change or formal production spec update; do not let OpenSpec ceremony block offline prototyping, and never tick superseded or hardware-gated tasks just to clear a list.
- **Git & evidence**: work in an isolated worktree (`D:\Documents\tryPython\_AgentWorktrees\pickleball_scoreboard\<slug>`), preserve uncommitted work and unique history, integrate via checked PR, and keep session evidence in the external session directory. CI, emulator tests, and physical court acceptance are distinct.
