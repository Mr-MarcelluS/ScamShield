#!/usr/bin/env python3
"""Verify a dedicated synthetic instrumentation ZIP against the real export contract."""
import hashlib
import json
import sys
import zipfile
from pathlib import Path
from jsonschema import Draft202012Validator, FormatChecker

root = Path(__file__).resolve().parents[1]
with zipfile.ZipFile(sys.argv[1]) as archive:
    entries = archive.infolist()
    assert len(entries) <= 27 and len({x.filename for x in entries}) == len(entries)
    assert sum(x.file_size for x in entries) <= 251 * 1024 * 1024
    assert archive.getinfo('manifest.json').file_size <= 1024 * 1024
    manifest = json.loads(archive.read('manifest.json'))
    schema = json.loads((root / 'contracts/export.schema.json').read_text())
    Draft202012Validator(schema, format_checker=FormatChecker()).validate(manifest)
    files = [manifest['summary'], *manifest['evidence']]
    assert set(archive.namelist()) == {'manifest.json', *(item['filename'] for item in files)}
    for item in files:
        assert archive.getinfo(item['filename']).file_size == item['bytes'] <= 10 * 1024 * 1024
        content = archive.read(item['filename'])
        assert hashlib.sha256(content).hexdigest() == item['sha256']
    assert b'PRIVATE_' not in archive.read('summary.txt')
print('PASS: generated synthetic export schema, exact selected files, byte counts and SHA-256 digests')
