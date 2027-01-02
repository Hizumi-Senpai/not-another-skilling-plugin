# How the code works

A guide for anyone reviewing or changing Not Another Skilling Plugin. You don't need to know the project, only Java.

**In one sentence:** the plugin looks at your levels, items and farming patches, works out what to do next, and shows it in a side panel and with outlines, signs and a line to follow.

## What it touches

| | |
|---|---|
| **Reads from the game** | Levels and XP, inventory, worn gear, bank and seed vault while they're open, quests, a few diary and contract variables, and the boats, objects and NPCs around you |
| **Reads from RuneLite** | Item names and cached Grand Exchange prices, what Time Tracking saved about your patches, and which house teleports are ticked in Shortest Path |
| **Saves** | Only its own settings, group `notanotherskillingplugin`, through RuneLite: your settings, and per account what's in your bank and seed vault, the run in progress, what you chose to plant or skip, and what it learned about distances and XP rates. RuneLite may sync these like any other setting. |
| **Shows** | A side panel, overlays, marks on the world map, the hint arrow, a tab in the bank through Bank Tags, notifications, and one chat line after a run that only you see |
| **Tells other plugins** | Shortest Path: where to draw the line, and which teleports to use while a run lasts, with the spirit tree and jewellery box in the player's house. Its saved settings aren't changed. |

What it does **not** do:

- It never clicks, types, moves or trades for you.
- It changes one key, and only with *Left-click the next step* on: in the furniture menu, a 1 you press goes in as the number of what's outlined. One press stays one press.
- It makes no network requests, sends no telemetry, and has no login.
- It reads no files except the tables that come with it, and writes none.
- It uses no reflection, no native code, no other programs, and no libraries besides what RuneLite has.
- It changes no other plugin's settings.
- It doesn't look at other players.

**Menus.** Two options change their order: *Left-click the next step*, which is off by default, in `TeleportClick`, and one for on board a boat, in `DeckClicks`. In the bank's run tab, a left click does nothing on what's already packed, and the same goes for ultracompost in the tool leprechaun's window when the player has enough. Nothing is taken out of a menu, holding shift gives the usual one, and the player still makes every click. `NaspPlugin.onPostMenuSort` is where it all comes together.

**The Grand Exchange.** While something for a run or a skill is missing, `NaspPlugin.onGrandExchangeSearched` answers the search box with those items, if what's typed is how one starts. It doesn't type, pick or buy anything.

**The bank.** To show its tab, `BankTab` switches the bank to *all tabs* on your own screen, because Bank Tags only looks in the tab that's showing. Nothing in the bank is moved.

[`scripts/test_code_guide.py`](../scripts/test_code_guide.py) searches the source for code that would break this list, on every push. It also fails when this guide names a file that is gone, or misses one that is new.

## From game to screen

```mermaid
flowchart TD
    A["Game events<br>NaspPlugin"] --> B{"Did anything change?"}
    B -- yes --> C["Copy levels, items, prices and patches<br>NaspPlugin.replan"]
    C --> D["Work out the plan, in the background<br>Planner, Extras, Advisor"]
    D --> E["View"]
    E --> F["Side panel<br>NaspPanel"]
    G["Every game tick<br>NaspPlugin.onGameTick"] --> H{"On a run?"}
    H -- yes --> I["What to do at this stop<br>RunGuide, Errand, Packing"]
    I --> J["RunView"]
    J --> F
    J --> K["Overlays and bank tab"]
    I --> L["Way to the next stop<br>WayFinder, Shortest Path"]
    L --> K
```

Each kind of work has its own thread:

| Thread | Does |
|---|---|
| Client thread | Reads the game and follows the run |
| Background | Works out plans, on RuneLite's own executor. It gets copies, never the client. |
| Swing thread | Draws the side panel, from a finished `View` or `SailingView` |

## Where to start reading

