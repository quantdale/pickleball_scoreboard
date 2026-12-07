# Git baseline and reconciliation

Audit date: 2026-12-07 (Windows host). Project: **`quantdale/pickleball_scoreboard`**; canonical root `D:\Documents\tryPython\pickleball_scoreboard`, distinct from the audit worktree under `_AgentWorktrees\pickleball_scoreboard\audit-production-readiness`. Verified sole fetch and push remote `origin`: `https://github.com/quantdale/pickleball_scoreboard.git`. GitHub metadata and `git ls-remote --symref origin HEAD` independently identify `main`. The repo is public; no private evidence, keys, contact data or customer/device registry was imported. All IDs below concern Git, not physical devices.

- Initial checkout `main`, initial fetched `origin/main` and selected **implementation baseline**: `172fe98c5b1f722d023b1da4c76abd7666b09820` (PR #17). No staged, unstaged or nonignored untracked files, stash, merge/rebase/revert/cherry-pick/sequencer, submodule or tracked symlink. No initial locally unique commits across branches. Existing ignored Android and firmware caches are not baseline evidence. No existing branch/worktree was switched or altered.
- Other worktrees: `feat-adjustable-brightness` at `cc27023`, `feat-landscape-scoreboard` at `c88a836`, `fix-ota-reliability-followup` at `3fc4ca0`, all under the workspace-designated `_AgentWorktrees/pickleball_scoreboard/`. Their dirty/ignored content was not needed and was not inspected.
- Fetched all heads with `git fetch --no-tags --no-recurse-submodules origin`; enumerated tags separately. `portrait-1.3.1-court-undo-003` object `5349b42` peels to `14f4e40`. GitHub Releases listing empty; release-named branches and dated reports are not published release objects or proof of a device install.

| Branch or ref | Tip | Main-only / tip-only commits | Disposition |
|---|---|---:|---|
| `main` (local and remote) | `172fe98` | 0 / 0 | Audit here; preserve it. |
| `archive/portrait-1.3.1-court-undo-003` (local and remote) | `14f4e40` | 46 / 0 | Keep recovery pointer; no portrait re-integration. |
| `feat/browser-softap-ota` (local and remote) | `31f49e4` | 88 / 0 | Browser OTA and migration evidence already in history. |
| `feat/dual-p10-scoreboard` (local, tracks `origin/main`) | `5ae28e2` | 91 / 0 | Initial commissioning already incorporated. |
| `fix/stable-controller-status` (local and remote) | `15a24be` | 46 / 1 | Sole unique commit formats obsolete portrait UI/tests and string interpolation. Diff inspected; not a missing BLE fix and would reintroduce obsolete context. Exclude. |
| `feat/landscape-scoreboard` (local and remote) | `c88a836` | 37 / 0 | Already contained via production integration. |
| `feat/adjustable-brightness` (local and remote) | `cc27023` | 30 / 0 | Already contained; original deployment evidence historical. |
| `fix/ota-reliability-followup` (local and remote) | `3fc4ca0` | 23 / 0 | Already contained; wireless evidence is for an earlier source, not `-006`. |
| `hardening/court-hardened-006` (remote) | `6015f79` | 7 / 0 | Firmware hardening already incorporated via #14; subsequent main changes span Android and docs, not firmware. |
| `feat/mt-pickle-park-controller` (local and remote) | `c24568e` | 3 / 0 | Branding/menu already incorporated via #16. |
| `release/mt-pickle-park-231` (local and remote) | `3c5c51f` | 1 / 0 | Settings UI already incorporated via #17; not a deployed APK claim. |
| `plan/repo-local-addons-2026-08-28` (remote) | `078eb44` | 94 / 1 | One older separate proposal for adding Mobile MCP and Context7. No software, assets or verified integration. Not in Court 1 scope; preserve branch, do not merge. |

PR history queried with `gh pr list --state all`: no open or draft-open PRs; #2–#9 are closed drafts (portrait, landscape, brightness and OTA experiments); #1 and #10–#17 are merged. #10 brought spare bench and CI; #11 backported BLE queue and timeouts; #12 integrated approved landscape; #13 stabilized the Compose CI host; #14–#17 landed hardening, Android 2.2.1, branding/2.3, settings/2.3.1 in that order. `git rev-list --left-right --count origin/main...<ref>`, `git log --left-right --cherry-mark`, unique diffs and first-parent history establish no intended committed app work was stranded. No new application integration or conflict resolution is required. The issue listing returned no rows.

## Publication boundary

Repository instructions require a checked PR from an isolated worktree. Publish the docs-only topic, then use the normal checked PR merge into `main`; no direct bypass, forced update, generated release or branch deletion. Inspect runtime push triggers before publication: the baseline's only tracked workflow and only registered Actions workflow was `ci.yml`, with push to `main` and PR triggers; firmware/Android build and test jobs, read-only permissions, no publishing or deployment steps. Repository API inspection found zero active repository webhooks, environments and deployment records, Pages disabled, and no effective branch rules from the rules endpoint. This does not enumerate arbitrary external pollers. Re-fetch and repeat the relevant checks before merging. Verify actual GitHub `main` after merge (`git ls-remote origin refs/heads/main` plus API tree or commit delta); the PR and remote tree supply the publication receipt. Leave canonical local `main` unchanged to avoid touching the owner's checkout.
