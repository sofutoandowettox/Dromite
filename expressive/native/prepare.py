"""Produce a separate Android patch queue from the pinned Cromite tree."""
import hashlib
import difflib
from pathlib import Path
import shutil

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
BUILD = ROOT / 'build'
OUT = ROOT / '.local/android-no-eyeo'
EXT = 'Experimental-support-for-extensions-on-Android.patch'
LAB = 'CrLabs-uAssets.patch'
SKIP = {'Eyeo-Adblock-for-Cromite.patch'} | {
    'eyeo-133.0.6943.49-' + name + '.patch'
    for name in ('base', 'chrome_integration', 'android_api', 'android_settings', 'extension_api')
}


def renderer_patch():
    code = (HERE / 'filter.cc.in').read_text()
    inc = '''#if BUILDFLAG(IS_ANDROID) && defined(ARCH_CPU_ARM64)
#include <string>
#include <string_view>
#include "net/base/net_errors.h"
#include "net/url_request/redirect_info.h"
#include "third_party/blink/public/common/loader/url_loader_throttle.h"
#include "url/origin.h"
#endif

'''
    hook = '''#if BUILDFLAG(IS_ANDROID) && defined(ARCH_CPU_ARM64)
  if (DromiteFilterMask() && !is_frame_resource && request.url.SchemeIsHTTPOrHTTPS() &&
      request.request_initiator && !request.request_initiator->opaque() &&
      (request.request_initiator->scheme() == "https" ||
       request.request_initiator->scheme() == "http")) {
    throttles.push_back(
        std::make_unique<CrLabsFilter>(request));
  }
#endif

'''
    name = 'chrome/renderer/url_loader_throttle_provider_impl.cc'
    src = (ROOT / '.local/android-source' / Path(name).name).read_bytes()
    if hashlib.sha256(src).hexdigest() != '4532cfdb4ad3f2b2b570284673ccf755367005ede2cba63013824e60576b7ada':
        raise ValueError('Unexpected Chromium source digest')
    old = src.decode('utf8')
    new = old
    for anchor, insert in [('namespace {\n', inc), ('#if BUILDFLAG(ENABLE_EXTENSIONS_CORE)\nstd::unique_ptr<extensions::ExtensionThrottleManager>', code+'\n'),
                           ('#if BUILDFLAG(SAFE_BROWSING_AVAILABLE)\n  if (!is_frame_resource)', hook)]:
        if new.count(anchor) != 1:
            raise ValueError(f'Unexpected Chromium revision at {anchor}')
        new = new.replace(anchor, insert + anchor)
    diff = ''.join(difflib.unified_diff(old.splitlines(True), new.splitlines(True),
                                        'a/' + name, 'b/' + name))
    gn = (ROOT / '.local/android-source/chrome_renderer_BUILD.gn').read_bytes()
    if hashlib.sha256(gn).hexdigest() != '6268513e0fcb1d9626e1d0edbc4da971aea3a10f4422298a9d7c8c9afae6e4f2':
        raise ValueError('Unexpected renderer BUILD.gn')
    name = 'chrome/renderer/BUILD.gn'
    old = gn.decode()
    anchor = 'static_library("renderer") {\n'
    new = old.replace(anchor, anchor + '''  if (is_android && current_cpu == "arm64") {
    libs = [ "//chrome/renderer/libcrlabs.a", "log" ]
  }
''')
    return diff + ''.join(difflib.unified_diff(old.splitlines(True), new.splitlines(True),
                                              'a/' + name, 'b/' + name))


def prepare():
    names = [s.strip() for s in (BUILD / 'cromite_patches_list.txt').read_text().splitlines()
             if s.strip() and not s.startswith('#')]
    if (BUILD / 'RELEASE').read_text().strip() != '153.0.8010.37' or not SKIP <= set(names):
        raise ValueError('Review the upstream patch set before updating')
    names = [name for name in names if name not in SKIP]
    ext = (BUILD / 'patches' / EXT).read_bytes()
    dep = b'+    deps += [ "//components/adblock/content:browser" ]'
    start = ext.index(b'@@ -1864,6 +1864,7 @@ source_set("chrome_extensions_browser_client")')
    end = ext.index(b'\n@@ -', start) + 1
    if [s for s in ext[start:end].splitlines() if s.startswith((b'+', b'-'))] != [dep]:
        raise ValueError('Unexpected extension dependencies')
    patched = ext[:start] + ext[end:]
    if b'components/adblock' in patched:
        raise ValueError('Remaining Eyeo dependency')
    patch = renderer_patch()
    dest = OUT / 'patches'
    dest.mkdir(parents=True, exist_ok=True)
    for name in names:
        if name == EXT:
            data = patched
        else:
            data = (BUILD / 'patches' / name).read_bytes()
        (dest / name).write_bytes(data.replace(b'\r\n', b'\n'))
    (dest / LAB).write_text(patch, newline='\n')
    (OUT / 'cromite_patches_list.txt').write_text('\n'.join(names+[LAB])+'\n', newline='\n')
    shutil.copytree(HERE / 'engine/lists', OUT / 'filters', dirs_exist_ok=True)
    print(len(names)+1, 'patches, Rust engine, output', OUT)


if __name__ == '__main__':
    prepare()
