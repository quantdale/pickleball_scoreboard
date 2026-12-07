## Decisions

- Carry newest setting intent through queue submission and transport completion. Render the meter and swatches from reports only. Use the newest effective level to enable step buttons. An unsent reversal to a still-current value needs no write, but a reversal after a different submission does.
- Keep 32 ordered scoring records including a scoring write in flight, one unsent record per setting, and one shared transport flight. Reject overload visibly and clear remaining work on session failure; no replay. Preserve FIFO ahead of settings.
- Keep a single game-action guard in the controller. End and Resume wait for the authoritative ended/live transition. Reset from ended blocks stale Resume; Reset from live cannot make an ended snapshot stale when End/Resume are not already unresolved. Thus a same-position Reset may remain silent without locking play or disabling a later legitimate End. Only conflicting game actions are held.
- Scope scan callbacks and timer to one owned scan; detach before requesting stop. A successful timeout/stop with discoveries leaves results, not an active scan. Radio/permission loss remains recoverable.

The wire has no request IDs or positive report for a no-op. Neither ACKs nor time alone provide evidence of a board transition. Disconnect and resync clear unresolved work without inventing it. No firmware or release operation is implied.
