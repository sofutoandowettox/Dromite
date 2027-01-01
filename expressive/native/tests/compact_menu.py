"""Run the actual compact menu method against lightweight host models."""
import re
import subprocess
import tempfile
from pathlib import Path

method = (Path(__file__).resolve().parents[1] / 'compact-menu.java.in').read_text()
library = (Path(__file__).resolve().parents[1] / 'library.java.in').read_text(encoding="utf-8")
# Substitute only Chromium's resource-dependent construction of the parent row.
method += library[:library.index('        PropertyModel library')] + """
        moved = items;
        menu.add(first, new ListItem(R.id.history_parent_menu_id));
    }
"""
ids = sorted(set(re.findall(r'R.id.(\w+)', method)))
fields = ','.join(f'{name}={index+1}' for index, name in enumerate(ids))
code = """
import java.util.*;
class Menu {
    static class R { static class id { static int FIELDS; } }
    static class AppMenuItemProperties { static int MENU_ITEM_ID; }
    static class Tab {}
    record Model(int id) { int get(int key) { return id; } }
    static class ListItem {
        Model model;
        ListItem(int id) { model = new Model(id); }
    }
    static class ModelList extends ArrayList<ListItem> {
        void update(int i, ListItem item) { set(i, item); }
    }
    List<ListItem> moved;
    ListItem buildMoreToolsItem(Tab tab, List<ListItem> items) {
        moved = items;
        return new ListItem(R.id.more_tools_menu_id);
    }
    METHOD
    public static void main(String[] args) {
        Menu test = new Menu();
        ModelList menu = new ModelList();
        ListItem history = new ListItem(-1), settings = new ListItem(-2);
        ListItem exit = new ListItem(R.id.exit_id), group = new ListItem(R.id.add_to_group_menu_id);
        menu.addAll(List.of(group, history, settings, exit));
        test.compactDromiteMenu(menu, null);
        assert menu.size() == 4 && test.moved == null;
        menu.add(2, new ListItem(R.id.more_tools_menu_id));
        menu.add(1, new ListItem(R.id.quick_delete_divider_line_id));
        menu.add(new ListItem(R.id.ntp_customization_id));
        test.compactDromiteMenu(menu, null);
        assert menu.size() == 3 && menu.get(0) == history && menu.get(2) == settings;
        assert menu.get(1).model.id == R.id.more_tools_menu_id;
        assert test.moved.equals(List.of(group, exit));
        ListItem downloads = new ListItem(R.id.downloads_menu_id);
        ListItem bookmarks = new ListItem(R.id.all_bookmarks_menu_id);
        ListItem recent = new ListItem(R.id.recent_tabs_menu_id);
        menu.clear();
        menu.addAll(List.of(settings, downloads));
        test.dromiteLibrary(menu);
        assert menu.equals(List.of(settings, downloads));
        menu.addAll(List.of(bookmarks, recent, exit));
        test.dromiteLibrary(menu);
        assert menu.size() == 3 && menu.get(0) == settings && menu.get(2) == exit;
        assert menu.get(1).model.id == R.id.history_parent_menu_id;
        assert test.moved.equals(List.of(downloads, bookmarks, recent));
    }
}
""".replace('FIELDS', fields).replace('METHOD', method.replace('@Nullable ', ''))
with tempfile.TemporaryDirectory() as tmp:
    path = Path(tmp) / 'Menu.java'
    path.write_text(code)
    subprocess.run(['java', '-ea', str(path)], check=True)
