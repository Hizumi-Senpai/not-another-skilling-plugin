# Not Another Skilling Plugin

Yes, another one. This one answers three questions other farm run plugins mostly leave to you:

- **What should I do right now?** One sentence at the top of the panel: do a run, buy supplies, or which quest to do while everything grows.
- **What do I need to buy?** Saplings and gardener payments for the next few days, minus what you own, with Grand Exchange prices.
- **What's worth unlocking?** Each quest is ranked by how many days it takes off your road to 99. The plugin works that out by planning your whole road again with the quest done.

Farming is the first skill. The planner itself knows nothing about Farming, so other timed skills can be added as data.

## The panel

| Section | What it shows |
|---|---|
| Next step | The most useful thing to do now |
| Patches | Tree, fruit tree, hardwood, calquat, celastrus and redwood patches you can use, ready ones first. Click one to draw the way, or to go there next on a guided run. Right-click one to skip it. |
| Buy | What the next 1 to 14 days need. Ironmen get a gather list without prices. |
| Worth unlocking | Quests and levels, by days saved |
| Road to 99 | Finish date, cost, and when you switch to each tree |

It also outlines your run items in the bank and inventory, and shows a small box on screen when patches are ready.

## Guided runs

Press **Guide me round** when patches are ready. For each stop, the plugin:

1. Asks the [Shortest Path](https://runelite.net/plugin-hub/show/shortest-path) plugin which patch is quickest to reach, names the teleports to use, and has it draw the way.
2. Points the game's arrow at the patch and outlines it, with what to do written above: check health, clear, plant.
3. Outlines the gardener once you've planted, with what to pay.
4. Moves on by itself when the gardener is paid. **Next stop** skips ahead, and clicking a patch in the list goes there next.

Which teleports get used follows your own Shortest Path settings. Without Shortest Path, you still get the arrow, outlines and steps, in list order.

## Settings

Goal level, runs per day, how many days to shop for, and spending:

- **Fastest** always plants the best tree you can.
- **Balanced** skips trees that cost more than about 10 gp per extra XP.
- **Thrifty** skips trees that cost more than about 2 gp per extra XP.

## Good to know

- Patch timers come from RuneLite's own Time Tracking plugin, so leave that on. A patch shows "not seen yet" until you've been near it.
- Open your bank once, and the Farming Guild seed vault if you use it.
- Plans assume you pay the gardeners, so trees don't die.
- Unlocks only check your Farming level. Use Quest Helper for a quest's other requirements.
- It never clicks or types for you and makes no network requests of its own.

## Building

`./gradlew build` compiles and runs the tests. `./gradlew run` starts RuneLite with the plugin loaded.

Gradle here needs Java 17 to 23. If your default is newer, `scripts/play-test.sh` finds a suitable one in the usual places and starts a test RuneLite with an existing test profile.

## Adding a skill

Write a `SkillPack` (see `farming/FarmingPack.java`): the spots, what goes in them, and what unlocks more spots. The planner, buy list and unlock ranking work from that.
