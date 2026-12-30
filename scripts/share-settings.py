#!/usr/bin/env python3
"""Lets the test client use the settings folder of the normal RuneLite. Called by test-client.sh.

    share-settings.py import NORMAL OWN   brings what the test client knew (OWN) into the shared folder (NORMAL), once
    share-settings.py profile NORMAL OWN  makes the profile the test client starts with, if it isn't there

Accounts share one file in RuneLite, whatever the profile, and that's where patch times, runs and bank contents are. RuneLite
merges what several clients write to it. Settings and which plugins are on are kept by profile, so the test client gets a copy.
Lines are copied the way RuneLite wrote them, without reading what's escaped in them.
"""
import fcntl
import json
import os
import re
import sys
import tempfile
import time

PROFILE = "Plugin test"
ACCOUNTS = "$rsprofile"
OURS = {"notanotherskillingplugin", "combattraininglab", "becomecrab"}
SWITCHES = {"runelite." + name for name in ("naspplugin", "combattraininglabplugin", "becomecrabplugin")}
TIMES = "timetracking"
HELPER = "shortestpath"
HUB = "runelite.externalPlugins"
SEEN = re.compile(r"[^:]*\\:(\d{9,})$")


class Locked:
    """The same lock RuneLite takes before it writes a file."""

    def __init__(self, path):
        self.path = path + ".lck"

    def __enter__(self):
        self.file = open(self.path, "w")
        fcntl.lockf(self.file, fcntl.LOCK_EX)

    def __exit__(self, *problem):
        self.file.close()
        if os.path.exists(self.path):
            os.remove(self.path)


def read(path):
    values = {}
    if os.path.exists(path):
        with open(path, encoding="utf-8", errors="surrogateescape", newline="") as file:
            for line in file.read().split("\n"):
                line = line.rstrip("\r")
                parts = re.match(r"((?:\\.|[^\\=])+)=(.*)$", line, re.S)
                if parts and line[0] not in "#!":
                    values[parts[1]] = parts[2]
    return values


def replace(path, text):
    """Never leaves half a file behind."""
    handle, temp = tempfile.mkstemp(dir=os.path.dirname(path))
    with os.fdopen(handle, "w", encoding="utf-8", errors="surrogateescape", newline="") as file:
        file.write(text)
        file.flush()
        os.fsync(file.fileno())
    os.chmod(temp, os.stat(path).st_mode & 0o777 if os.path.exists(path) else 0o644)
    os.replace(temp, path)


def write(path, values):
    replace(path, "#RuneLite configuration\n" + "".join(f"{k}={v}\n" for k, v in values.items()))


def profiles(folder):
    try:
        with open(os.path.join(folder, "profiles.json"), encoding="utf-8") as file:
            return json.load(file)
    except FileNotFoundError:
        return {"profiles": []}


def file_of(folder, profile):
    return os.path.join(folder, f"{profile['name']}-{profile['id']}.properties")


def in_use(folder, leave_out=None):
    """The profile that's on, or else the first one."""
    usual = [p for p in profiles(folder)["profiles"] if not p["name"].startswith("$") and p["name"] != leave_out]
    return next((p for p in usual if p.get("active")), usual[0] if usual else None)


def split(key):
    """Group, account and name, with None for the account if it isn't about one."""
    group, _, rest = key.partition(".")
    if rest.startswith("rsprofile."):
        account, _, name = rest[len("rsprofile."):].partition(".")
        return group, account, name
    return group, None, rest


def accounts(values):
    """Which game account each key stands for."""
    found = {}
    for key, value in values.items():
        group, account, name = split(key)
        if group == "rsprofile" and account and name in ("accountHash", "type"):
            found.setdefault(account, {})[name] = value
    return {account: (about.get("accountHash"), about.get("type")) for account, about in found.items()}


def last_seen(values, account):
    times = [int(m[1]) for k, v in values.items() if split(k)[:2] == (TIMES, account) for m in [SEEN.match(v)] if m]
    return max(times, default=0)


def merge_accounts(normal, own):
    """Adds what the test client knew. The newest look at a patch wins, and for our own plugins the test client does."""
    merged = dict(normal)
    known = {about: account for account, about in accounts(normal).items() if about[0]}
    for account, about in accounts(own).items():
        target = known.get(about, account)
        newer = last_seen(own, account) > last_seen(normal, target)
        for key, value in own.items():
            group, whose, name = split(key)
            if whose != account:
                continue
            goal = f"{group}.rsprofile.{target}.{name}"
            if group == TIMES:
                mine, theirs = SEEN.match(value), SEEN.match(merged.get(goal, ""))
                wins = int(mine[1]) > int(theirs[1]) if mine and theirs else goal not in merged or newer
            else:
                wins = group in OURS or (group in (HELPER, "rsprofile") and goal not in merged)
            if wins:
                merged[goal] = value
    return merged


def merge_settings(normal, own):
    """The normal settings, with what the test client had for the plugins being tested and the hub plugins it needs."""
    merged = {k: v for k, v in normal.items() if k not in SWITCHES}
    for key, value in own.items():
        group = split(key)[0]
        if group in OURS or key in SWITCHES or (group == HELPER and key not in merged):
            merged[key] = value
    plugins = [p for part in (normal.get(HUB, ""), own.get(HUB, "")) for p in part.split(",") if p]
    if plugins:
        merged[HUB] = ",".join(dict.fromkeys(plugins))
    return merged


def bring_in(normal, own):
    path = os.path.join(normal, f"{ACCOUNTS}--1.properties")
    with Locked(path):
        before = read(path)
        after = merge_accounts(before, read(os.path.join(own, f"{ACCOUNTS}--1.properties")))
        changed = sum(before.get(k) != v for k, v in after.items())
        if changed:
            write(path, after)
    print(f"Brought over {changed} things the test client knew, such as patch times.")


def make_profile(normal, own):
    listing = os.path.join(normal, "profiles.json")
    with Locked(os.path.join(normal, "profiles")):
        about = profiles(normal)
        if any(p["name"] == PROFILE for p in about["profiles"]):
            return
        source = in_use(normal, PROFILE)
        if source is None:
            sys.exit("There's no profile in your normal RuneLite to copy. Start it once first.")
        mine = in_use(own) if own and os.path.isdir(own) else None
        made = {"id": time.time_ns(), "name": PROFILE, "sync": False, "active": False, "rev": -1, "defaultForRsProfiles": []}
        write(file_of(normal, made), merge_settings(read(file_of(normal, source)), read(file_of(own, mine)) if mine else {}))
        about["profiles"].append(made)
        replace(listing, json.dumps(about, ensure_ascii=False))
        print(f'Made the profile "{PROFILE}", a copy of "{source["name"]}".')


if __name__ == "__main__":
    if len(sys.argv) != 4 or sys.argv[1] not in ("import", "profile"):
        sys.exit(__doc__)
    (bring_in if sys.argv[1] == "import" else make_profile)(sys.argv[2], sys.argv[3])
