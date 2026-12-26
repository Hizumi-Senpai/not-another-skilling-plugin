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
| Road to 99 | Finish date, cost, and when you switch to each tree. Type over the 99, or use − and +, to aim for another level. |

Each growing tree shows how long it has left and what time it will be ready, and you get one notification when a batch finishes. The plugin also outlines your run items in the bank and inventory and shows a small box on screen when patches are ready.

## What it needs

- **Time Tracking**, which comes with RuneLite and is on unless you turned it off. It remembers your patches.
- **[Shortest Path](https://runelite.net/plugin-hub/show/shortest-path)** from the Plugin Hub, for guided runs. It draws the way and picks the quickest stop.

The side panel tells you if either one is missing or turned off.

## Guided runs

Press **Guide me round** when patches are ready. You only need to do that once: from then on, a message tells you when a farming run is ready, also right after you log in, and the plugin starts showing the way. The message and the side panel have two ways out:

- **Snooze** puts it off for 30 minutes, or however long you set.
- **Turn off** keeps it quiet until you press **Guide me round** again.

It waits for trees that finish within 20 minutes, and doesn't start on free worlds or in instances such as raids.

First it gets you packed:

1. **Check your bank.** It takes you to the quickest bank, or straight to the one at the Grand Exchange if you looked short last time.
2. **Buy what's missing** at the Grand Exchange, with a list that shrinks as items arrive. Ironmen skip this.
3. **Take it out.** Your bank switches to a tab with just the run's items, each marked with how many to take. Payments are taken as notes, which gardeners accept, so the whole list uses as few slots as possible. If it still won't fit, the run is split into trips with a bank stop in between. The spade button in the bank's title bar turns that tab on and off whenever patches are ready. Noted saplings don't count, since they can't be planted.

If you already carry everything, it goes straight to the patches. **Go anyway** skips the packing. Then, for each patch, the plugin:

1. Asks the [Shortest Path](https://runelite.net/plugin-hub/show/shortest-path) plugin which patch is quickest to reach, names the teleports to use, and has it draw the way.
2. Points the game's arrow at the patch and outlines it, with a sign above showing the picture and name of what to plant and what to do: check health, clear, plant. In your inventory, only the item to use is outlined.
3. Moves the arrow, outline and sign to the gardener once you've planted, with what to pay.
4. Moves on by itself when the gardener is paid, which it also notices from the payment leaving your inventory. **Next stop** skips ahead, and clicking a patch in the list goes there next.

Teleport tabs and jewellery that land near your patches are packed too: what you own first, then the closest one you can buy. During a run, Shortest Path is told to use what you carry and skip minigame teleports, since its own default leaves out anything that gets used up. Your saved Shortest Path settings aren't changed, and both parts can be turned off.

Stamina potions are on the list as well. The number of doses comes from the distance on foot, your Agility and your weight. Distances are estimates until a run has been measured. The settings choose between extended, regular or none.

When someone or something else takes you there, such as the Mountain Guide in Quetzacalli Gorge or a quetzal, they're outlined with a sign saying what to do. On the quetzal map, the landing site to pick is circled. If the plugin can't tell which icon it is, it only shows the name. Jewellery and spirit tree menus outline the destination to pick.

Without Shortest Path, you still get the arrow, outlines and steps, in list order.

Spades and rakes stored with the tool leprechaun count as packed, and so does a rake if you have weeds turned off.

## Add to your runs

Trees are the fastest XP, so they're always in. The switches in the side panel add more to the same runs:

- **Herb patches** plants the herb that makes the most at your level, going by Grand Exchange prices and eight herbs a patch. Compost comes along, or a bottomless bucket if you own one, unless the tool leprechaun has it.
- **Bird houses** resets the four on Fossil Island with the best house for your Hunter level. It packs ready-made houses and whichever suitable seed you own or is cheapest.
- **Farming contracts** plants what the guild asks for in the guild's patches, and sends you to Guildmaster Jane to hand it in or get a new one. A contract for a tree goes before the best tree there.
- **Runs in between** decides whether these can start a run on their own or wait for your next tree run.

What your account can't do yet is greyed out with the reason. None of this counts towards the road to your goal, which is worked out from trees alone.

## Sailing

Pick Sailing from the menu, set the level you need, and press **Show me the way**. It only suggests activities, never quests.

- **Sea charting** works through one sea at a time, starting with the one that gives the most for the least sailing.
- **Courier tasks** sends you to the best notice board, outlines the tasks to take together, then lists what to fetch and hand in at each port.
- **Barracuda Trials** takes over from level 30. The [Barracuda Trials Pathfinder](https://runelite.net/plugin-hub/show/barracuda-trials-pathfinder) plugin draws the racing line during a run.
- **Shipwreck salvaging** is slower but easy going, so it starts switched off.

If the next stop needs your boat, you're led to it first: to the dock it's at, or to a shipwright who can bring it over if it's lost or far away. If a charting spot takes a tool you don't have on you, such as a spyglass, you're led to a bank for it before that.

On the boat, it points out the helm, the sails when there's wind to catch, and when you're close enough to chart something or get off at a dock.

The guide remembers where you were. It carries on after a restart, and opening the page of another skill you've started swaps the path over while the first one waits.

Suggested rates are from the OSRS Wiki, except for couriers and for charting below level 22, which are estimates. Your own rate shows after about five minutes of training and is used for the hours to your goal. Farming runs don't start by themselves while you're being shown the way.

## Settings

Goal level, runs per day, how many days to shop for, and spending:

- **Fastest** always plants the best tree you can.
- **Balanced** skips trees that cost more than about 10 gp per extra XP.
- **Thrifty** skips trees that cost more than about 2 gp per extra XP.

## Good to know

- Patch timers come from RuneLite's own Time Tracking plugin, so leave that on. A patch shows "not seen yet" until you've been near it.
- Open your bank once, and the Farming Guild seed vault if you use it.
- Plans assume you pay the gardeners, so trees don't die. That's also why compost isn't on the list: a paid gardener already keeps the tree safe, and only celastrus gives more with compost.
- Unlocks only check your Farming level. Use Quest Helper for a quest's other requirements.
- It never clicks or types for you and makes no network requests of its own.

## Building

`./gradlew build` compiles and runs the tests. `./gradlew run` starts RuneLite with the plugin loaded.

Gradle here needs Java 17 to 23. If your default is newer, `scripts/play-test.sh` finds a suitable one in the usual places and starts a test RuneLite with an existing test profile.

`scripts/test-client.sh` does the same with every plugin project in `~/Projects` loaded into one client, and `scripts/test-client.sh --icon` points an existing desktop icon at it.

## Adding a skill

Write a `SkillPack` (see `farming/FarmingPack.java`): the spots, what goes in them, and what unlocks more spots. The planner, buy list and unlock ranking work from that.
