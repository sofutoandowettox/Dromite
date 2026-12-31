"""Install the Pulse bridge without altering Cromite's existing freeze path."""
from pathlib import Path

def install(src, put):
    browser = src/'chrome/android/java/src/org/chromium/chrome/browser'
    def before(path, anchor, code):
        s = path.read_text()
        if code in s:
            return
        if s.count(anchor) != 1:
            raise ValueError(f'Check {path}: {anchor}')
        put(path, s.replace(anchor, code + '\n' + anchor))

    java = browser/'about_settings/AboutSettingsBridge.java'
    before(java, 'import org.chromium.build.annotations.NullMarked;',
           'import org.chromium.content_public.browser.WebContents;')
    before(java, '    /** Worker-thread only.', '''    public static int pulsePage(WebContents contents, int action, int minutes) {
        return AboutSettingsBridgeJni.get().pulsePage(contents, action, minutes);
    }
''')
    before(java, '        @JniType("std::string")\n        String getApplicationVersion();',
           '''        int pulsePage(@JniType("content::WebContents*") WebContents contents, int action, int minutes);
''')
    cpp = src/'chrome/browser/android/preferences/about_settings_bridge.cc'
    before(cpp, '// Must come after all headers', '''#include "base/feature_list.h"
#include "chrome/browser/performance_manager/policies/discard_eligibility_policy.h"
#include "components/performance_manager/public/performance_manager.h"
#include "content/public/browser/navigation_controller.h"
#include "content/public/browser/navigation_entry.h"
#include "content/public/browser/site_instance.h"
#include "content/public/browser/web_contents.h"
#include "content/public/common/content_features.h"
''')
    s = cpp.read_text()
    end = s.index('struct DromiteInput {')
    start = s.find('// Pulse checks and actions')
    put(cpp, s[:end if start < 0 else start] +
        Path(__file__).with_name('pulse.cc.in').read_text().rstrip() + '\n\n' + s[end:])

    activity = browser/'ChromeTabbedActivity.java'
    name = 'org.chromium.chrome.browser.expressive.Pulse'
    before(activity, '    @Override\n    public void onResumeWithNative() {',
           f'    private final {name} mDromitePulse = new {name}();\n')
    for anchor, call in [
            ('        super.onResumeWithNative();', 'resume(this)'),
            ('    public void onPauseWithNative() {', 'pause()'),
            ('    public void onDestroyInternal() {', 'destroy()')]:
        code = activity.read_text()
        line = f'        mDromitePulse.{call};'
        if line not in code:
            assert code.count(anchor) == 1
            put(activity, code.replace(anchor, anchor + '\n' + line))
