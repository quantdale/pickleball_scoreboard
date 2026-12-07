"""Report worst logical occupancy for the approved mount, not electrical load."""
import argparse
import itertools
import json
import sys

from check_display_snapshots import ROOT, StateCase, load_json, reference

CHANNELS = {'White': 3, 'Yellow': 2, 'Cyan': 2, 'Red': 1, 'Green': 1, 'Blue': 1}
MODES = (('D', 1), ('D', 2), ('S', 1))
METRICS = ('totalPixels', 'peakPairPixels', 'peakRowPixels')


def occupancy():
    assets = ROOT / 'shared/display_assets'
    font = load_json(assets / 'font_5x7.json')
    arrow = load_json(assets / 'arrows.json')['ARROW_RIGHT']
    layout = load_json(assets / 'layout.json')

    def frame(left=0, right=0, side='L', mode='D', server=1):
        state: StateCase = {'name': 'occupancy', 'leftScore': left, 'rightScore': right, 'servingSide': side,
                            'gameMode': mode, 'serverNumber': server, 'gameEnded': False}
        return reference(state, font, arrow, layout)

    def component(rows, first, limit):
        return tuple(row[first:limit].count('1') for row in rows)

    # Cross-check via the independent pixel oracle (Spec 03 §4). These three
    # disjoint regions cover every lit pixel and let us combine row counts
    # without rendering the same score glyphs for every pairing and end flag.
    left = [component(frame(left=score), 0, 24) for score in range(100)]
    right = [component(frame(right=score), 40, 64) for score in range(100)]
    arrows = {(side, mode, server): component(frame(side=side, mode=mode, server=server), 24, 40)
              for side, (mode, server) in itertools.product(('L', 'R'), MODES)}

    def metrics(rows):
        # Spec 03 §2: scan address a drives raw rows a and a+8 together.
        pairs = [rows[a] + rows[a + 8] for a in range(8)]
        return sum(rows), max(pairs), max(rows)

    old = dict(zip(METRICS, metrics(component(frame(88, 88, server=2), 0, 64)), strict=True))
    maxima = {name: {'pixels': -1, 'positions': []} for name in METRICS}
    for (ls, lr), (rs, rr), ((side, mode, server), ar) in itertools.product(enumerate(left), enumerate(right), arrows.items()):
        rows = tuple(a + b + c for a, b, c in zip(lr, rr, ar, strict=True))
        for name, value in zip(METRICS, metrics(rows), strict=True):
            entry = maxima[name]
            if value > entry['pixels']:
                entry.update(pixels=value, positions=[])
            if value == entry['pixels']:
                entry['positions'].append([ls, rs, side, server, mode])
    for entry in maxima.values():
        entry['litChannelsByColor'] = {color: entry['pixels'] * n for color, n in CHANNELS.items()}
    return {'mount': 1, 'stateCount': len(left) * len(right) * len(arrows) * 2,
            'positionFields': ['left', 'right', 'side', 'server', 'mode'],
            'gameEndedValuesPerPosition': [False, True], 'previous88DoubleLeft': old, 'maxima': maxima}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.parse_args()
    result = occupancy()
    print(json.dumps(result, sort_keys=True))
    for name, entry in result['maxima'].items():
        print(f'{name}: {entry["pixels"]} pixels, {entry["litChannelsByColor"]["White"]} white channels; '
              f'{len(entry["positions"])} positions per ended flag; '
              f'old pattern: {result["previous88DoubleLeft"][name]} pixels', file=sys.stderr)


if __name__ == '__main__':
    main()
