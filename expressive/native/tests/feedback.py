"""Verify the installed Android overlays without launching Chromium."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import dromite_feedback as overlay

src = Path('/work/chromium/src')
def unchanged(path, code):
    assert path.read_text() == code, path

overlay.install(src, unchanged)
base = src/'chrome/android'
browser = base/'java/src/org/chromium/chrome/browser'
factory = (browser/'download/DownloadNotificationFactory.java').read_text()
assert 'iconId = R.drawable.dangerous_filled_24dp;' in factory
assert 'downloadUpdate.getFileName() != null && !downloadUpdate.getIsOffTheRecord()' in factory
assert 'downloadUpdate.getTotalBytes() > 0 && !downloadUpdate.getIsOffTheRecord()' in factory
assert 'R.string.download_notification_incognito_subtext' in factory
assert len(set(overlay.ICONS.values())) == 5
android = '{http://schemas.android.com/apk/res/android}'
for name, data in overlay.ICONS.items():
    asset = 'dromite_download_' + name
    assert factory.count('R.drawable.'+asset) == 1
    icon = ET.parse(base/'java/res/drawable'/f'{asset}.xml').getroot()
    path = icon.find('path')
    assert path.get(android+'pathData') == data
    assert path.get(android+'strokeLineCap') == 'round'
    assert path.get(android+'strokeColor') == '#FFFFFFFF'
home = (browser/'expressive/HomeDeck.java').read_text()
dial = home[home.index('protected void onDraw(Canvas c)'):]
assert dial.index('p.setColor(t.primary)') < dial.index('c.drawPath(path, p)') < dial.index('p.setColor(t.onPrimary)')
assert dial.index('p.setColor(t.onPrimary)') < dial.index('c.drawLine(0, 0, 0, -20, p)') < dial.rindex('p.setColor(t.primary)')
assert 'params.setMarginEnd' in home
snack = (src/'chrome/browser/ui/messages/android/java/src/org/chromium/chrome/browser/ui/messages/snackbar/SnackbarView.java').read_text()
assert 'mActionButtonView.setOnClickListener(manager);' in snack
assert 'mDismissButtonView.setOnClickListener(dismissListener);' in snack
assert 'mCurrentSwipePosition >= mHorizontalTranslationPx' in snack
print('Clock colors, notification paths, incognito guards, warning and Snackbar handler hooks OK')
