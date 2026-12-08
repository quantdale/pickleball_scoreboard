## Why

Finish the offline firmware work in audit W2/W3a without changing the installed Court 1 pairing. The approved BLE startup order, independent settings and maintenance safety need to survive device-side failures.

## What Changes

- Order Manual State sync and make persistence track each acknowledged NVS key.
- Check the approved table before enabling maintenance; make trial prerequisites and failure outcomes explicit.
- Release the driver-owned scan list on exceptional paths. Distinguish browser acknowledgements from actual reboot or recovery.

## Capabilities

### New Capabilities

- `firmware-readiness-guards`: failure handling for initial sync, persistence, maintenance admission and trial validation under Specs 02–04.

### Modified Capabilities

None. No new wire messages, scoring rules, hardware mapping, heap gates, watchdog timing, NVS schema or installed release.

## Impact

Firmware and offline tests only. Physical BLE, durability, RF, recovery and rollout remain separately authorized.
