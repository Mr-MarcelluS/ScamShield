#!/usr/bin/env python3
"""Require executed, passing instrumentation evidence before publishing the demo APK."""
import json
from pathlib import Path
import xml.etree.ElementTree as ET

cases = []
for module in ('app', 'data'):
    files = list(Path(module, 'build/outputs/androidTest-results/connected').rglob('TEST-*.xml'))
    assert files, f'No device results for {module}'
    for path in files:
        for case in ET.parse(path).getroot().iter('testcase'):
            assert not any(case.find(tag) is not None for tag in ('failure','error','skipped')), ET.tostring(case).decode()
            cases.append({'module':module,'class':case.get('classname'),'test':case.get('name')})
for required in ('VaultCredentialJourneyTest', 'LargeTextTest'):
    assert any(c['class'].endswith(required) for c in cases), f'{required} did not execute'
print(json.dumps({'device':'API 35 google_apis x86_64 emulator','passed':len(cases),
    'manualPhysicalTesting':'unverified','cases':cases},indent=2))
