#!/usr/bin/env python3
"""Check committed synthetic demo integrity; this is not an end-to-end device test."""
import hashlib
import json
from pathlib import Path

root = Path(__file__).resolve().parents[1] / 'demo'
manifest = json.loads((root / 'fixtures.json').read_text())
assert manifest['syntheticOnly'] is True
assert set(manifest['files']) == {'message.txt', 'synthetic-message.png'}
for name, digest in manifest['files'].items():
    assert hashlib.sha256((root / name).read_bytes()).hexdigest() == digest, name
assert 'https://help.example/claim' in (root / 'message.txt').read_text()
assert (root / 'synthetic-message.png').read_bytes().startswith(b'\x89PNG\r\n\x1a\n')
print('PASS: synthetic demo fixtures match their recorded hashes; device dry run remains required.')
