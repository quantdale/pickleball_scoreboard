## Purpose

Keep live controller actions usable without inferring board state from transport acknowledgements.

## ADDED Requirements

### Requirement: Coalesced display intent
The controller SHALL render reported settings and preserve the newest unsuperseded choice independently of write completion. It SHALL preserve the ordered scoring backlog independently of pending settings.

#### Scenario: Reversal after ATT completion
- **WHEN** a setting is changed and then reversed before its report arrives
- **THEN** the reversal remains actionable and the displayed setting still comes only from board reports

### Requirement: Safe game actions
The controller SHALL NOT send Resume for a stale ended position while a Reset could be ahead of it, nor send a second Resume without a board transition.

#### Scenario: Delayed Reset report
- **WHEN** Reset is confirmed from an ended position and the ended snapshot is still displayed
- **THEN** Resume is unavailable until the transition is resolved or the controller re-synchronizes

### Requirement: Owned scan lifetime
The controller SHALL retire cancelled, failed and timed-out scans and ignore their late callbacks.

#### Scenario: Timeout with results
- **WHEN** a scan reaches its deadline after discovering a candidate
- **THEN** the candidate remains selectable and Scan again is available
