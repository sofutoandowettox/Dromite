"""Install the Android UI in the patched Chromium source tree, before gn gen."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET

src = Path('/work/chromium/src')
here = Path(__file__).resolve().parent
package = 'org.chromium.chrome.browser.expressive'
java = 'java/src/' + package.replace('.', '/')
chrome = src / 'chrome/android'
layouts = {
    'chrome/android/java/res/layout/mv_tiles_layout.xml': ('HorizontalScrollView', 'TileShelf'),
    'chrome/android/java/res/layout/ntp_shortcuts.xml': ('LinearLayout', 'HomeDeck'),
    'chrome/android/java/res/layout/incognito_description_layout.xml': ('LinearLayout', 'MoonDeck'),
    'chrome/browser/ui/android/toolbar/java/res/layout/toolbar_phone.xml': ('LinearLayout', 'ToolRail'),
    'components/browser_ui/widget/android/java/res/layout/app_menu_layout.xml': ('FrameLayout', 'PopMenu'),
    'chrome/android/features/tab_ui/java/res/layout/tab_switcher_pane_layout.xml': ('FrameLayout', 'TabDeck'),
}

def put(path, text):
    if not path.exists() or path.read_text() != text:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)

def layout(path, old, cls):
    name = package + '.' + cls
    xml = path.read_text()
    if '<' + name not in xml:
        if (xml.count('<'+old) != 1 and ET.fromstring(xml).tag != old) or xml.count('</'+old+'>') != 1:
            raise ValueError(f'Unexpected container: {path}')
        xml = xml.replace('<'+old, '<'+name,1).replace('</'+old+'>','</'+name+'>')
    if sum(e.tag==name for e in ET.fromstring(xml).iter()) != 1:
        raise ValueError(path)
    put(path, xml)

def settings():
    path = chrome / 'java/res/xml/main_preferences.xml'
    xml = path.read_text()
    xml=re.sub(r'    <Preference\s+[^<>]*android:key="adblock"[^<>]*/>\s*\n', '', xml)
    if 'AdBlockPreferences' in xml or 'android:key="adblock"' in xml:
        raise ValueError('Legacy preference still present')
    groups = [
        ('basics_section','notification_category_browser','search_engine default_browser address_bar homepage tabs appearance'),
        ('lab_security','promo_text_security','privacy safety_hub content_settings notifications'),
        ('lab_data','menu_passwords_and_autofill','autofill_and_passwords autofill_section passwords autofill_payment_methods autofill_addresses autofill_options'),
        ('advanced_section','prefs_section_advanced','downloads languages accessibility userscripts_settings useragent_settings developer about_chrome'),
    ]
    if 'android:key="lab_security"' not in xml:
        start = xml.index('    <PreferenceCategory\n        android:key="basics_section"')
        for key,title,_ in groups[1:3]:
            xml = xml[:start]+f'    <PreferenceCategory android:key="{key}" android:order="1" android:title="@string/{title}"/>\n'+xml[start:]
    if 'android:key="dromite_filters"' not in xml:
        xml=xml.replace('</PreferenceScreen>', '''    <org.chromium.components.browser_ui.settings.ChromeBasePreference
        android:key="dromite_filters"
        android:order="85"
        android:title="Dromite"/>
</PreferenceScreen>''')
    xml=re.sub(r'    <[^<>]*android:key="dromite_style"[^<>]*/>\s*\n', '', xml)
    if 'android:key="dromite_pulse"' not in xml:
        xml=xml.replace('</PreferenceScreen>', '''    <org.chromium.components.browser_ui.settings.ChromeBasePreference
        android:key="dromite_pulse"
        android:order="66"
        android:title="Dromite Pulse"/>
</PreferenceScreen>''')
    if 'android:key="dromite_section"' not in xml:
        xml = xml.replace('</PreferenceScreen>', '    <PreferenceCategory android:key="dromite_section" android:order="1" android:title="Dromite"/>\n</PreferenceScreen>')
    order = {k:10*i for i,k in enumerate([k for group,_,items in groups for k in [group,*items.split()]],1)}
    order.update(dromite_section=1, appearance=2, dromite_filters=3, dromite_pulse=4)
    titles = {k:title for k,title,_ in groups}
    def update(m):
        node=m[0]
        key=re.search(r'android:key="([^"]+)"',node)[1]
        if key in order:
            node=re.sub(r'android:order="\d+"',f'android:order="{order[key]}"',node)
        if key == 'appearance':
            node = node.replace('android:title="Personalization"', 'android:title="Dromite Canvas"')
        if key in titles:
            node=re.sub(r'android:title="[^"]+"',f'android:title="@string/{titles[key]}"',node)
        return node
    xml=re.sub(r'<[\w.]+\s+[^<>]*android:key="[^"]+"[^<>]*/>',update,xml)
    ns='{http://schemas.android.com/apk/res/android}'
    items={e.get(ns+'key'):int(e.get(ns+'order')) for e in ET.fromstring(xml)}
    if not order.items() <= items.items():
        raise ValueError(order.items()-items.items())
    put(path,xml)

files=sorted((here/'ui').glob('*.java'))
for f in files:
    put(chrome/java/f.name, f.read_text())
gn=chrome/'BUILD.gn'
s=gn.read_text()
anchor='    sources = chrome_java_sources\n'
block='    sources += [\n'+''.join(f'      "{java}/{f.name}",\n' for f in files)+'    ]\n'
if block not in s:
    if java in s:
        s=re.sub(r'    sources \+= \[\n(?:      "'+re.escape(java)+r'/\w+\.java",\n)+    \]\n','',s)
    if s.count(anchor)!=1 or java in s: raise ValueError('Check chrome_java sources')
    put(gn,s.replace(anchor,anchor+block))
dep='      "//chrome/browser/download/internal/android:java_resources",\n'
anchor='      "//chrome/browser/download/android:factory_java",\n'
s=gn.read_text()
if dep not in s:
    assert anchor in s
    put(gn,s.replace(anchor,anchor+dep,1))
app=chrome/'java/src/org/chromium/chrome/browser/ChromeApplicationImpl.java'
s=app.read_text()
anchor='        assert SplitCompatApplication.isBrowserProcess();'
hook='        org.chromium.chrome.browser.expressive.Screens.install(getApplication());'
if hook not in s:
    assert s.count(anchor)==1
    put(app,s.replace(anchor,anchor+'\n'+hook))
def after(path,marker,statement):
    s=path.read_text()
    if statement not in s:
        assert s.count(marker)==1
        put(path,s.replace(marker,marker+'\n        '+statement))
after(app,hook,'org.chromium.chrome.browser.expressive.FilterPanel.initialize();')
main=chrome/'java/src/org/chromium/chrome/browser/settings/MainSettings.java'
marker='    public MainSettings() {'
source=main.read_text().replace('        org.chromium.chrome.browser.expressive.FilterPanel.bind(findPreference("dromite_filters"));\n','')
if 'mDromiteImport =' not in source:
    assert source.count(marker)==1
    source=source.replace(marker, '    private final org.chromium.chrome.browser.expressive.ListImport mDromiteImport = new org.chromium.chrome.browser.expressive.ListImport(this);\n\n'+marker)
put(main,source)
after(main,'SettingsUtils.addPreferencesFromResource(this, R.xml.main_preferences);',
      'mDromiteImport.bind(findPreference("dromite_filters"));')
bind='org.chromium.chrome.browser.expressive.StylePanel.bind(findPreference("dromite_style"));'
put(main,main.read_text().replace('        '+bind+'\n',''))
after(main,'mDromiteImport.bind(findPreference("dromite_filters"));',
      'org.chromium.chrome.browser.expressive.PulsePanel.bind(findPreference("dromite_pulse"));')
appearance=chrome/'java/res/xml/appearance_preferences.xml'
xml=appearance.read_text()
if 'android:key="dromite_style"' not in xml:
    at=xml.index('    <Preference\n')
    put(appearance,xml[:at]+'    <Preference android:key="dromite_style" android:order="-1" android:title="Dromite Canvas" />\n'+xml[at:])
after(chrome/'java/src/org/chromium/chrome/browser/appearance/settings/AppearanceSettingsFragment.java',
      'SettingsUtils.addPreferencesFromResource(this, R.xml.appearance_preferences);',bind)
popup=src/'chrome/browser/ui/android/appmenu/internal/java/src/org/chromium/chrome/browser/ui/appmenu/AppMenu.java'
put(popup,popup.read_text().replace('/* drillDownOverrideValue= */ null);',
    '/* drillDownOverrideValue= */ contentView.getResources().getConfiguration().screenWidthDp < 600 ? Boolean.TRUE : null);'))
for path, entries in layouts.items():
    layout(src/path,*entries)
settings()
menu = chrome / 'java/src/org/chromium/chrome/browser/tabbed_mode/TabbedAppMenuPropertiesDelegate.java'
source = menu.read_text()
start = '    private ListItem buildMoreToolsItem(@Nullable Tab currentTab) {'
call = '            populatePageModeMenuWithoutSubmenus(\n                    modelList, currentTab, url, isNativePage, isFileScheme, isContentScheme);'
if 'compactDromiteMenu(modelList' not in source:
    assert source.count(start) == source.count(call) == 1
    source = source.replace(call, call + '\n            compactDromiteMenu(modelList, currentTab);')
    source = source.replace(start, start + """
        return buildMoreToolsItem(currentTab, new ArrayList<>());
    }

    private ListItem buildMoreToolsItem(@Nullable Tab currentTab, List<ListItem> extras) {""")
    anchor = '                    List<ListItem> submenuItems = new ArrayList<>();'
    index = source.index(anchor, source.index(start))
    source = source[:index] + source[index:].replace(anchor, anchor.replace('<>();', '<>(extras);'), 1)
if 'dromiteLibrary(modelList);' not in source:
    source=source.replace('compactDromiteMenu(modelList, currentTab);','compactDromiteMenu(modelList, currentTab);\n            dromiteLibrary(modelList);')
begin = source.find('    private void compactDromiteMenu(')
if begin < 0:
    begin = source.index(start)
put(menu, source[:begin] + (here/'compact-menu.java.in').read_text() + '\n' + (here/'library.java.in').read_text() + '\n' + source[source.index(start):])
tab = chrome / 'java/src/org/chromium/chrome/browser/tab/TabImpl.java'
source = tab.read_text()
anchor = '            GURL fixedUrl = UrlFormatter.fixupUrl(params.getUrl());'
if 'expressive.ClearUrls.clean(' not in source:
    assert source.count(anchor) == 1
    put(tab, source.replace(anchor, """            if (params.getPostData() == null && params.getUrl().contains("?")
                    && org.chromium.chrome.browser.expressive.FilterPanel.cleanLinks()) {
                String cleaned = org.chromium.chrome.browser.expressive.ClearUrls.clean(params.getUrl());
                if (!cleaned.equals(params.getUrl())) params.setUrl(cleaned);
            }
""" + anchor))
from dromite_omnibox import install as install_omnibox
install_omnibox(src, put)
from dromite_motion import install as install_motion
install_motion(src, put)
from dromite_panels import install as install_panels
install_panels(src, put)
from dromite_actions import install as install_actions
install_actions(src, put)
from dromite_feedback import install as install_feedback
install_feedback(src, put)
from dromite_pulse import install as install_pulse
install_pulse(src, put)
print('Installed',len(files),'Java sources,',len(layouts),'layouts and main preferences',flush=True)
