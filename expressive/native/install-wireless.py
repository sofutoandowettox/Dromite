"""Deploy a verified local Dromite build to the enrolled Pixel over wireless ADB."""
import hashlib
import os
from pathlib import Path
import re
import subprocess
import sys
import time

local = Path(__file__).resolve().parents[2] / '.local'
pin = local / 'dromite-target.sha256'
sdk = Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk'
adb = sdk / 'platform-tools/adb.exe'
package = 'org.dromite.browser'


def call(*args, timeout=15):
    result = subprocess.run([adb, *args], capture_output=True, text=True,
                            errors='replace', timeout=timeout)
    if result.returncode:
        raise RuntimeError(result.stderr.strip() or result.stdout.strip())
    return result.stdout.strip()


def fingerprint(serial):
    return hashlib.sha256(serial.encode()).hexdigest()


def find_pixel(expected):
    # A transport ID cannot silently switch to another phone after a reconnect.
    for attempt in range(3):
        for line in call('devices', '-l').splitlines():
            match = re.match(r'(\S+)\s+device\s+.*\bdevice:shiba\b.*transport_id:(\d+)', line)
            if not match or not (':' in match[1] or '_adb-tls-connect' in match[1]):
                continue
            target = ('-t', match[2])
            serial = call(*target, 'shell', 'getprop', 'ro.serialno')
            if serial and fingerprint(serial) == expected:
                return target
        if attempt == 2:
            break
        for line in call('mdns', 'services').splitlines():
            match = re.fullmatch(r'adb-([A-Za-z0-9]+)-\S+\s+_adb-tls-connect\._tcp\.?\s+([0-9.]+:\d+)', line)
            if match and fingerprint(match[1]) == expected:
                call('connect', match[2])
                break
        time.sleep(2)
    return None


def installed_hash(target):
    paths = call(*target, 'shell', 'pm', 'path', package).splitlines()
    base = next((p[8:] for p in paths if p.startswith('package:') and p.endswith('/base.apk')), None)
    if not base or not re.fullmatch(r'/data/app/[\w./=~+-]+', base):
        raise RuntimeError('Expected an existing Dromite installation')
    return call(*target, 'shell', 'sha256sum', base).split()[0].lower()


def main(apk):
    if not pin.exists():
        print('Wireless deployment disabled')
        return
    expected = pin.read_text().strip()
    if not re.fullmatch('[a-f0-9]{64}', expected):
        raise RuntimeError('Invalid wireless target fingerprint')
    if apk.parent != local.resolve() or not re.fullmatch(r'Dromite-[0-9.]+-arm64\.apk', apk.name):
        raise RuntimeError('Expected a packaged local Dromite APK')
    target = find_pixel(expected)
    if not target:
        print('Pixel 8 offline. APK ready locally, installation skipped.')
        return
    tool = sdk / 'build-tools/36.0.0/aapt2.exe'
    metadata = subprocess.check_output([tool, 'dump', 'badging', apk], text=True, errors='replace')
    if "package: name='org.dromite.browser'" not in metadata:
        raise RuntimeError('Unexpected application ID')
    digest = hashlib.sha256()
    with apk.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            digest.update(chunk)
    wanted = digest.hexdigest()
    if installed_hash(target) == wanted:
        print('Pixel 8 already has this APK. SHA-256 verified.')
        return
    print('Updating Dromite over Wi-Fi on the enrolled Pixel 8', flush=True)
    result = call(*target, 'install', '-r', apk, timeout=300)
    if 'Success' not in result or installed_hash(target) != wanted:
        raise RuntimeError('Wireless installation not verified: ' + result)
    print('Pixel 8 updated. Installed SHA-256 verified:', wanted)


if __name__ == '__main__':
    main(Path(sys.argv[1]).resolve())
