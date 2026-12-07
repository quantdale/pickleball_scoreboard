# Production-readiness handoff

**Lead with the frozen Court 1 baseline.** This is a local, single-court scoreboard for courtside operators and spectators: an ESP32 owns manual scores and serve, two chained P10 RGB panels show the board, and the Android controller sends inputs and displays confirmed snapshots over BLE. Authorized maintainers have a separate local signed-update path. Preserve this architecture; no cloud, databases, new scoreboard hardware or rules engine are needed.

| State | What can be asserted |
|---|---|
| Intended source | `172fe98c5b1f722d023b1da4c76abd7666b09820` (GitHub `main`, PR #17; Android 2.3.1/code 12). The handoff commit changes docs only. All implementation branches with intended changes are already included. |
| Last recorded Court 1 configuration | `court-hardened-006` on `ota_1`, `court-headroom-005` valid fallback on `ota_0`, signed Android **2.2.1** (code 10). [Dated evidence](../reports/court1-usb-hardening-006.md), not a live probe. Landscape and faint close-range pixel illumination were accepted; no audit result overrides that acceptance. |
| New qualification | **Not qualified for a new rollout.** Host checks passed; static inspection finds Android command/setting/lifecycle and firmware sync/persistence gaps plus OTA qualification blockers. A green build, debug APK, accepted install response, and actual device health are different claims. No hardware, deployment, signed release or physical acceptance occurred in this audit. |

- [Git and reconciliation record](git-baseline.md): provenance, tested source, excluded tips, publication method.
- [Findings register](findings.md): root causes, priorities and affected seams.
- [Implementation checkpoint](implementation.md): verified source work and gates still on hold.
- [Completion roadmap](roadmap.md): scoped work packages and acceptance tests.
- [Production qualification](qualification.md): release profiles, mandatory evidence, hold criteria.
- [Evidence and coverage](evidence.md): commands/results, test limitations and repository coverage.

## Authority and previous handoff

Use [Specs 01–04](../specs) and the owner's recorded decisions as the contracts; use the root [README checkpoint](../../README.md#court-1-production-baseline) for the last known installed pairing. The [development guide](../development.md) describes tools, and the [Mode A/B runbook](../agent-ota-deployment.md) governs operations, never authorizing them by itself. The [reports index](../reports/README.md), portrait guide, and `openspec/changes/archive/` are history. `.agent/PLANNER_HANDOFF.md` is an adapter, not a live execution plan; there is no checked-in `.agent/EXECUTION_PROMPT.md` at the audited baseline. Prior handoff information was fragmented across the README, reports and OpenSpec. No competing campaign prompt was added; this is the single engineering continuation point, not a new product contract.

The hardening report supports the recorded USB app-only write and prior Android 2.2.1 signing and emulator upgrade, not APK 2.3.1 or a live `-006` wireless trial. The `-005`→`-005b` report supports an earlier working wireless path and recovery observations only. The branded OpenSpec change records 2.3.0; it does not qualify code 12. This audit corrected operator/recovery wording and Spec 04 §1's stale portrait reset description; browser copy and other remaining mismatches are independently listed. No historical raw backup, signing files, or logs were independently opened to establish hardware state.

## System map and requirements

```text
Android activity/Compose → scan + GATT readiness → bounded ACK-write scheduler
                                                     │ BLE command
ESP32 GATT dispatch → static queue → Arduino loop → GameState + 32-position RAM Undo
                                      │           → NVS display settings (deferred writes)
                                      │           → landscape DMA frame → chained P10s
                                      └→ Legacy + Manual State Notify → controller preview

Authorized browser/Windows CLI → local AP/HTTP → verify signature → inactive app slot
  BLE maintenance proof admits window only       → separate install → trial → valid or rollback
```

| Requirement ID | Confirmed scope | Implementation and maturity | Trace |
|---|---|---|---|
| R1 Manual play | Spec 01 §§2–6: 0–99, direct +/- corrections, doubles L1/L2/R1/R2, singles L1/R1, switch ends, End/Reset/Undo, preserving current gameplay. No auto rules/match end. | `game_state`, `ble_command_parser`, `state_payload`; fixed journal (96 B), reboot resets to L1/0–0 Doubles. `U` retained; Android uses it for Resume, never computes score. | A02/F01, W1/W2, Q1 |
| R2 BLE and Android | Spec 02 §§3–8: one central, exact wire values, sync CCCD + valid manual state, writes acknowledged after enqueue, no reconnect replay, reports are board-owned. Older boards/clients have constrained compatibility. | `ble_service`, `BleClient`, `GattSession`, `MainActivity`, production `ui`; flows implemented, sync/report/UX regressions identified. Open BLE scoring is accepted, not cryptographically authenticated. | A01–A04/F01, W1/W2/W5, Q1 |
| R3 Display and settings | Spec 03 §§2–6: fixed landscape mapping, default level 1, cap and palette, resize-free DMA, persistence independent of scores, hardware gate for reliance above level 1. | `display_render*`, `p10_hardware`, `DisplaySettings*`, Android preview and shared assets. Logical pixel parity reproduced; persistence corner case and electrical coverage gap remain. | F02/F03/T01, W2/W5, Q1/Q4 |
| R4 Maintenance trust | Spec 04 §§2–6, 8: separate provisioning, WPA2/local HTTP plus nonce/session and P-256 package, exclusive maintenance; upload not install; exact source/target; no automatic replay. | `ota_*`, `ble_activation*`, `ota_tool`, `ota_deploy`, Windows WLAN/IP adapter. Implemented and exercised historically, with specific validation/cleanup/observation gaps. | M01–M04/M06, W3, Q2/Q3 |
| R5 Recovery | Spec 04 §§6–9: running slot preserved during uploads, fallback replacement separately authorized, pending trial health and exact recovery evidence. No Secure Boot or irreversible anti-rollback claim. | Partition CSV, `ota_maintenance`, `flash_backup`, boot evidence, archived portrait. Historical app-only USB witness; installed rollback remains deferred. | M04/M05, W3/W6, Q3 |
| R6 Release and operations | Preserve frozen Court 1; any next release must match a named target pair, supported toolchain and authorized operating envelope. | Debug CI and host scripts, official operator/development runbooks, prior local signing evidence. Next release and compatibility scope require owner agreement. | D01/D02/T01, W0/W4/W6, Q0/Q5 |

**Assumptions and owner decisions.** Default next scope proposed: validated Android-only local distribution on the recorded firmware, level-1 operation, without changing the approved layout; decide whether any affected firmware/tool shipment is actually needed. For a wider scope separately decide on supported phones/Android versions, distribution channel/certificate, above-level-1 use, live wireless maintenance and rollback qualification, and compact-window support. Test API 26/30/31/35 and the chosen current target as boundaries, not as an implied promise for every OEM. Do not reopen accepted cosmetic behavior, change timing/pins/heap floors, add multicourt, authenticated scoring or new features, or reintroduce portrait. No production database, chargeable external runtime service or server-side migrations apply; persistence is NVS, flash slots and private recovery artifacts.

## Resume here

1. Confirm identity, clean status/worktrees, fetch the verified remote and compare to implementation baseline. Use the audited refs as provenance, not permission to move or flash equipment. If fresh commits affect a package, inspect those diffs and rerun its gates rather than repeating the audit.
2. Read [roadmap W0](roadmap.md) and the linked findings. For a later implementation session, run `openspec list --json`; propose scoped behavior changes and follow `status`, `instructions` and `apply` context rules in [AGENTS.md](../../AGENTS.md). The master plan is not an authorization to implement during this audit. Do not bulk-close or rewrite earlier OpenSpec tasks.
3. Use one worktree and checked PR per coherent change. Record package ID, status (Pending → In progress → Implemented → Verification pending → Verified → Completed, or Blocked/Deferred), commit, command/evidence, and scope changes; distinguish source tests, signed artifacts, real phone/panel and physical authorization. Mark Completed only when its gate is satisfied. Keep unredacted evidence, keys and full flash outside Git.
4. Start with source-only W1/W4 for an Android release. W2/W3 depend on scope and the firmware freeze. Stop on an unknown write, missing fallback, incompatible source, unsafe physical state, or missing owner consent. W6 defines the finite evidence closure, not an open-ended rewrite.
