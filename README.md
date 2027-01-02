# NASP-Sailing

Not Another Skilling Plugin, for Sailing. Pick a goal level, and it tells you what's fastest right now, takes you there, and makes sure you have what you need when you arrive.

Set your goal in the side panel, press **Show me the way**, and follow the line. It leads you to training, not quests, but lists the quests that give Sailing XP. You get your first boat in the Pandemonium quest.

## What it does

- **Sea charting** works through one sea at a time, starting with the one that gives the most for the least sailing. It knows where ducks stop, where to use a weather station, and the answers to the mermaids' riddles.
- **Courier tasks** sends you to the notice board that pays best on average, outlines the tasks to take together, then goes through each crate: fetch it, load it, take it out again and hand it in. Tasks you've already taken are finished first, even if something else is faster. If there's something to chart on the way and it beats sailing straight on, you chart that too.
- **Barracuda Trials** takes over from level 30. A green line shows where to sail, around rocks and clouds and from crate to crate. Crates, the rum and the rocks that need a toad are marked.
- **Shipwreck salvaging** is slower but easy going, so it starts switched off.

**Your boat** comes first when you need it: you're led to the dock it's at, or to a shipwright if it's lost. At sea the line always goes by water, and only to ports you can dock at. Charting tools you don't have are fetched from your bank or the boat's cargo hold.

**On board**, it points out the helm, the sails when there's wind to catch, how long the speed boost lasts, which rapids would damage your boat, storm clouds about to strike, spots you can chart as you pass, when your boat needs mending, and when you're close enough to chart something or get off. How close is close enough gets more exact as you play.

The page shows the XP an hour to expect next to what you're really getting, which appears after about five minutes. Suggested rates are from the OSRS Wiki, except for couriers and for charting below level 22, which are estimates.

**Next for your boat** says which part to build next, where, and what's missing for it.

## What it needs

- **[Shortest Path](https://runelite.net/plugin-hub/show/shortest-path)** from the Plugin Hub. It draws the way and picks the quickest stop. Without it you still get the steps, arrows and outlines. The side panel tells you if it's missing or turned off.

## Good to know

- **Gear first.** If you need something from the bank, you go there first. The bank switches to a tab with just those items, each marked with how many to take.
- **Remembers where you were.** It carries on after a restart.
- **With NASP-Farming,** only one leads the way at a time. Start a farming run and Sailing waits, then goes on when the run is over.
- **Coming from Not Another Skilling Plugin?** Sailing was part of it up to 0.34. Your Sailing settings, your bank and how far you got are taken over the first time.
- **Two options change what a left click does**, and both are off by default: *Left-click the next step* and *Easier clicks aboard*. Hold shift for the usual click.
- It never clicks or types for you, and makes no network requests of its own.

## How the code works

For reviewers, and anyone curious.

| | |
|---|---|
| **Reads** | Levels, XP, quests, inventory, worn gear, the bank while it's open, and the boats, objects and NPCs around you |
| **Saves** | Its own settings, your bank contents and how far you got, through RuneLite |
| **Never** | Clicks, types, moves or trades for you, or changes another plugin's settings |
| **Doesn't use** | Network requests, telemetry, files, reflection, native code or extra libraries |

- **Start here:** [`NaspSailingPlugin.onGameTick`](src/main/java/com/keida/naspsailing/NaspSailingPlugin.java) is what happens every tick, in order.
- **Menus:** only [`TeleportClick`](src/main/java/com/keida/naspsailing/TeleportClick.java) and [`DeckClicks`](src/main/java/com/keida/naspsailing/DeckClicks.java) change them.
- **Full guide:** [How the code works](docs/ARCHITECTURE.md) has every file in one line, and what is tested.
- **Checked on every push:** a script searches the source for anything that would break the table above.

## Building

`./gradlew build` compiles and runs the tests, and `./gradlew run` starts RuneLite with the plugin loaded. Gradle needs Java 17 to 23 here.

Data and ideas from other projects are credited in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).
