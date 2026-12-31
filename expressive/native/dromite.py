"""Dromite-specific changes to the patched Android Chromium checkout."""
from pathlib import Path
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET

src = Path('/work/chromium/src')
base = src / 'chrome/android/java'
here = Path(__file__).resolve().parent

def put(p, data):
    if not p.exists() or p.read_text() != data:
        p.write_text(data)

def replace(p, old, new):
    text = p.read_text()
    if new not in text:
        if old not in text:
            raise ValueError(f'Check {p} for {old}')
        put(p, text.replace(old, new))

def brand():
    replace(base/'AndroidManifest.xml','android:label="Cromite"','android:label="@string/app_name"')
    res=base/'res_chromium_base'
    replace(res/'values/channel_constants.xml','Cromite','Dromite')
    replace(base/'res/values/values.xml','Open Cromite flags list','Open Dromite flags list')
    # Preserve upstream URLs, legal attributions and string IDs. Only change display names.
    fmt=src/'tools/grit/grit/format/android_xml.py'
    replace(fmt,'        yield value\n', '''        if not any(x in value for x in ('://', 'Cromite.org', 'Cromite Privacy', 'Cromite Project')):
          value = re.sub(r'\\bCromite\\b', 'Dromite', value)
        yield value
''')
    svg=here/'brand/dromite.svg'
    tags=ET.parse(svg).getroot().findall('{http://www.w3.org/2000/svg}path')
    for mono, dest in [(False,res/'mipmap-nodpi/layered_app_icon_foreground.xml'),(True,res/'drawable/themed_app_icon.xml')]:
        vector=['<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">']
        for tag in tags:
            fill='#FFFFFF' if mono else tag.get('fill')
            vector.append(f'    <path android:fillColor="{fill}" android:pathData="{tag.get("d")}"/>')
        put(dest,'\n'.join(vector+['</vector>','']))
    replace(res/'values/channel_constants.xml','</resources>', '    <color name="dromite_night">#21153F</color>\n</resources>')
    adaptive='''<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/dromite_night"/>
    <foreground android:drawable="@mipmap/layered_app_icon_foreground"/>
    <monochrome android:drawable="@drawable/themed_app_icon"/>
</adaptive-icon>
'''
    for name in ['ic_launcher','ic_launcher_round']:
        put(base/f'res_base/drawable/{name}.xml',adaptive)
    with tempfile.TemporaryDirectory() as tmp:
        for density,px,first in [('mdpi',48,130),('hdpi',72,194),('xhdpi',96,260),('xxhdpi',144,390),('xxxhdpi',192,520)]:
            for dest,size in [(res/f'mipmap-{density}/app_icon.png',px),
                              (src/f'components/browser_ui/styles/android/java/res_chromium/drawable-{density}/fre_product_logo.png',first)]:
                png=Path(tmp)/f'{size}.png'
                subprocess.run(['gdk-pixbuf-thumbnailer','-s',str(size),svg,png],check=True)
                if png.read_bytes()!=dest.read_bytes():
                    dest.write_bytes(png.read_bytes())

def filters():
    renderer=src/'chrome/renderer/url_loader_throttle_provider_impl.cc'
    data=renderer.read_text()
    start=data.index('#if BUILDFLAG(IS_ANDROID) && defined(ARCH_CPU_ARM64)\nstruct CrLabsBytes')
    end=data.index('\n#endif',start)+len('\n#endif')
    put(renderer,data[:start]+(here/'filter.cc.in').read_text().strip()+data[end:])
    replace(renderer,'if (!is_frame_resource && request.url.SchemeIsHTTPOrHTTPS() &&',
            'if (DromiteFilterMask() && !is_frame_resource && request.url.SchemeIsHTTPOrHTTPS() &&')
    browser=src/'chrome/browser/chrome_content_browser_client.cc'
    anchor='  if (process_type == switches::kRendererProcess) {\n'
    replace(browser,anchor,anchor+'''#if BUILDFLAG(IS_ANDROID)
    static constexpr const char* kDromiteSwitches[] = {"dromite-filter-mask"};
    command_line->CopySwitchesFrom(browser_command_line, kDromiteSwitches);
#endif
''')

