#!/usr/bin/env python3
"""Keeps docs/ARCHITECTURE.md true: it names every file, and the plugin only does what it says."""
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
MAIN = ROOT / "src/main/java/com/keida/naspconstruction"
GUIDE = (ROOT / "docs/ARCHITECTURE.md").read_text(encoding="utf-8")


def code(path):
    """A Java file without its comments. Text in quotes stays."""
    return re.sub(r'"(?:\\.|[^"\\\n])*"|//[^\n]*|/\*.*?\*/', lambda m: m[0] if m[0][0] == '"' else " ",
                  path.read_text(encoding="utf-8"), flags=re.S)


SOURCES = {p: code(p) for p in (ROOT / "src/main/java").rglob("*.java")}

# What the guide says the plugin never does, and the only files that come near it.
LIMITS = {
    "network": (r"java\.net|okhttp|HttpClient|WebSocket|Socket\b", set()),
    "files": (r"java\.nio\.file|\bFile(?:s|path|Reader|Writer|InputStream|OutputStream)?\b\s*[.(]|RandomAccessFile", set()),
    "tables that come with it": (r"java\.io", {"Lines"}),
    "reflection or native code": (r"java\.lang\.reflect|getDeclared|setAccessible\(|Class\.forName|\bnative\b|System\.load|sun\.misc", set()),
    "other programs": (r"ProcessBuilder|Runtime\.getRuntime|System\.getenv|Thread\.sleep", set()),
    "browser": (r"LinkBrowser|Desktop\.", set()),
    "game input": (r"java\.awt\.Robot|menuAction|dispatchEvent|new KeyEvent|setVarp\w*\(|runScript|hopToWorld|sendMessage", set()),
    "keys, only changing one the player presses": (r"KeyEvent", {"BuildKey"}),
    "variables, only for what is shown": (r"setVarbit\w*\(", {"BankTab"}),
    "menus": (r"createMenuEntry|setMenuEntries|removeMenuEntry", {"TeleportClick"}),
    "chat": (r"addChatMessage", set()),
    "other players": (r"getPlayers\(|\.players\(\)|PlayerSpawned", set()),
}


class CodeGuideTest(unittest.TestCase):
    def test_only_does_what_the_guide_says(self):
        for what, (pattern, allowed) in LIMITS.items():
            self.assertEqual(allowed, {p.stem for p, text in SOURCES.items() if re.search(pattern, text)}, what)

    def test_only_saves_its_own_settings(self):
        for path, text in SOURCES.items():
            for group in re.findall(r"\b(?:un)?set(?:RSProfile)?Configuration\(\s*([^,]+),", text):
                self.assertEqual("ConstructionConfig.GROUP", group, path.stem)
        self.assertIn('String GROUP = "%s"' % re.search(r"group `(\w+)`", GUIDE)[1], SOURCES[MAIN / "ConstructionConfig.java"])

    def test_the_panel_shows_the_right_version(self):
        shown = re.search(r'VERSION = "([\d.]+)"', SOURCES[MAIN / "Pages.java"])[1]
        self.assertIn(f"version = '{shown}'", (ROOT / "build.gradle").read_text(encoding="utf-8"))
        self.assertIn(f"version={shown}", (ROOT / "runelite-plugin.properties").read_text(encoding="utf-8"))

    def test_what_changes_a_left_click_is_off_by_default(self):
        for option in ("leftClickTeleports",):
            self.assertRegex(SOURCES[MAIN / "ConstructionConfig.java"], r"boolean %s\(\)\s*\{\s*return false;" % option)

    def test_every_file_is_in_the_guide_once(self):
        table = GUIDE[GUIDE.index("## Every file"):GUIDE.index("## How it's checked")]
        named = [n for line in table.splitlines() if line.startswith("| `") for n in re.findall(r"`(\w+)`", line.split("|")[1])]
        self.assertEqual(sorted(p.stem for p in SOURCES), sorted(named))

    def test_names_and_links_exist(self):
        for test in re.findall(r"`(\w+Test)`", GUIDE):
            self.assertTrue((ROOT / f"src/test/java/com/keida/naspconstruction/{test}.java").exists(), test)
        for name, method in re.findall(r"`([A-Z]\w+)\.([a-z]\w+)`", GUIDE):
            self.assertRegex(SOURCES[MAIN / f"{name}.java"], r"[\w>] %s\(" % method, f"{name}.{method}")
        for link in re.findall(r"\]\((?!http)([^)#]+)", GUIDE):
            self.assertTrue((ROOT / "docs" / link).exists(), link)


if __name__ == "__main__":
    unittest.main()
