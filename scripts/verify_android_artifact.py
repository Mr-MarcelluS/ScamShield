#!/usr/bin/env python3
"""Inspect the built APK, including signatures and native alignment; not release certification."""
import hashlib
import json
import os
import re
import struct
import subprocess
import sys
import zipfile
from pathlib import Path

apk = Path(sys.argv[1]).resolve()
sdk = Path(os.environ['ANDROID_HOME']) / 'build-tools/35.0.0'
def run(tool, *args):
    return subprocess.run([str(sdk/tool), *args, str(apk)], check=True, text=True, capture_output=True).stdout
permissions = run('aapt2', 'dump', 'permissions')
forbidden = ['INTERNET','ACCESS_NETWORK_STATE','READ_SMS','RECEIVE_SMS','READ_CONTACTS','READ_CALL_LOG',
             'READ_EXTERNAL_STORAGE','WRITE_EXTERNAL_STORAGE','MANAGE_EXTERNAL_STORAGE']
assert not any('android.permission.' + name in permissions for name in forbidden), 'Forbidden APK permission'
signing = run('apksigner', 'verify', '--print-certs')
match = re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)', signing)
assert match, 'No verified signing certificate'
run('zipalign', '-c', '-P', '16', '4')
native = {}
with zipfile.ZipFile(apk) as archive:
    for name in archive.namelist():
        if not name.endswith('.so') or not name.startswith('lib/'): continue
        data = archive.read(name)
        assert data[:4] == b'\x7fELF'
        endian = '<' if data[5] == 1 else '>'
        if data[4] == 2:
            offset = struct.unpack_from(endian+'Q',data,32)[0]
            size,count = struct.unpack_from(endian+'HH',data,54)
            headers = [struct.unpack_from(endian+'IIQQQQQQ',data,offset+i*size) for i in range(count)]
            alignments = [header[7] for header in headers if header[0] == 1]
        else:
            offset = struct.unpack_from(endian+'I',data,28)[0]
            size,count = struct.unpack_from(endian+'HH',data,42)
            headers = [struct.unpack_from(endian+'IIIIIIII',data,offset+i*size) for i in range(count)]
            alignments = [header[7] for header in headers if header[0] == 1]
        assert alignments
        if '/arm64-v8a/' in name or '/x86_64/' in name:
            assert min(alignments) >= 16384, f'Native 16KiB alignment failure: {name}'
        native[name] = alignments
report = {'apkSha256':hashlib.sha256(apk.read_bytes()).hexdigest(),'bytes':apk.stat().st_size,
          'certificateSha256':match.group(1),'signatureVerified':True,'zip16KiBAlignment':True,
          'nativeLoadAlignments':native,
          'limitation':'Static debug-artifact inspection; not production signing, physical 16KiB execution or release approval.'}
print(json.dumps(report,indent=2))
