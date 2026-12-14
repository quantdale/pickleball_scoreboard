# CLAUDE.md

**`AGENTS.md` is the authoritative repository guide** — read it before working here. It defines the **Product First, Engineering Second** philosophy, Court 1 production preservation, hardware/OTA safety rules, and offline development workflow.

## Critical quick facts

- **Strictly offline by default:** never connect to a real board, open serial, activate the AP, install an APK on an owner's phone, or write flash/NVS without explicit separate authorization (follow `docs/agent-ota-deployment.md` when authorized).
- **Explicit PlatformIO targets only:** use `pio test -d firmware -e native` (never bare `pio test`). See `docs/development.md` for firmware, pixel-snapshot, and Android Gradle commands.
- **Authoritative specs:** `docs/specs/` (Specs 01–04) govern approved Court 1 production behavior. Work in an isolated git worktree.
