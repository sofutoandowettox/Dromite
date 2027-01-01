"""Check source-built view tags against the actual classes packaged by R8."""
from pathlib import Path
import os
import re
import struct
import subprocess
import zipfile
import mmap

local = Path(__file__).resolve().parents[2] / '.local'
apk = local / 'Dromite-0.21-arm64.apk'
tool = Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk/build-tools/36.0.0/aapt2.exe'
pathmap = dict(line.split(' -> ') for line in (local/'Dromite-021-ui.apk.pathmap.txt').read_text().splitlines() if ' -> ' in line)
views = {'mv_tiles_layout':'TileShelf', 'app_menu_layout':'PopMenu', 'incognito_description_layout':'MoonDeck',
         'ntp_shortcuts':'HomeDeck', 'tab_switcher_pane_layout':'TabDeck', 'toolbar_phone':'ToolRail'}

def classes(data):
    def u(pos):
        return struct.unpack_from('<I', data, pos)[0]
    strings, types, count, table = (u(i) for i in [60,68,96,100])
    for n in range(count):
        name_index = u(types+4*u(table+32*n))
        offset = u(strings+4*name_index)
        while data[offset]&128:
            offset += 1
        yield data[offset+1:data.index(b'\0',offset+1)]

def tree(path):
    return subprocess.check_output([tool,'dump','xmltree',apk,'--file',pathmap.get(path,path)],encoding='utf8',errors='replace')

defined=set()
with zipfile.ZipFile(apk) as archive:
    for name in archive.namelist():
        if re.fullmatch(r'classes\d*\.dex', name):
            defined.update(classes(archive.read(name)))
    if 'lib/arm64-v8a/libchrome.so' not in archive.namelist():
        raise ValueError('Missing ARM64 library')
for layout, cls in views.items():
    name='org.chromium.chrome.browser.expressive.'+cls
    if 'E: '+name+' ' not in tree('res/layout/'+layout+'.xml'):
        raise ValueError('Missing view tag '+name)
    if ('L'+name.replace('.','/')+';').encode() not in defined:
        raise ValueError('Missing class '+name)
    print(layout,cls,'XML + DEX OK')
xml=tree('res/xml/main_preferences.xml')
for key in ('dromite_section','lab_security','dromite_pulse','appearance','dromite_filters','lab_data','privacy','address_bar','downloads'):
    if '"'+key+'"' not in xml:
        raise ValueError('Missing preference '+key)
if 'eyeo_adblock' in xml or '"adblock"' in xml or 'AdBlockPreferences' in xml:
    raise ValueError('Unexpected Eyeo preference')
assert '"dromite_style"' not in xml and '"dromite_style"' in tree('res/xml/appearance_preferences.xml')
print('Settings groups and selected native preferences OK')

def providers(path):
    manifest=subprocess.check_output([tool,'dump','xmltree',path,'--file','AndroidManifest.xml'],encoding='utf8')
    authorities=set()
    for group in re.findall(r'android:authorities\([^)]*\)="([^"]+)"',manifest):
        authorities.update(group.split(';'))
    if not authorities:
        raise ValueError('No Android providers detected')
    return authorities

current=providers(apk)
prior=providers(local/'Dromite-0.17-arm64.apk')
if current != prior or 'org.dromite.browser.FileProvider' not in current:
    raise ValueError('Unexpected provider configuration: '+str(current ^ prior))
print('Matching Dromite providers:',len(current))
metadata=subprocess.check_output([tool,'dump','badging',apk],encoding='utf8',errors='replace')
if "application-label:'Dromite'" not in metadata or "package: name='org.dromite.browser'" not in metadata:
    raise ValueError('Check app label and ID')
for icon in ('ic_launcher','ic_launcher_round'):
    data=tree('res/drawable/'+icon+'.xml')
    for tag in ('adaptive-icon','foreground','background','monochrome'):
        if 'E: '+tag not in data:
            raise ValueError('Missing '+tag)
for key in ('res/drawable/themed_app_icon.xml','res/mipmap-nodpi-v4/layered_app_icon_foreground.xml'):
    if tree(key).count('E: path ')!=4:
        raise ValueError('Unexpected Dromite icon '+key)
