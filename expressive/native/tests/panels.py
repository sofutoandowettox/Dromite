"""Run in CrLabsAndroid after apply-ui.py. No device or writes to Chromium."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from dromite_panels import install

src = Path('/work/chromium/src')
android = '{http://schemas.android.com/apk/res/android}'


def unchanged(path, code):
    assert path.read_text() == code, f'Overlay missing or repeated: {path}'


install(src, unchanged)
layout = ET.parse(src / 'chrome/android/java/res/layout/find_in_page.xml').getroot()
views = {e.get(android+'id').split('/')[-1]: e for e in layout}
assert layout.tag == 'LinearLayout'
assert views['find_query'].get(android+'layout_weight') == '1'
assert views['find_status'].get(android+'layout_width') == 'wrap_content'
for name in ('find_prev_button', 'find_next_button', 'close_find_button'):
    assert views[name].tag.endswith('ChromeImageButton')
    assert views[name].get(android+'contentDescription')

info = src / 'components/page_info/android/java'
row = ET.parse(info / 'res/layout/page_info_row.xml').getroot()
icon = row.find(f".//*[@{android}id='@+id/page_info_row_icon']")
for dimension in ('layout_width', 'layout_height'):
    assert icon.get(android+dimension) == '24dp'
code = (info / 'src/org/chromium/components/page_info/PageInfoRowView.java').read_text()
assert 'params.rowTint == 0 && params.titleTint == 0 && params.iconTint == 0' in code
assert 'mIcon.setImageResource(params.iconResId)' in code
assert 'context.getColor(params.iconTint)' in code
assert 'context.getColor(params.titleTint)' in code
print('Panel overlay stable, find controls labelled, page info icon and tint hooks preserved')