## Decisions

- Keep notification cursors in the state-owning loop, keyed to a coherent CCCD generation. A retry of initial State, brightness or color holds all later steps. After a change in generation, begin with the latest board state rather than replaying old deliveries.
- Keep two independent NVS bytes and the three-second delay. Advance only successfully written baselines. Check storage ownership at both the save and exclusive-maintenance boundaries; the quiet interval remains unchanged.
- Compare every raw SDK table entry against the approved table; separately require exact running and inactive ESP app descriptors. Only the existing SDK eligibility check can authorize a known-table trial rollback; an unexpected layout or no confirmed eligibility requires service, not a forced reboot. If an eligible rollback API returns, rely on the existing watchdog only when actually armed and eligibility remains known. Never confirm a failed trial.
- Preserve channel 1 fallback when a scan cannot yield usable measurements, but fail maintenance startup if SDK cleanup itself is unverified. Browser controls and text separate accepted requests, boot and BLE recovery without changing the endpoints.

These are offline changes. Confirmation from mocks and builds is not evidence about installed flash, power loss, the actual bootloader or court-side operation.
