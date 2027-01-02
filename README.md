# NASP-Farming

**N**ot **A**nother **S**killing **P**lugin. Yes, another one. This one is for Farming.

Pick a goal level, press **Start run**, and follow the line. It tells you what to buy, what to take out of the bank, where to go and what to plant.

## What it does

- **Plans your runs:** trees first, with herbs, bird houses, farming contracts and Hespori if you want them.
- **Packs for you:** a bank tab shows just what the run needs and how many to take. Too much for one inventory? It splits the run into trips.
- **Shows the way:** the quickest patch first, with the teleport, door or boat to click outlined.
- **Says what to do with an item:** a word on it in your inventory, like *Use*, *Drop* or *Wear*.
- **Helps at each patch:** what to plant, what it costs, who to pay, and what to do with a diseased or dead crop.
- **Tells you when it's time:** a message pops up when your patches are ready. Pick **Go now**, **Snooze** or **Turn off**.
- **Works towards your goal:** how long it will take, what it will cost, and which quests and levels save you the most time.

## Getting started

1. Get **[Shortest Path](https://runelite.net/plugin-hub/show/shortest-path)** from the Plugin Hub. It draws the line to follow.
2. Leave RuneLite's own **Time Tracking** plugin on. It remembers your patches.
3. Open your bank once, so it knows what you have.
4. Open NASP-Farming in the side panel, set your goal level and press **Start run**.

You only press that button once. After that, it asks you whenever a run is ready.

## On a run

1. **Bank:** buy what's missing, then take out everything in the tab. What you still need moves to the first spot, so you can keep clicking there. What you need as notes comes last.
2. **Patches:** follow the line to each one. A sign shows what to do, and the item to use is pointed out in your inventory.
3. **Gardener:** pay them, then on to the next patch.

Patches close to each other, like Falador and Taverley, are done together to save teleports. If you log out halfway, it goes on where you were.

## The side panel

| | |
|---|---|
| **What now?** | Start a run, buy supplies, or do a quest while everything grows |
| **What to buy?** | Saplings and payments for the next few days, minus what you own. Ironmen get a list of what to gather |
| **Worth unlocking** | Quests and levels, sorted by how many days they save |
| **Your patches** | Green is ready, and a bar means it's growing. Click one to go there next, or right-click to skip it |
| **What to plant** | Too expensive? Press **-** for a cheaper tree and **+** to go back up |
| **On your runs** | Switches for trees, herbs, bird houses, contracts, Hespori and magic roots. Only want herb runs? Turn the trees off |

Click a heading to open or close it.

## Options worth knowing

- **Left-click the next step** makes a left click do what's up next: use the right teleport, take out the right amount, pay the gardener. It's off until you turn it on. Hold shift for the usual click.
- **How to point them out** picks what you see on items: an outline, a word or both.
- **Your house:** your spirit tree and jewellery box are used on runs. Go into building mode once, so it can see what you have. For portals, tick them in Shortest Path's settings under **Player-Owned House**. Your pool can take the place of stamina potions.
- **Save dead crops:** if you're on the Arceuus spellbook with 78 Magic, it packs the runes for Resurrect Crops and tells you when to cast it. Only for crops worth more than the runes.
- **Dig up magic roots:** you chop your magic trees yourself and keep the roots, in place of paying the gardener. It's off until you turn it on.
- **Spells:** with the runes in your rune pouch, you cast teleports on the standard spellbook and the tabs stay in the bank.
- **Garden pie** gets you into the next part of the Farming Guild three levels early.
- **Hespori** gets a trip of its own, since it takes combat gear.

## Good to know

- A patch says "not seen yet" until you've been near it.
- Plans assume you pay the gardeners, so your trees don't die.
- Quests are only checked for their Farming level. Use Quest Helper for the rest.
- **The seed vault counts.** At the Farming Guild, seeds and saplings in there are pointed out.
- **Looking for Sailing?** That's a plugin of its own now: **[NASP-Sailing](https://runelite.net/plugin-hub/show/nasp-sailing)**. With both on, only one leads the way at a time.
- It never clicks or types for you, and makes no network requests of its own.

## How the code works

For reviewers, and anyone curious.

| | |
|---|---|
| **Reads** | Levels, XP, quests, inventory, worn gear, the bank and seed vault while they're open, and what Time Tracking knows about your patches |
| **Saves** | Its own settings, your bank and seed vault contents, whether your house has a pool, a spirit tree or a jewellery box, and the run in progress, through RuneLite |
| **Never** | Clicks, types, moves or trades for you, or changes another plugin's settings |
| **Doesn't use** | Network requests, telemetry, files, reflection, native code or extra libraries |

- **Start here:** [`NaspPlugin.onGameTick`](src/main/java/com/keida/nasp/NaspPlugin.java) is what happens every tick, in order.
- **Menus:** only [`TeleportClick`](src/main/java/com/keida/nasp/TeleportClick.java) changes them, for one option that's off by default.
- **Full guide:** [How the code works](docs/ARCHITECTURE.md) has a diagram, every file in one line, and what is tested.
- **Checked on every push:** a script searches the source for anything that would break the table above.

## Building

`./gradlew build` compiles and runs the tests, and `./gradlew run` starts RuneLite with the plugin loaded. Gradle needs Java 17 to 23 here. If yours is newer, `scripts/play-test.sh` finds a suitable one. `scripts/test-client.sh --share` lets that test client use your normal plugins and settings, with one set of farming times for both, and `--unshare` undoes it.

Data and ideas from other projects are credited in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).
