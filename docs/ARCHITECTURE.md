# How the code works

A guide for anyone reviewing or changing NASP-Sailing (Not Another Skilling Plugin, for Sailing). You don't need to know the project, only Java.

**In one sentence:** the plugin looks at your Sailing level, boats and items, works out what's fastest to do next, and shows it in a side panel and with outlines, signs and a line to follow.

## What it touches

| | |
|---|---|
| **Reads from the game** | Levels and XP, inventory, worn gear, the bank while it's open, quests, the variables about boats, courier tasks and charting, and the boats, objects and NPCs around you |
| **Reads from RuneLite** | Item names and cached Grand Exchange prices |
| **Saves** | Only its own settings, group `naspsailing`, through RuneLite: your settings, and per account what's in your bank, the sea you're charting, and what it learned about docks and XP rates. RuneLite may sync these like any other setting. |
| **Takes over, once** | What the Sailing part of Not Another Skilling Plugin had saved, from before it got a plugin of its own. The old settings are only read. |
| **Shows** | A side panel, overlays, marks on the world map, the hint arrow, a tab in the bank through Bank Tags, and a timer |
| **Tells other plugins** | Shortest Path: where to draw the line, and which ways to use for it. Its saved settings aren't changed. NASP plugins for other skills: that this one leads the way or is done, so only one does at a time. |

What it does **not** do:

- It never clicks, types, moves or trades for you.
- It makes no network requests, sends no telemetry, and has no login.
- It reads no files except the tables that come with it, and writes none.
- It uses no reflection, no native code, no other programs, and no libraries besides what RuneLite has.
- It changes no other plugin's settings.
- It doesn't look at other players.

**Menus.** Two options change them, and both are off by default. *Left-click the next step* puts the next step first while you're being shown the way: the next stop on a teleport, *Travel* on whoever has the boat, *Bank* on a banker, and the right amount in the bank. *Easier clicks aboard* puts the cargo hold first when you're not steering, the sails last, and while steering in a Barracuda Trial everything on your own deck last that isn't for the trial. It also puts *Harvest* first on a crystal extractor that's ready. In our own bank tab, a click does nothing once there's enough. The next stop of a teleport with a menu inside its menu is repeated on top, like RuneLite's own swapper does. Nothing is taken out of the menu, holding shift gives the usual one, and the player still makes every click. All of it is in `TeleportClick` and `DeckClicks`, and `NaspSailingPlugin.onPostMenuSort` says when.

**Crewmates.** *Quiet crews*, off by default, hides what NPCs on boats say above their heads, on your own screen.

**The bank.** To show its tab, `BankTab` switches the bank to *all tabs* on your own screen, because Bank Tags only looks in the tab that's showing. Nothing in the bank is moved.

**The Barracuda Trials.** `RaceLine` draws a line from crate to crate around what's in the way. It shows where to steer and doesn't steer.

[`scripts/test_code_guide.py`](../scripts/test_code_guide.py) searches the source for code that would break this list, on every push. It also fails when this guide names a file that is gone, or misses one that is new.

## Where to start reading

1. `NaspSailingPlugin.onGameTick`: what happens every tick, in order.
2. `SailingGuide.onTick`: picks what to do, and where to go for it.
3. `Deck.refresh`: what to do on the boat right now.
4. `TeleportClick` and `DeckClicks`: everything that has to do with menus.

The game is read on the client thread, the road to the goal is worked out on RuneLite's own executor, and the side panel is drawn on the Swing thread from a finished `SailingView`.

## Every file

All in `src/main/java/com/keida/naspsailing`.

**Start here**

| File | What it does |
|---|---|
| `NaspSailingPlugin` | Start, stop and game events |
| `SailingConfig`, `ItemStyle` | The settings |
| `SailingGuide`, `SailingView` | Picks what to do, leads the way, and hands over what to show |
| `Errands` | Getting an upgrade or all of them at once, hidden plans or a crewmate, step by step |
| `Helpers` | Whether Shortest Path is there |
| `Turns` | Takes turns with the NASP plugins for other skills |

**On the boat**

