package org.chromium.chrome.browser.expressive;

import android.animation.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.view.animation.*;
import android.widget.*;

import org.chromium.chrome.R;

final class Marks {
    static final int CLOCK = 1,
            SAVE = 2,
            MASK = 3,
            SHIELD = 4,
            SEARCH = 5,
            WORLD = 6,
            BLOCK = 7,
            KEY = 8,
            CARD = 9,
            PIN = 10,
            HOME = 11,
            DEVICE = 12,
            SLIDERS = 13,
            STAR = 14,
            ADD = 15,
            CHECK = 16,
            THEME = 17,
            INFO = 18,
            CLOSE = 19,
            BELL = 20,
            CODE = 21,
            ACCESS = 22,
            SITE = 23,
            GROUP = 24,
            LANGUAGE = 25,
            BRANCH = 26, DOCUMENT = 27, TRACKER = 28, TRASH = 29,
            TABS = 30, ADDRESS = 31, HANDOFF = 32, PALETTE = 33, PREVIOUS = 34, NEXT = 35, EXIT = 36, FOLDER = 37, TOOLS = 38, PULSE = 39;

    private static void line(Canvas c, Paint p, float... a) {
        Path path = new Path();
        path.moveTo(a[0], a[1]);
        for (int i = 2; i < a.length; i += 2) path.lineTo(a[i], a[i + 1]);
        c.drawPath(path, p);
    }

    // Cache pixels only. Each view retains its own drawable state and tint.
    private static final android.util.LruCache<String, Bitmap> icons =
            new android.util.LruCache<String, Bitmap>(384 * 1024) {
                @Override
                protected int sizeOf(String key, Bitmap bitmap) {
                    return bitmap.getAllocationByteCount();
                }
            };