def local_lists():
    descriptors=src/'chrome/common/chrome_descriptors_android.h'
    replace(descriptors,'  kAndroidMinidumpDescriptor,','  kAndroidMinidumpDescriptor,\n  kDromiteListDescriptor,')
    browser=src/'chrome/browser/chrome_content_browser_client.cc'
    inc='#include "chrome/common/chrome_descriptors_android.h"'
    replace(browser,inc,inc+'\n#include "base/files/file.h"\n#include "base/uuid.h"')
    anchor='  DCHECK(!app_data_path.empty());'
    if 'kDromiteCacheDescriptor' not in browser.read_text():
        replace(browser,anchor,anchor+'''
  if (command_line.GetSwitchValueASCII(switches::kProcessType) ==
      switches::kRendererProcess && !app_data_path.empty()) {
    const auto revision = base::Uuid::ParseLowercase(
        base::CommandLine::ForCurrentProcess()->GetSwitchValueASCII(
            "dromite-list-revision"));
    if (revision.is_valid()) {
      base::File rules(app_data_path.AppendASCII(
          "dromite-" + revision.AsLowercaseString() + ".txt"),
          base::File::FLAG_OPEN | base::File::FLAG_READ);
      if (rules.IsValid()) {
        mappings->Transfer(kDromiteListDescriptor,
                           base::ScopedFD(rules.TakePlatformFile()));
      }
    }
  }''')
    token="                           base::ScopedFD(rules.TakePlatformFile()));"
    replace(browser,token,token+'''
        base::File cache(app_data_path.AppendASCII(
            "dromite-" + revision.AsLowercaseString() + ".v1.dat"),
            base::File::FLAG_OPEN | base::File::FLAG_READ);
        if (cache.IsValid()) {
          mappings->Transfer(kDromiteCacheDescriptor,
                             base::ScopedFD(cache.TakePlatformFile()));
        }''')
    replace(descriptors,'  kDromiteListDescriptor,','  kDromiteListDescriptor,\n  kDromiteCacheDescriptor,')
    renderer=src/'chrome/renderer/url_loader_throttle_provider_impl.cc'
    anchor='#include "net/url_request/redirect_info.h"'
    replace(renderer,anchor,anchor+'\n#include "base/files/memory_mapped_file.h"\n#include "base/no_destructor.h"\n#include "base/posix/global_descriptors.h"\n'+inc)

