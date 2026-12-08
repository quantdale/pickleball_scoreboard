## Purpose

Keep the existing scoreboard and maintenance contracts true during retries, interrupted writes and failed boots.

## ADDED Requirements

### Requirement: Initial BLE report order
The board SHALL send initial Manual State, brightness, then color in order for the subscribed session.

#### Scenario: Brightness submission fails
- **WHEN** the board cannot submit initial brightness after submitting Manual State
- **THEN** neither a setting change nor a retry sends color ahead of brightness

### Requirement: Independent display persistence
A successful write of one display setting SHALL not be invalidated by failure to save the other. Neither SHALL be written during exclusive maintenance.

#### Scenario: Partial save followed by reversal
- **WHEN** the operator restores the old setting after one key committed and the other failed
- **THEN** the successfully stored key is still recognized as changed and saved after the quiet delay

### Requirement: Exact maintenance layout and trial guard
Maintenance SHALL refuse unapproved partition metadata, and a failed trial SHALL NOT be confirmed or unconditionally rebooted.

#### Scenario: Unknown recovery eligibility
- **WHEN** layout is unexpected during an unconfirmed trial or no eligible fallback can be established
- **THEN** startup reports service required without an automatic boot selection or retry

### Requirement: Separate acknowledgement and recovery
The browser SHALL distinguish an accepted install or close request from verified boot or restored BLE.

#### Scenario: Close acknowledged
- **WHEN** the local endpoint acknowledges closure
- **THEN** the browser requires a separate observation of AP teardown and BLE recovery