    static BitmapDrawable icon(View view, int kind, int size, int ink, int tile) {
        int px = Math.round(size * view.getResources().getDisplayMetrics().density);
        String key = kind + ":" + size + ":" + px + ":" + ink + ":" + tile;
        Bitmap cached = icons.get(key);
        if (cached != null) return new BitmapDrawable(view.getResources(), cached);
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(px / 24f, px / 24f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (tile != 0) {
            p.setColor(tile);
            if (size >= 60) {
                Path flower = new Path();
                for (int i = 0; i < 360; i++) {
                    double a = Math.toRadians(i), r = 11.15 + .72 * Math.cos(10 * a);
                    float x = 12 + (float) (r * Math.cos(a)), y = 12 + (float) (r * Math.sin(a));
                    if (i == 0) flower.moveTo(x, y);
                    else flower.lineTo(x, y);
                }
                flower.close();
                c.drawPath(flower, p);
            } else c.drawRoundRect(0, 0, 24, 24, kind % 2 == 0 ? 8 : 12, kind % 2 == 0 ? 8 : 12, p);
            c.scale(.62f, .62f, 12, 12);
        }
        p.setColor(ink);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(2.1f);
        switch (kind) {
            case PULSE:
                line(c, p, 2, 13, 6, 13, 9, 4, 14, 20, 17, 10, 19, 13, 22, 13);
                break;
            case PREVIOUS:
                line(c, p, 5, 15, 12, 8, 19, 15);
                break;
            case NEXT:
                line(c, p, 5, 9, 12, 16, 19, 9);
                break;
            case TABS:
                Path tabs = new Path();
                tabs.moveTo(3, 15);
                tabs.lineTo(3, 7);
                tabs.quadTo(3, 3, 7, 3);
                tabs.lineTo(15, 3);
                c.drawPath(tabs, p);
                c.drawRoundRect(7, 7, 21, 21, 4, 4, p);
                line(c, p, 11, 12, 17, 12);
                break;
            case ADDRESS:
                c.drawRoundRect(1.5f, 5, 22.5f, 19, 7, 7, p);
                c.drawCircle(8.5f, 11.5f, 2.5f, p);
                line(c, p, 10.5f, 13.5f, 12, 15);
                line(c, p, 16, 10, 16, 14);
                break;
            case HANDOFF:
                Path open = new Path();
                open.moveTo(11, 4);
                open.lineTo(7, 4);
                open.quadTo(3, 4, 3, 8);
                open.lineTo(3, 17);
                open.quadTo(3, 21, 7, 21);
                open.lineTo(16, 21);
                open.quadTo(20, 21, 20, 17);
                open.lineTo(20, 13);
                c.drawPath(open, p);
                line(c, p, 10, 14, 21, 3);
                line(c, p, 14, 3, 21, 3, 21, 10);
                break;
            case PALETTE:
                Path palette = new Path();
                palette.moveTo(12, 2.5f);
                palette.cubicTo(25, 2.5f, 24, 16, 16, 14);
                palette.cubicTo(9, 13, 19, 22, 11, 21.5f);
                palette.cubicTo(-1, 21, 0, 3, 12, 2.5f);
                c.drawPath(palette, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(7, 12, 1.5f, p);
                c.drawCircle(10, 7.5f, 1.5f, p);
                c.drawCircle(15.5f, 8, 1.5f, p);
                break;
            case BRANCH:
                c.drawCircle(6, 5, 2.5f, p);
                c.drawCircle(18, 5, 2.5f, p);
                c.drawCircle(6, 19, 2.5f, p);
                line(c, p, 6, 7.5f, 6, 16.5f);
                Path fork = new Path();
                fork.moveTo(18, 7.5f);
                fork.cubicTo(18, 14, 6, 10, 6, 16.5f);
                c.drawPath(fork, p);
                break;
            case DOCUMENT:
                Path page = new Path();
                page.moveTo(7, 2.5f);
                page.lineTo(13, 2.5f);
                page.lineTo(19.5f, 9);
                page.lineTo(19.5f, 19);
                page.quadTo(19.5f, 21.5f, 17, 21.5f);
                page.lineTo(7, 21.5f);
                page.quadTo(4.5f, 21.5f, 4.5f, 19);
                page.lineTo(4.5f, 5);
                page.quadTo(4.5f, 2.5f, 7, 2.5f);
                c.drawPath(page, p);
                line(c, p, 13, 3, 13, 9, 19, 9);
                line(c, p, 8.5f, 13, 15.5f, 13);
                line(c, p, 8.5f, 17, 13, 17);
                break;
            case TRACKER:
                c.drawArc(2.5f, 2.5f, 21.5f, 21.5f, -18, 288, false, p);
                c.drawArc(7, 7, 17, 17, -10, 270, false, p);
                line(c, p, 12, 12, 19, 5);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(12, 12, 1.8f, p);
                c.drawCircle(19, 5, 2.3f, p);
                break;
            case TRASH:
                line(c, p, 4, 6, 20, 6);
                line(c, p, 9, 6, 10, 3, 14, 3, 15, 6);
                line(c, p, 6, 6, 7, 20, 17, 20, 18, 6);
                line(c, p, 10, 10, 10, 16);
                line(c, p, 14, 10, 14, 16);
                break;
            case CLOCK:
                c.drawArc(3, 3, 21, 21, 207, 298, false, p);
                line(c, p, 2, 4, 2, 9, 7, 9);
                line(c, p, 12, 7, 12, 12, 15.5f, 14);
                break;
            case SAVE:
                line(c, p, 12, 3, 12, 15);
                line(c, p, 7, 10, 12, 15, 17, 10);
                Path tray = new Path();
                tray.moveTo(3, 15);
                tray.quadTo(3, 21, 8, 21);
                tray.lineTo(16, 21);
                tray.quadTo(21, 21, 21, 15);
                c.drawPath(tray, p);
                break;
            case MASK:
                line(c, p, 3, 11, 21, 11);
                line(c, p, 6, 11, 8, 4, 12, 5, 16, 4, 18, 11);
                c.drawCircle(7, 17, 3.3f, p);
                c.drawCircle(17, 17, 3.3f, p);
                line(c, p, 10.5f, 16, 13.5f, 16);
                break;
            case SHIELD:
                Path shield = new Path();
                shield.moveTo(12, 2);
                shield.quadTo(16, 4.5f, 20, 5);
                shield.cubicTo(20, 14, 19, 18, 12, 22);
                shield.cubicTo(5, 18, 4, 14, 4, 5);
                shield.quadTo(8, 4.5f, 12, 2);
                c.drawPath(shield, p);
                line(c, p, 8.5f, 11, 11, 13.5f, 15.5f, 9);
                break;
            case CHECK:
                c.drawCircle(12, 12, 9, p);
                line(c, p, 9, 11, 11, 13, 15, 9);
                break;
            case SEARCH:
                c.drawCircle(10, 10, 7, p);
                line(c, p, 15, 15, 21, 21);
                break;
            case WORLD:
                c.drawCircle(12, 12, 9, p);
                c.drawOval(8, 3, 16, 21, p);
                line(c, p, 3, 12, 21, 12);
                break;
            case BLOCK:
                line(c, p, 8, 3, 16, 3, 21, 8, 21, 16, 16, 21, 8, 21, 3, 16, 3, 8, 8, 3);
                line(c, p, 8, 12, 16, 12);
                break;
            case KEY:
                c.drawCircle(7, 11, 4.7f, p);
                line(c, p, 12, 11, 21, 11, 21, 15);
                line(c, p, 17, 11, 17, 14);
                break;
            case CARD:
                c.drawRoundRect(2, 5, 22, 19, 3, 3, p);
                line(c, p, 2, 10, 22, 10);
                line(c, p, 6, 15, 9, 15);
                break;
            case PIN:
                c.drawArc(5, 3, 19, 17, 145, 250, false, p);
                line(c, p, 6.3f, 14, 12, 21, 17.7f, 14);
                c.drawCircle(12, 10, 2, p);
                break;
            case HOME:
                line(
                        c, p, 3, 10, 12, 3, 21, 10, 21, 20, 15, 20, 15, 14, 9, 14, 9, 20, 3, 20, 3,
                        10);
                break;
            case DEVICE:
                c.drawRoundRect(5, 2, 19, 22, 3, 3, p);
                line(c, p, 11, 18, 13, 18);
                break;
            case STAR:
                line(
                        c, p, 12, 2, 15, 9, 22, 9, 16.5f, 14, 18.5f, 21, 12, 17, 5.5f, 21, 7.5f, 14,
                        2, 9, 9, 9, 12, 2);
                break;
            case ADD:
                c.drawRoundRect(2.5f, 3, 21.5f, 21, 7, 7, p);
                line(c, p, 8, 12, 16, 12);
                line(c, p, 12, 8, 12, 16);
                break;
            case THEME:
                c.drawCircle(12, 12, 9, p);
                p.setStyle(Paint.Style.FILL);
                c.drawArc(3, 3, 21, 21, 90, 180, true, p);
                break;
            case INFO:
                c.drawCircle(12, 12, 9, p);
                line(c, p, 12, 11, 12, 16);
                c.drawPoint(12, 7, p);
                break;
            case CLOSE:
                line(c, p, 6, 6, 18, 18);
                line(c, p, 18, 6, 6, 18);
                break;
            case CODE:
                line(c, p, 7, 7, 2, 12, 7, 17);
                line(c, p, 17, 7, 22, 12, 17, 17);
                line(c, p, 14, 4, 10, 20);
                break;
            case ACCESS:
                c.drawCircle(12, 4, 2, p);
                line(c, p, 3, 8, 12, 10, 21, 8);
                line(c, p, 12, 10, 12, 14);
                line(c, p, 7, 21, 12, 14, 17, 21);
                break;
            case SITE:
                c.drawRoundRect(2, 4, 22, 20, 3, 3, p);
                line(c, p, 2, 9, 22, 9);
                line(c, p, 6, 14, 9, 14);
                line(c, p, 6, 17, 14, 17);
                break;
            case GROUP:
                c.drawRoundRect(3, 3, 11, 11, 2, 2, p);
                c.drawRoundRect(13, 13, 21, 21, 2, 2, p);
                c.drawCircle(7, 17, 3.6f, p);
                line(c, p, 17, 3, 17, 10);
                line(c, p, 13.5f, 6.5f, 20.5f, 6.5f);
                break;
            case EXIT:
                line(c, p, 11, 4, 4, 4, 4, 20, 11, 20);
                line(c, p, 10, 12, 21, 12);
                line(c, p, 16, 7, 21, 12, 16, 17);
                break;
            case FOLDER:
                line(c, p, 3, 9, 3, 5, 10, 5, 12, 8, 21, 8, 21, 19, 3, 19, 3, 9);
                line(c, p, 4, 10, 11, 10);
                break;
            case TOOLS:
                c.drawRoundRect(2, 7, 22, 20, 4, 4, p);
                line(c, p, 8, 7, 8, 4, 16, 4, 16, 7);
                line(c, p, 3, 13, 21, 13);
                line(c, p, 12, 12, 12, 15);
                break;
            case LANGUAGE:
                line(c, p, 2, 5, 14, 5);
                line(c, p, 8, 2, 8, 5);
                line(c, p, 12, 5, 9, 12, 3, 17);
                line(c, p, 5, 9, 10, 15);
                line(c, p, 12, 21, 17, 10, 22, 21);
                line(c, p, 14, 18, 20, 18);
                break;
            case BELL:
                c.drawArc(6, 4, 18, 16, 180, 180, false, p);
                line(c, p, 6, 10, 6, 14, 4, 17, 20, 17, 18, 14, 18, 10);
                line(c, p, 11, 21, 13, 21);
                break;
            default:
                line(c, p, 3, 8, 6, 8);
                line(c, p, 12, 8, 21, 8);
                c.drawCircle(9, 8, 3, p);
                line(c, p, 3, 16, 12, 16);
                line(c, p, 18, 16, 21, 16);
                c.drawCircle(15, 16, 3, p);
        }
        icons.put(key, b);
        return new BitmapDrawable(view.getResources(), b);
    }

    static void pop(View v, int delay) {
        float amount = Theme.current().amplitude();
        if (amount == 0 || !ValueAnimator.areAnimatorsEnabled()) return;
        ObjectAnimator a =
                ObjectAnimator.ofPropertyValuesHolder(
                        v,
                        PropertyValuesHolder.ofFloat("rotation", -13 * amount, 0),
                        PropertyValuesHolder.ofFloat("scaleX", 1 - .32f * amount, 1),
                        PropertyValuesHolder.ofFloat("scaleY", 1 - .32f * amount, 1));
        a.setDuration(480);
        a.setStartDelay(delay);
        a.setInterpolator(new OvershootInterpolator(1.35f));
        a.start();
    }

    static void menu(View row, Theme t) {
        int kind;
        int id = row.getId();
        if (id == R.id.preferences_id) kind = SLIDERS;
        else if (id == R.id.new_incognito_tab_menu_id) kind = MASK;
        else if (id == R.id.open_history_menu_id) kind = CLOCK;
        else if (id == R.id.downloads_menu_id) kind = SAVE;
        else if (id == R.id.new_tab_menu_id) kind = ADD;
        else if (id == R.id.all_bookmarks_menu_id) kind = STAR;
        else if (id == R.id.quick_delete_menu_id) kind = TRASH;
        else if (id == R.id.add_tab_to_new_group_menu_id || id == R.id.add_tab_to_group_menu_id) kind = GROUP;
        else if (id == R.id.recent_tabs_menu_id) kind = TABS;
        else if (id == R.id.history_parent_menu_id || id == R.id.bookmark_all_tabs_menu_id) kind = FOLDER;
        else if (id == R.id.more_tools_menu_id) kind = TOOLS;
        else if (id == R.id.ntp_customization_id) kind = PALETTE;
        else if (id == R.id.exit_id) kind = EXIT;
        else if (id == R.id.view_source_id) kind = CODE;
        else return;
        ImageView icon = row.findViewById(R.id.menu_item_icon);
        if (icon == null) icon = findIcon(row);
        if (icon != null) {
            int tint = kind == ADD ? t.onPrimary : kind == SLIDERS ? t.active : t.primary;
            icon.setImageDrawable(icon(row, kind, 23, tint, 0));
            icon.setImageTintList(android.content.res.ColorStateList.valueOf(tint));
        }
    }

    private static ImageView findIcon(View v) {
        if (v instanceof ImageView) return (ImageView) v;
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) {
                ImageView icon = findIcon(group.getChildAt(i));
                if (icon != null) return icon;
            }
        }
        return null;
    }
}