print('Dromite label, ID and adaptive icon layers OK')
from dromite_feedback import ICONS as download_icons
for state, data in download_icons.items():
    vector = tree(f'res/drawable/dromite_download_{state}.xml')
    if 'E: vector' not in vector or data not in vector:
        raise ValueError(f'Bad notification vector: {state}')
print('Five download notification paths OK')
from dromite_omnibox import ICONS
for icon in ICONS:
    vector = tree(f'res/drawable/dromite_{icon}.xml')
    if 'E: vector' not in vector or 'E: path' not in vector:
        raise ValueError(f'Bad omnibox icon: {icon}')
if 'sans-serif-medium' not in tree('res/layout/omnibox_basic_suggestion.xml'):
    raise ValueError('Missing omnibox title typography')
print('Omnibox vectors and suggestion typography OK')
with zipfile.ZipFile(apk) as archive:
    sheet_markers = (b'Restart to apply', b'Catalog and GitHub links', b'Imported rules: ',
                     b'Dromite Canvas', b'dromite.clearurls', b'EasyPrivacy', b'AdAway')
    obsolete = (b'Both lists on', b'Active sources ', b'Up to 1 MiB and 30,000 lines.')
    found = set()
    for name in archive.namelist():
        if not re.fullmatch(r'classes\d*\.dex', name):
            continue
        chunk = archive.read(name)
        found.update(key for key in sheet_markers + obsolete if key in chunk)
    if found != set(sheet_markers):
        raise ValueError('Check sheet strings: '+str(found ^ set(sheet_markers)))
    print('Compact filter sheet labels in DEX OK')
    for marker in (b'dromite-filter-mask',b'dromite.network_lists.v1',b'dromite-list-revision',b'raw.githubusercontent.com'):
        if not any(marker in archive.read(n) for n in archive.namelist() if n.endswith('.dex')):
            raise ValueError('Missing panel key '+str(marker))
    # Inspect the decompressed bytes, independently of the DEX checks.
    binary=archive.read('lib/arm64-v8a/libchrome.so')
    if b'.v1.dat' not in binary or b'dromite-filter-mask' not in binary or b'dromite-list-revision' not in binary:
        raise ValueError('Missing native list selector')
print('Filter panel keys and native switch present')

with (local/'Dromite-021-ui.apk.mapping').open('rb') as mapping:
    with mmap.mmap(mapping.fileno(),0,access=mmap.ACCESS_READ) as data:
        for key in (b'mWavePath',b'AboutSettingsBridge_compileDromiteLists',b'prepareLegacyCache',
                    b'mDromiteFocusInk',b'mSuggestionTone',b'applyDromiteReveal',
                    b'dromiteSettleDuration',b'setDromitePull',b'Theme$PreferenceBadge',
                    b'TabGridItemTouchHelperCallback',b'TabListItemAnimator',
                    b'styleFind(',b'mDromiteTone',b'PageInfoRowView',b'ImprovedBookmarkSaveFlowView',
                    b'styleLinkHeader(', b'stylePermissionHeader(', b'styleDownloadAction(',
                    b'animateUngroupTarget(', b'styleSnackbarAction(', b'StylePanel', b'StyleOptions', b'AboutSettingsBridge_pulsePage', b'PulsePanel', b'PulsePolicy', b'ClearUrls'):
            if data.find(key) < 0:
                raise ValueError('Missing R8 mapping entry '+str(key))
print('Wave, filters, omnibox, tab gestures, browser panels, context menus, permissions, downloads and groups in R8 mapping')

with zipfile.ZipFile(apk) as archive:
    assert not any('impress_api_jni' in name or 'libandroidx.xr' in name for name in archive.namelist())
    info=archive.getinfo('lib/arm64-v8a/libchrome.so')
    print('Chrome bytes on disk / uncompressed',info.compress_size,info.file_size)
    assert info.compress_type==zipfile.ZIP_DEFLATED
manifest=subprocess.check_output([tool,'dump','xmltree',apk,'--file','AndroidManifest.xml'],encoding='utf8')
assert re.search(r'android:extractNativeLibs\([^)]*\)=true',manifest)
print('Compact APK and native extraction verified')
