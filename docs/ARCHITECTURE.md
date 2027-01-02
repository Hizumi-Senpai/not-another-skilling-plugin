# How the code works

A guide for anyone reviewing or changing NASP-Construction (Not Another Skilling Plugin, for Construction). You don't need to know the project, only Java.

**In one sentence:** the plugin looks at your Construction level, house and items, works out what to build next, and shows it in a side panel and with outlines, signs and a line to follow.

## What it touches

| | |
|---|---|
| **Reads from the game** | Levels and XP, inventory, worn gear, the bank while it's open, the rune pouch, quests, the variables about the player's house and Mahogany Homes, and the objects and NPCs around you |
| **Reads from RuneLite** | Item names and cached Grand Exchange prices, and whether Shortest Path may use spells |
| **Saves** | Only its own settings, group `naspconstruction`, through RuneLite: your settings, and per account what's in your bank, what's in your house, your servant and your contract. RuneLite may sync these like any other setting. |
| **Takes over, once** | What the Construction part of Not Another Skilling Plugin had saved, from before it got a plugin of its own. The old settings are only read. |
| **Shows** | A side panel, overlays, the hint arrow, a tab in the bank through Bank Tags, and what's missing as the results of the Grand Exchange's search box |
| **Tells other plugins** | Shortest Path: where to draw the line, and which ways to use for it. Its saved settings aren't changed. NASP plugins for other skills: that this one leads the way or is done, so only one does at a time. |

What it does **not** do:

- It never clicks, types, moves or trades for you.
- It makes no network requests, sends no telemetry, and has no login.
- It reads no files except the tables that come with it, and writes none.
- It uses no reflection, no native code, no other programs, and no libraries besides what RuneLite has.
- It changes no other plugin's settings.
- It doesn't look at other players.

**Menus.** *Left-click the next step*, off by default, puts the next step first while you're being shown the way: the next stop on a teleport, *Bank* on a banker, the right amount in the bank, *Build* and *Remove* on the furniture you're training with, and *Talk-to* on your servant when you need planks. In building mode, a click that would search your larder or shelves does nothing, unless you are making tea. In our own bank tab, a click does nothing once there's enough. The next stop of a teleport with a menu inside its menu is repeated on top, like RuneLite's own swapper does. Nothing is taken out of the menu, holding shift gives the usual one, and the player still makes every click. All of it is in `TeleportClick`, and `NaspConstructionPlugin.onPostMenuSort` says when.

**One key.** With that same option on, and only while the game shows a furniture menu or a question with something outlined, `BuildKey` makes 1 pick what's outlined. The player presses the key; it only becomes another number.

**The bank.** To show its tab, `BankTab` switches the bank to *all tabs* on your own screen, because Bank Tags only looks in the tab that's showing. Nothing in the bank is moved.

[`scripts/test_code_guide.py`](../scripts/test_code_guide.py) searches the source for code that would break this list, on every push. It also fails when this guide names a file that is gone, or misses one that is new.

## Where to start reading

1. `NaspConstructionPlugin.onGameTick`: what happens every tick, in order.
2. `MakeGuide.onTick`: looks around the house, and what to do next.
3. `MakeGuide.refresh`: works out the plan, and what the page shows.
4. `TeleportClick`: everything that has to do with menus.

The game is read on the client thread, and the side panel is drawn on the Swing thread from a finished `MakeView`.

## Every file

All in `src/main/java/com/keida/naspconstruction`.

**Start here**

| File | What it does |
|---|---|
| `NaspConstructionPlugin` | Start, stop and game events |
| `ConstructionConfig`, `ItemStyle` | The settings |
| `MakeGuide`, `MakeView` | Buy, take out, go there and build it, and what to show about that |
| `Contracts` | Mahogany Homes: whose house to go to, what to fix there and what that takes |
| `Servant`, `Tea` | Who can fetch planks at home and how to ask, and how to make a cup of tea |
| `Helpers` | Whether Shortest Path is there |
| `Turns` | Takes turns with the NASP plugins for other skills |

**The way there and the bank**

| File | What it does |
|---|---|
| `WayFinder` | Asks Shortest Path for the quickest stop, and to draw the line |
| `Hop`, `NextClick` | One jump on the way, and what to click for it |
| `Teleport`, `Spells`, `QuetzalMap` | Which item is for which teleport, what the player can cast, and where a landing site is on the map |
| `Scenery` | Finds objects and NPCs nearby |
| `TeleportClick` | *Left-click the next step* |
| `BuildKey` | Makes 1 pick what's outlined in the furniture menu, or the answer that's outlined |
| `Packing`, `Stock`, `Banks` | What to take, what the player has, and which banks there are |
| `BankTab`, `BankLabels`, `BankClicks` | The bank tab with only what's needed, what it says there, and how many are on their way |

**On screen**

| File | What it does |
|---|---|
| `Pages`, `Page`, `MakePanel` | The side panel, how a page is drawn, and what's on it |
| `GoalPicker`, `ItemTile`, `SwitchRow`, `Ui`, `Format` | The parts it's made of |
| `GuideOverlay` | Outlines on what to click, and the game's arrow |
| `ItemOverlay`, `DestinationOverlay` | Outlines on items, and in the game's own windows |
| `NextStepBox`, `SignBox`, `Sign` | The box with the next step, and signs |

**`making`: how the skill works, without the game**

| File | What it does |
|---|---|
| `Craft`, `Recipe`, `MakePlan` | The skill, what to build and what goes in, and what to build up to the goal |
| `Room` | Rooms for the player's house, what adding one costs, and how to tell it's there |
| `Upgrade`, `Boost` | Pools and teleports for the player's house, what's left to build of them, and what lets the player build early |
| `RateMeter` | The XP an hour you really get |

**`core`**

| File | What it does |
|---|---|
| `Slot`, `Need`, `Supply` | A place, what it takes to get in, and some number of an item |
| `SpendStyle` | How much an XP may cost |
| `Lines` | Reads the tables that come with the plugin |

The `.txt` files in `src/main/resources/com/keida/naspconstruction` are plain tables. Nothing in them is run. Where the data comes from is in the [third-party notices](../THIRD-PARTY-NOTICES.md).

## How it's checked

| Question | Test |
|---|---|
| Does it know what to build, and what that takes? | `HouseTest` |
| Does the right thing come out of the bank? | `PackingTest` |
| Does only one skill lead the way at a time? | `TurnsTest` |

Run them with `./gradlew build` on Java 17 to 23, and the guide's own check with `python3 scripts/test_code_guide.py`.
