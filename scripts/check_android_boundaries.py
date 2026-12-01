#!/usr/bin/env python3
"""Check domain import boundaries and the built application's permission surface."""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

root = Path(__file__).resolve().parents[1]
for file in (root / 'core/src/main').rglob('*.kt'):
    imports = re.findall(r'^import\s+([^\s]+)', file.read_text(), re.M)
    forbidden = ('android.', 'androidx.', 'java.io.', 'java.nio.file.', 'java.net.Socket',
                 'java.net.URL', 'java.net.Http', 'okhttp', 'retrofit')
    if any(name.startswith(forbidden) for name in imports):
        sys.exit(f'Forbidden Android/I/O dependency in {file.relative_to(root)}')
manifest = root / 'app/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml'
if not manifest.exists():
    sys.exit('Build :app:assembleDebug first; merged manifest is missing.')
ns = '{http://schemas.android.com/apk/res/android}'
permissions = {element.get(ns + 'name') for element in ET.parse(manifest).getroot().findall('uses-permission')}
forbidden_permissions = {'android.permission.INTERNET', 'android.permission.ACCESS_NETWORK_STATE', 'android.permission.READ_SMS', 'android.permission.RECEIVE_SMS',
    'android.permission.READ_CONTACTS', 'android.permission.READ_CALL_LOG', 'android.permission.READ_EXTERNAL_STORAGE',
    'android.permission.WRITE_EXTERNAL_STORAGE', 'android.permission.MANAGE_EXTERNAL_STORAGE'}
if permissions & forbidden_permissions:
    sys.exit(f'Forbidden permissions: {sorted(permissions & forbidden_permissions)}')
if 'TransportBackendDiscovery' in manifest.read_text() or 'CctBackendFactory' in manifest.read_text():
    sys.exit('SDK telemetry backend must not be registered in the application manifest.')
print('PASS: pure core import boundaries; merged manifest excludes network, inbox and broad storage permissions.')
print('Merged permissions:', ', '.join(sorted(permissions)) or 'none')