1. `NaspPlugin.onGameTick`: what happens every tick, in order.
2. `NaspPlugin.replan`: what goes into a plan, and where it comes back.
3. `NaspPlugin.followRun`: a farming run, one stop at a time. `RunGuide.update` decides what there is to do at a patch.
4. `SailingGuide.onTick`: the same for Sailing.
5. `TeleportClick`: everything that has to do with menus.

`NaspPlugin` is long because it's the one place that ties the game, the plan and the run together. The rules themselves are in the smaller files below, and most of those don't need the game to be tested.

## Every file

All in `src/main/java/com/keida/nasp`.

**Start here**

| File | What it does |
|---|---|
| `NaspPlugin` | Start, stop and game events. Plans, and follows the run. |
| `NaspConfig`, `ItemStyle` | The settings |
| `Errands` | Getting an upgrade for the boat, its hidden plans or a crewmate, step by step |
| `Helpers` | Whether Shortest Path and Time Tracking are there |

**A farming run**

| File | What it does |
|---|---|
| `RunGuide` | Which patches are left, and what to do at this one |
| `RunView` | What everything on screen shows about the run |
| `SavedRun` | The run as it was left, for after a restart |
| `AutoRun`, `ReadyWatch` | When to ask about a run, and when to say that trees are ready |
| `Extra`, `Extras` | Herbs, bird houses and contracts next to the trees |
| `Packing`, `Stock`, `Banks` | What to take, what the player has, and which bank to go to |
| `Errand`, `Visit` | What the tool leprechaun is needed for, and what to click there |
| `Wardrobe`, `PouchGuide` | What to put on at the bank, and runes for the rune pouch |
| `BankClicks` | Counts quick clicks in the bank and with the tool leprechaun, so nothing comes out twice |

**The way there**

| File | What it does |
|---|---|
| `WayFinder` | Asks Shortest Path for the quickest stop, and to draw the line |
| `Hop`, `NextClick` | One jump on the way, and what to click for it |
| `Mushtrees` | Which magic mushtrees on Fossil Island still have to be found |
| `QuetzalMap` | Where a landing site is on the quetzal map |
| `Scenery` | Finds objects and NPCs nearby |
| `PoolGuide` | A drink from the pool at home, in place of stamina potions |
| `TeleportClick` | *Left-click the next step* |

**Sailing**

| File | What it does |
|---|---|
| `SailingGuide`, `SailingView` | Picks what to do, leads the way, and hands over what to show |
| `Deck`, `Zone` | What to do on the boat right now, and the area to be in |
| `BoatHealth`, `SpeedBoost` | How the boat is holding up, and how long a boost lasts |
| `Cargo` | How full the cargo hold is |
| `ShoalOverlay`, `CourseOverlay` | What to do with a trawling net, and where the boat is heading |
| `CourierReader` | Reads the courier tasks and bounties from the game's tables |
| `RaceLine` | The line to sail in the Barracuda Trials |
| `Fittings`, `MapMarks` | What's built on each boat, and boats and things to chart on the world map |
| `DeckClicks` | Keeps things on a crowded boat out of each other's way in the menu, and what *Left-click the next step* does at sea |

**Skills that use things up**

Early versions of Herblore, Cooking, Construction and the like.

| File | What it does |
|---|---|
| `MakeGuide`, `MakeView` | Buy, take out, go there and make it, and what to show about that |
| `Contracts` | Mahogany Homes: whose house to go to, what to fix there and what that takes |
| `Servant`, `Tea` | Who can fetch planks at home and how to ask, and how to make a cup of tea |
| `MakePanel` | The page they all share |

**On screen**

