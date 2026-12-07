## Why

Audit W1 (A01–A04) found that delayed reports and scan completion can leave the controller acting on stale information. Fix the client without replacing the board's authority or changing the protocol.

## What Changes

- Keep settings intent separate from confirmed display and the ATT backlog.
- Prevent conflicting End, Resume and Reset while their outcome is unresolved.
- Complete scans cleanly on timeout, radio loss or revocation; keep completed results selectable.

## Capabilities

### New Capabilities

- `controller-session-correctness`: client-only handling of unresolved operations and scan lifecycle under Specs 01–03.

### Modified Capabilities

None. No changes to board behavior, framing, app identity, signing or approved landscape layout. This is source work, not release approval.

## Impact

Android BLE session, controller status, and their regression tests.
