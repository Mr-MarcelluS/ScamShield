#!/usr/bin/env python3
"""Fail closed on incomplete release evidence; structural checks are separate from acceptance."""
import json
import sys
from pathlib import Path
root = Path(__file__).resolve().parents[1]
report = json.loads((root/'docs/acceptance/release-matrix.json').read_text())
expected = {f'F{i:02}' for i in range(1,13)} | {f'N{i:02}' for i in range(1,8)}
assert {g['id'] for g in report['gates']} == expected
assert len(report['gates']) == len(expected)
assert all(g['status'] in {'passed','automated_partial','in_progress','blocked'} and g['evidence'] for g in report['gates'])
blocked = [g['id'] for g in report['gates'] if g['status'] != 'passed']
assert report['releaseReady'] == (not blocked)
if '--require-ready' in sys.argv and blocked:
    print('NOT RELEASE READY: ' + ', '.join(blocked))
    sys.exit(2)
print(f'PASS: evidence matrix covers {len(expected)} requirements; {len(blocked)} remain unaccepted. No release approval implied.')