| File | What it does |
|---|---|
| `Pages`, `Page` | The side panel, and what every page shares |
| `NaspPanel`, `SailingPanel` | The Farming and Sailing pages |
| `View`, `Advisor` | What the Farming page shows, and its one line of advice |
| `GoalPicker`, `ItemTile`, `SwitchRow`, `Ui`, `Pictures`, `Format` | The parts pages are made of |
| `GuideOverlay`, `RunItemOverlay`, `DestinationOverlay` | Outlines on the patch, on items and in windows |
| `BuildKey` | Makes 1 pick what's outlined in the furniture menu, or the answer that's outlined |
| `DropSign` | Says what to drop or when to drink stamina, and can be dragged anywhere |
| `NextStepBox`, `SignBox`, `RunPrompt`, `Sign` | The run box, messages with buttons, and signs |
| `BankTab`, `BankLabels` | The bank tab with only what the run needs |
| `SailingOverlay`, `BoardOverlay`, `YardOverlay`, `SeaOverlay`, `CrateLabels`, `SpotAlert`, `BoatHealthBox` | The same kind of help on the water |

**`core`: planning for any skill**

| File | What it does |
|---|---|
| `Planner`, `Plan` | Plays out a skill run by run, up to the goal |
| `SkillPack`, `PackWrapper` | What the planner has to know about a skill |
| `Slot`, `Option`, `Growing` | A place, what can go in it, and what's in it now |
| `Account`, `Need`, `Unlock`, `RankedUnlock` | The player, what something takes, and what's worth unlocking |
| `Supply`, `BuyList`, `Picks`, `SpendStyle` | Items, what to buy, and the player's own choices |
| `Lines` | Reads the tables that come with the plugin |

**`farming` and `hunter`**

| File | What it does |
|---|---|
| `FarmingPack`, `CropPack`, `BirdHouses`, `Hespori` | Levels, XP, times and places for trees, crops, bird houses and the boss |
| `PatchReader`, `PatchReading` | What Time Tracking saved about a patch, brought forward to now |
| `Teleport`, `Spells`, `House`, `Stamina`, `GardenPie` | What's worth packing |
| `Revival` | Bringing back what died with Resurrect Crops |

**`sailing`**

| File | What it does |
|---|---|
| `Method`, `Voyage`, `RateMeter` | Ways to train, the road to a goal, and the XP an hour you really get |
| `SeaQuest` | Quests that give Sailing XP |
| `Chart`, `Reach` | Things to chart, and how close the boat has to be |
| `Port`, `Dock` | Where to go, and where boats are |
| `Courier`, `Delivery`, `CourierPlanner` | Courier tasks, and which pay best together |
| `RaceProgress`, `RaceSearch`, `RaceSpot` | A Barracuda Trial: what's next, and a line around what's in the way |
| `Boat`, `RepairKit` | The player's boats, and what mends them |
| `Refit` | Which upgrade is worth it now, and what a boat does for XP an hour |
| `Plans`, `Crewmate` | Where hidden plans are, and who can be hired |
| `Waters`, `Place` | Water that takes the right part, and where wrecks and animals are |
| `Shoal`, `Bounty` | What to trawl for, and what to hunt |

**`making`**

| File | What it does |
|---|---|
| `Craft`, `Recipe`, `MakePlan` | The skills, what goes in and comes out, and what to make up to the goal |
| `Room` | Rooms for the player's house, what adding one costs, and how to tell it's there |
| `Upgrade`, `Boost` | Pools and teleports for the player's house, what's left to build of them, and what lets the player build early |

The `.txt` files in `src/main/resources/com/keida/nasp` are plain tables. Nothing in them is run. Where the data comes from is in the [third-party notices](../THIRD-PARTY-NOTICES.md).

## How it's checked

| Question | Test |
|---|---|
| Does the plan add up? | `PlannerTest`, `AdvisorTest`, `ExtrasTest` |
| Does a run go through its steps in order? | `RunGuideTest`, `AutoRunTest` |
| Is the right thing packed? | `PackingTest`, `TeleportTest`, `StaminaTest` |
| Are patches read right? | `PatchReaderTest` |
| Is the way there read right? | `TravelTest` |
| Does Sailing pick and follow the right thing? | `SailingTest` |
| Does it cope without the other plugins? | `HelpersTest` |

Run them with `./gradlew build` on Java 17 to 23, and the guide's own check with `python3 scripts/test_code_guide.py`.