| File | What it does |
|---|---|
| `Deck`, `Zone` | What to do on the boat right now, and the area to be in |
| `BoatHealth`, `SpeedBoost` | How the boat is holding up, and how long a boost lasts |
| `Cargo` | How full the cargo hold is |
| `CourierReader` | Reads the courier tasks and bounties from the game's tables |
| `RaceLine` | The line to sail in the Barracuda Trials |
| `Fittings` | What's built on each boat, and when the crystal extractor is ready |
| `DeckClicks` | *Easier clicks aboard*, and what *Left-click the next step* does at sea and by the dock |

**The way there and the bank**

| File | What it does |
|---|---|
| `WayFinder` | Asks Shortest Path for the quickest stop, and to draw the line |
| `Hop`, `NextClick` | One jump on the way, and what to click for it |
| `Teleport`, `QuetzalMap` | Which item is for which teleport, and where a landing site is on the map |
| `Scenery` | Finds objects and NPCs nearby |
| `TeleportClick` | *Left-click the next step* |
| `Packing`, `Stock`, `Banks` | What to take, what the player has, and which banks there are |
| `BankTab`, `BankLabels`, `BankClicks` | The bank tab with only what's needed, what it says there, and how many are on their way |

**On screen**

| File | What it does |
|---|---|
| `Pages`, `Page`, `SailingPanel` | The side panel, how a page is drawn, and what's on it |
| `GoalPicker`, `ItemTile`, `Ui`, `Pictures`, `Format` | The parts it's made of |
| `SailingOverlay`, `SeaOverlay` | Outlines on what to click, and what's in the water |
| `ShoalOverlay`, `CourseOverlay` | What to do with a trawling net, and where the boat is heading |
| `MapMarks` | Boats and things to chart on the world map |
| `BoardOverlay`, `CrateLabels` | The notice board, which port a crate goes to, and the ones to take out here |
| `YardOverlay` | Which boat to pick in the shipwright's window, and which part on the schematics board |
| `ItemOverlay`, `DestinationOverlay` | Outlines on items, and in windows with destinations |
| `NextStepBox`, `BoatHealthBox`, `SignBox`, `SpotAlert`, `Sign` | The box with the next step, warnings and signs |

**`sailing`: how the skill works, without the game**

| File | What it does |
|---|---|
| `Method`, `Voyage`, `RateMeter` | Ways to train, the road to a goal, and the XP an hour you really get |
| `SeaQuest` | Quests that give Sailing XP |
| `Chart`, `Reach` | Things to chart, and how close the boat has to be |
| `Port`, `Dock` | Where to go, and where boats are |
| `Courier`, `Delivery`, `CourierPlanner` | Courier tasks, and which pay best together |
| `RaceProgress`, `RaceSearch`, `RaceSpot` | A Barracuda Trial: what's next, and a line around what's in the way |
| `Boat`, `RepairKit` | The player's boats, and what mends them |
| `Refit` | Which upgrade is worth it now, all that can go on at once, and what a boat does for XP an hour |
| `Plans`, `Crewmate` | Where hidden plans are, and who can be hired |
| `Waters`, `Place` | Water that takes the right part, and where wrecks and animals are |
| `Shoal`, `Bounty` | What to trawl for, and what to hunt |

**`core`**

| File | What it does |
|---|---|
| `Slot`, `Need`, `Supply` | A place, what it takes to get in, and some number of an item |
| `Lines` | Reads the tables that come with the plugin |

The `.txt` files in `src/main/resources/com/keida/naspsailing` are plain tables. Nothing in them is run. Where the data comes from is in the [third-party notices](../THIRD-PARTY-NOTICES.md).

## How it's checked

| Question | Test |
|---|---|
| Does it pick and follow the right thing? | `SailingTest` |
| Is the way there read right? | `TravelTest` |
| Does the right thing come out of the bank? | `PackingTest` |
| Does only one skill lead the way at a time? | `TurnsTest` |

Run them with `./gradlew build` on Java 17 to 23, and the guide's own check with `python3 scripts/test_code_guide.py`.