def performance():
    activity=base/'src/org/chromium/chrome/browser/ChromeTabbedActivity.java'
    anchor='    private void onDeferredStartup() {'
    replace(activity,anchor,anchor+'\n        org.chromium.chrome.browser.expressive.ListImport.prepareLegacyCache();')
    java=base/'src/org/chromium/chrome/browser/about_settings/AboutSettingsBridge.java'
    replace(java,'    @NativeMethods\n    interface Natives {','''    /** Worker-thread only. Caller retains the file descriptor. */
    public static boolean compileDromiteLists(String rules, int fd) {
        return AboutSettingsBridgeJni.get().compileDromiteLists(rules, fd);
    }

    @NativeMethods
    interface Natives {
        boolean compileDromiteLists(@JniType("std::string") String rules, int fd);
''')
    bridge=src/'chrome/browser/android/preferences/about_settings_bridge.cc'
    replace(bridge,'DEFINE_JNI(AboutSettingsBridge)','''struct DromiteInput {
  const char* data;
  size_t len;
};
extern "C" bool dromite_compile(DromiteInput, int);
static bool JNI_AboutSettingsBridge_CompileDromiteLists(
    JNIEnv*, const std::string& rules, int32_t fd) {
  return dromite_compile({rules.data(), rules.size()}, fd);
}

DEFINE_JNI(AboutSettingsBridge)''')
    omni=src/'components/omnibox/browser/in_memory_url_index_types.cc'
    replace(omni,'#include <algorithm>','''#include <algorithm>
#include <array>
#include "build/build_config.h"

#if BUILDFLAG(IS_ANDROID) && defined(ARCH_CPU_ARM64)
extern "C" size_t dromite_offsets(const char16_t*, size_t, const char16_t*,
                                  size_t, uint16_t*);
#endif''')
    anchor='  const size_t kMaxCompareLength = 2048;'
    replace(omni,anchor,anchor+'''
#if BUILDFLAG(IS_ANDROID) && defined(ARCH_CPU_ARM64)
  const size_t len = std::min(cleaned_string.size(), kMaxCompareLength);
  if (term.size() > len) return {};
  std::array<uint16_t, kMaxCompareLength + 1> offsets;
  const size_t count = dromite_offsets(cleaned_string.data(), len, term.data(),
                                       term.size(), offsets.data());
  TermMatches result;
  result.reserve(count);
  for (size_t i = 0; i < count; ++i) {
    result.emplace_back(term_num, offsets[i], term.size());
  }
  return result;
#else''')
    replace(omni,'  return matches;\n}\n\n// Comparison function','  return matches;\n#endif\n}\n\n// Comparison function')

def wave():
    toolbar=src/'chrome/browser/ui/android/toolbar/java/src/org/chromium/chrome/browser/toolbar/ToolbarProgressBar.java'
    manager=base/'src/org/chromium/chrome/browser/toolbar/ToolbarManager.java'
    anchor='        mProgressBarContainer = progressBarStub.inflate();'
    replace(manager,anchor,'''        if (!ChromeFeatureList.sAndroidAnimatedProgressBarInBrowser.isEnabled()) {
            progressBarStub.getLayoutParams().height =
                    Math.round(9f * mActivity.getResources().getDisplayMetrics().density);
        }
'''+anchor)
    replace(toolbar,'        return mProgressBarHeight;','''        return shouldAnimateCompositedLayer() ? mProgressBarHeight
                : Math.round(9f * getResources().getDisplayMetrics().density);''')
    replace(toolbar,'        mAnimatingView = animatingView;','''        if (!shouldAnimateCompositedLayer()) {
            animatingView.setVisibility(INVISIBLE);
            return;
        }
        mAnimatingView = animatingView;''')
    replace(toolbar,'    public void setThemeColor(int color, boolean isIncognito) {','''    public void setThemeColor(int color, boolean isIncognito) {
        updateDromiteColors(color, isIncognito);
        if (!shouldAnimateCompositedLayer()) setBackground(null);
    }

    private void updateDromiteColors(int color, boolean isIncognito) {''')
    text=toolbar.read_text()
    start=text.find('    // Dromite: draw in the Android progress view')
    end=text.index('    @Override\n    public CharSequence getAccessibilityClassName()')
    put(toolbar,text[:end if start<0 else start]+(here/'wave.java.in').read_text()+'\n'+text[end:])

def compact():
    modules=src/'chrome/android/modules/chrome_feature_modules.gni'
    replace(modules,'  xr_module_desc,','  # Dromite phone APK excludes the optional XR feature.')
    template=src/'chrome/android/chrome_public_apk_tmpl.gni'
    replace(template,'    library_always_compress = []','    library_always_compress = [ "libchrome.so" ]')
    replace(base/'AndroidManifest.xml','android:largeHeap="false"','android:largeHeap="false" android:extractNativeLibs="true"')

if __name__=='__main__':
    brand()
    filters()
    local_lists()
    compact()
    performance()
    wave()
    args=src/'out/CrLabs/args.gn'
    if args.exists():
        replace(args,'chrome_public_manifest_package = "org.cromite.express"','chrome_public_manifest_package = "org.dromite.browser"')
