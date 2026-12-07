# Logical display occupancy

Run `python -B scripts/check_display_load.py > "$SESSION/display-load.json"`
from the checkout. The checker combines the independent full-pixel oracle's
three disjoint regions for the approved mount (identity). It covers all
120,000 reachable render states: 100×100 scores, either side, L/R server 1 or 2
in Doubles or server 1 in Singles, and both ended flags. End Game preserves the
pixels. On the 1/8-scan 16-row canvas, address `a` drives rows `a` and `a+8`.
The expanded C++/Python/Kotlin pixel fixtures include each bounding pattern.

| Measure | Previous `88 ◀◀ 88` | Maximum lit pixels | Lit channels in White | Ties per ended flag |
|---|---:|---:|---:|---|
| Total | 356 | 372 | 1,116 | Each score independently `50` or `80`, two arrows in either direction |
| Peak row pair | 50 | 66 | 198 | `55` on both sides, two arrows in either direction |
| Peak row | 36 | 50 | 150 | `44` on both sides, two arrows in either direction |

The machine-readable report lists the exact tuples and all palette multipliers
(White 3, Yellow/Cyan 2, Red/Green/Blue 1). The patterns bound different
logical measures; none substitutes for current, input voltage, thermal, clock
or optical measurements. Spec 03 §2a still requires physical qualification on
the approved supply and mount before reliance above level 1. No cap, panel,
mapping or DMA setting was changed or tested on hardware.
