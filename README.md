# NASP-Farming

Not Another Skilling Plugin, for Farming. Pick a goal level, and it tells you what to do next, takes you there, and makes sure you have what you need when you arrive: tree runs from start to finish, with herbs, bird houses and farming contracts if you want them.

Set your goal in the side panel, press the button, and follow the line.

**Looking for Sailing?** That was part of this plugin up to 0.34 and is moving to one of its own, NASP-Sailing. Your Farming settings stay as they were.

## What it needs

- **[Shortest Path](https://runelite.net/plugin-hub/show/shortest-path)** from the Plugin Hub. It draws the way and picks the quickest stop. Without it you still get the steps, arrows and outlines.
- **Time Tracking**, which comes with RuneLite and is on unless you turned it off. It remembers your farming patches.

The side panel tells you if either one is missing or turned off.

## Showing the way

- **Gear first.** If you need something from the bank, you go there first. The bank switches to a tab with just those items, each marked with how many to take. What to take as notes is kept apart at the bottom.
- **What to click.** Caves, ladders, closed doors, boat captains, teleport menus and the quetzal map are pointed out as you get to them, with a sign saying what to do.
- **Remembers where you were.** It carries on after a restart. With another NASP plugin, only one leads the way at a time, and the other one waits.

## The Farming page

The page answers three questions:

| | |
|---|---|
| **What now?** | Do a run, buy supplies, or which quest to do while everything grows |
| **What to buy?** | Saplings and gardener payments for the next few days, minus what you own, with Grand Exchange prices. Ironmen get a gather list. |
| **What's worth unlocking?** | Quests and levels, ranked by how many days they take off the road to your goal |

Below that are your patches with the time each will be ready, and the road to your goal: when you'll get there, what it costs, and when to switch trees. Click a patch to go there next, or right-click it to skip it.

Every patch is a tile: green when it's ready, with a bar while it grows. Point at one to see what's in it. Click a heading to open or close what's under it.

**On a run**, press **Start run** and it goes:

1. Check your bank, buy what's missing, take it all out. If it won't fit in one inventory, the run is split into trips, and each trip only lists what it needs.
2. Go to the quickest patch first. Stops close to each other, such as Falador and Taverley, are done together to save teleports. The patch is outlined with a sign showing what to plant, and only that item is outlined in your inventory.
3. Pay the gardener, then on to the next one.

A herb sack you own is packed for the herbs, with a reminder to open it. Without one, the tool leprechaun is pointed out when your herbs need noting, and ultracompost goes along as notes to leave with him.

Teleports that land near your patches and stamina potions are on the packing list too, and both can be turned off. With a pool that restores run energy in your house, you can have that instead of potions. Have portals, a jewellery box or a spirit tree in your house? Tick them in Shortest Path's settings under **Player-Owned House**, and it packs house teleports in place of the tabs they replace. On the standard spellbook with the runes in your rune pouch, you're told to cast teleports and the tabs stay home. Shortest Path is told to use the teleports you carry for as long as the run lasts. Your saved settings for it aren't changed.

**Left-click the next step**, off by default, puts the next stop first on the teleport that goes there, *Travel* on whoever has the boat, *Pay* on the gardener, *Reset* on a full bird house, *Configure* on a fairy ring and the right amount on what to take out of the bank, so one left click does it. Hold shift for the usual click. It's in the settings under **Showing the way**.

You only press the button once. From then on, a message tells you when a run is ready, also when you log in. Press **Go now** and it takes you to the nearest bank first, to see what you have, unless you already carry everything. **Snooze** puts it off, and **Turn off** keeps it quiet until you press the button again.

**What to plant** shows the tree for each kind of patch. The fastest one too expensive? Press **-** to drop to the next one down, and **+** to go back up. The buy list, the bank tab and the time to your goal follow along.

**On your runs** has switches for trees, herb patches, bird houses and farming contracts, and for whether the last three can start a run on their own. Done with trees? Turn them off and it does just herb runs. **Pick the fruit** has you empty fruit trees before they're cleared. **Garden pie**, at the levels where it helps, gets you into the next part of the Farming Guild three levels early. **Hespori** times the farming boss and takes you there on a trip of its own, since it needs combat gear. What your account can't do yet is greyed out with the reason. None of this counts towards the road to your goal, which goes by trees alone.

## Good to know

- Open your bank once so it knows what you have, and the Farming Guild seed vault if you use it.
- A patch shows "not seen yet" until you've been near it.
- Farming plans assume you pay the gardeners, so trees don't die.
- Quests are only checked for their Farming level. Use Quest Helper for the rest.
- It never clicks or types for you, and makes no network requests of its own.

## How the code works

For reviewers, and anyone curious.

| | |
|---|---|
| **Reads** | Levels, XP, quests, inventory, worn gear, the bank and seed vault while they're open, and what Time Tracking knows about your patches |
| **Saves** | Its own settings, your bank and seed vault contents and the run in progress, through RuneLite |
| **Never** | Clicks, types, moves or trades for you, or changes another plugin's settings |
| **Doesn't use** | Network requests, telemetry, files, reflection, native code or extra libraries |

- **Start here:** [`NaspPlugin.onGameTick`](src/main/java/com/keida/nasp/NaspPlugin.java) is what happens every tick, in order.
- **Menus:** only [`TeleportClick`](src/main/java/com/keida/nasp/TeleportClick.java) changes them, for one option that's off by default.
- **Full guide:** [How the code works](docs/ARCHITECTURE.md) has a diagram, every file in one line, and what is tested.
- **Checked on every push:** a script searches the source for anything that would break the table above.

## Building

`./gradlew build` compiles and runs the tests, and `./gradlew run` starts RuneLite with the plugin loaded. Gradle needs Java 17 to 23 here. If yours is newer, `scripts/play-test.sh` finds a suitable one. `scripts/test-client.sh --share` lets that test client use your normal plugins and settings, with one set of farming times for both, and `--unshare` undoes it.

Data and ideas from other projects are credited in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).
