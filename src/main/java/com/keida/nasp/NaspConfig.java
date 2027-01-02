package com.keida.nasp;

import com.keida.nasp.core.SpendStyle;
import com.keida.nasp.farming.Stamina;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;

@ConfigGroup(NaspConfig.GROUP)
public interface NaspConfig extends Config
{
	String GROUP = "notanotherskillingplugin";

	@ConfigSection(name = "Farming", description = "What a farming run covers and what it may cost", position = 0)
	String FARMING = "farming";

	@Range(min = 2, max = 99)
	@ConfigItem(keyName = "goalLevel", name = "Goal level", description = "The Farming level to plan for", position = 1, section = FARMING)
	default int goalLevel()
	{
		return 99;
	}

	@Range(min = 1, max = 3)
	@ConfigItem(keyName = "runsPerDay", name = "Runs per day", description = "How many tree runs you do on a normal day", position = 2, section = FARMING)
	default int runsPerDay()
	{
		return 1;
	}

	@ConfigItem(keyName = "spendStyle", name = "Spending",
		description = "Fastest always plants the best tree you can. Balanced and Thrifty skip trees that cost too much for the XP.", position = 3, section = FARMING)
	default SpendStyle spendStyle()
	{
		return SpendStyle.FASTEST;
	}

	@Range(min = 1, max = 14)
	@ConfigItem(keyName = "buyDays", name = "Shop ahead (days)", description = "How many days of runs the buy list covers", position = 4, section = FARMING)
	default int buyDays()
	{
		return 3;
	}

	@ConfigItem(keyName = "trees", name = "Trees", description = "Have trees on your runs. Turn this off for just herbs, bird houses or contracts.", position = 5, section = FARMING)
	default boolean trees()
	{
		return true;
	}

	@ConfigItem(keyName = "pickFruit", name = "Pick the fruit", description = "Pick what's on a fruit tree or calquat before it's cleared. Without coins for the gardener you always have to.", position = 6, section = FARMING)
	default boolean pickFruit()
	{
		return false;
	}

	@ConfigItem(keyName = "digRoots", name = "Dig up magic roots", description = "Chop magic trees down yourself and dig up the roots, in place of paying the gardener. You get 1 to 4 roots a tree, more at a higher Farming level. Takes an axe and 75 Woodcutting. The logs take up room.", position = 7, section = FARMING)
	default boolean digRoots()
	{
		return false;
	}

	@ConfigItem(keyName = "gardenPie", name = "Garden pie", description = "Three levels early at the Farming Guild: bring a pie to get into the 65 and 85 areas, to plant a celastrus, and to be given a harder contract", position = 8, section = FARMING)
	default boolean gardenPie()
	{
		return false;
	}

	@ConfigItem(keyName = "herbs", name = "Herb patches", description = "Add herb patches to your runs", position = 9, section = FARMING)
	default boolean herbs()
	{
		return false;
	}

	@ConfigItem(keyName = "birdHouses", name = "Bird houses", description = "Add the bird houses on Fossil Island to your runs", position = 10, section = FARMING)
	default boolean birdHouses()
	{
		return false;
	}

	@ConfigItem(keyName = "contracts", name = "Farming contracts", description = "Plant, harvest and hand in Farming Guild contracts on your runs", position = 11, section = FARMING)
	default boolean contracts()
	{
		return false;
	}

	@ConfigItem(keyName = "hespori", name = "Hespori", description = "Keep an eye on the farming boss: when it's ready to fight, and what to bring. It's a trip of its own, and never part of a run.", position = 12, section = FARMING)
	default boolean hespori()
	{
		return false;
	}

	@ConfigItem(keyName = "shortRuns", name = "Don't wait for trees",
		description = "On: when only herbs, bird houses or a contract are ready, you get a run for just those. Off: they wait and join your next tree run.", position = 13, section = FARMING)
	default boolean shortRuns()
	{
		return true;
	}

	@ConfigItem(keyName = "stamina", name = "Stamina",
		description = "Which stamina potion to pack. How many depends on how far the run is on foot, your Agility and your weight. Once a run has taken you past the pool in your house, that's used instead if you can get home by spell or cape: you're sent there for a drink, but only when that's quicker than walking.", position = 14, section = FARMING)
	default Stamina stamina()
	{
		return Stamina.EXTENDED;
	}

	@ConfigItem(keyName = "notifyReady", name = "Tell me when trees are ready",
		description = "Notify once when trees finish growing, not once per patch", position = 15, section = FARMING)
	default Notification notifyReady()
	{
		return Notification.ON;
	}

	@Range(min = 5, max = 1440)
	@ConfigItem(keyName = "snoozeMinutes", name = "Snooze (minutes)",
		description = "How long Snooze waits before it asks about a farming run again", position = 16, section = FARMING)
	default int snoozeMinutes()
	{
		return 30;
	}

	@ConfigItem(keyName = "saveCrops", name = "Save dead crops",
		description = "On the Arceuus spellbook at 78 Magic: pack your rune pouch, help you get the runes for Resurrect Crops into it, and tell you when to cast it. Only for crops worth more than the runes.", position = 17, section = FARMING)
	default boolean saveCrops()
	{
		return true;
	}

	@ConfigSection(name = "Sailing", description = "What to train Sailing with", position = 100)
	String SAILING = "sailing";

	@Range(min = 2, max = 99)
	@ConfigItem(keyName = "sailingGoal", name = "Goal level", description = "The Sailing level to plan for", position = 101, section = SAILING)
	default int sailingGoal()
	{
		return 30;
	}

	@ConfigItem(keyName = "sailCharting", name = "Sea charting", description = "Suggest sea charting, and mark spots you can chart as you sail past", position = 102, section = SAILING)
	default boolean sailCharting()
	{
		return true;
	}

	@ConfigItem(keyName = "sailCouriers", name = "Courier tasks", description = "Suggest courier tasks", position = 103, section = SAILING)
	default boolean sailCouriers()
	{
		return true;
	}

	@ConfigItem(keyName = "sailTrials", name = "Barracuda Trials", description = "Suggest the Barracuda Trials", position = 104, section = SAILING)
	default boolean sailTrials()
	{
		return true;
	}

	@ConfigItem(keyName = "sailSalvaging", name = "Shipwreck salvaging", description = "Suggest shipwreck salvaging, which is slower but easy going, and mark the wrecks you can salvage", position = 105, section = SAILING)
	default boolean sailSalvaging()
	{
		return false;
	}

	@ConfigItem(keyName = "sailTrawling", name = "Deep sea trawling", description = "Suggest deep sea trawling, take you to the shoals, and say what to do with your net. Needs a trawling net and 69 Fishing.", position = 106, section = SAILING)
	default boolean sailTrawling()
	{
		return false;
	}

	@ConfigItem(keyName = "sailBounties", name = "Bounty tasks", description = "Take you hunting for bounties you have taken from a notice board, outline the best one on the board, and mark the animals. Needs a cannon.", position = 107, section = SAILING)
	default boolean sailBounties()
	{
		return false;
	}

	@ConfigItem(keyName = "sailAlert", name = "Charting alert", description = "Light up the screen and show a sign when you reach something to chart", position = 108, section = SAILING)
	default boolean sailAlert()
	{
		return true;
	}

	@ConfigItem(keyName = "sailBoost", name = "Speed boost timer", description = "Count down the burst of speed after you trim the sails", position = 109, section = SAILING)
	default boolean sailBoost()
	{
		return true;
	}

	@ConfigItem(keyName = "sailRapids", name = "Mark rapids and lightning", description = "Show where rapids are: red if they would damage your boat, green if your helm can take them. Storm clouds turn red when they're about to strike.", position = 110, section = SAILING)
	default boolean sailRapids()
	{
		return true;
	}

	@ConfigItem(keyName = "sailHealth", name = "Boat health warning", description = "Warn you when your boat is down to half its health, and point out your repair kits", position = 111, section = SAILING)
	default boolean sailHealth()
	{
		return true;
	}

	@ConfigItem(keyName = "sailTrialMarks", name = "Trial line and crates", description = "In the Barracuda Trials, draw the line to sail and mark the crates, the rum, and the rocks that need a toad", position = 112, section = SAILING)
	default boolean sailTrialMarks()
	{
		return true;
	}

	@ConfigItem(keyName = "sailFast", name = "Cut corners in trials", description = "Draw the shortest line, right along the rocks. Off gives you a wider line that's easier to sail.", position = 113, section = SAILING)
	default boolean sailFast()
	{
		return false;
	}

	@ConfigItem(keyName = "sailRocks", name = "Outline rocks in trials", description = "Outline the rocks and other things to stay clear of in the Barracuda Trials", position = 114, section = SAILING)
	default boolean sailRocks()
	{
		return false;
	}

	@ConfigItem(keyName = "sailCargo", name = "Cargo count", description = "Show how full your cargo hold is. Open it once for the count to start.", position = 115, section = SAILING)
	default boolean sailCargo()
	{
		return true;
	}

	@ConfigItem(keyName = "sailFinds", name = "Finds at sea", description = "Say when there's a castaway, giant clam, lost crate, clue or something else to grab near your boat, when your crystal extractor has a mote, and when the cargo hold is full", position = 116, section = SAILING)
	default boolean sailFinds()
	{
		return true;
	}

	@ConfigItem(keyName = "sailMap", name = "Boats and charting on the map", description = "Show your boats on the world map, and what's left to chart while you're being shown the way", position = 117, section = SAILING)
	default boolean sailMap()
	{
		return true;
	}

	@ConfigItem(keyName = "sailClicks", name = "Easier clicks aboard",
		description = "Puts the cargo hold on top when you're not steering, keeps the sails out of the way until you are, and in a trial keeps everything on deck you don't need out of the way, so you can't let go of the helm by accident. Hold shift for the usual click.",
		position = 118, section = SAILING)
	default boolean sailClicks()
	{
		return false;
	}

	@ConfigItem(keyName = "sailQuiet", name = "Quiet crews", description = "Hides what crewmates say above their heads, on your boat and others", position = 119, section = SAILING)
	default boolean sailQuiet()
	{
		return false;
	}

	@ConfigItem(keyName = "sailCourse", name = "Show where you're heading", description = "Mark the tile your boat is really on, and draw a line to where it will be in five ticks", position = 120, section = SAILING)
	default boolean sailCourse()
	{
		return false;
	}

	@ConfigSection(name = "Showing the way", description = "For every skill", position = 200)
	String GUIDE = "guide";

	@ConfigItem(keyName = "drawPath", name = "Draw the way",
		description = "Have the Shortest Path plugin draw the way to the next stop", position = 201, section = GUIDE)
	default boolean drawPath()
	{
		return true;
	}

	@ConfigItem(keyName = "highlightPatch", name = "Outline where to go",
		description = "Outline patches, docks, helms, caves and whatever else to click next, and point the game's arrow at it", position = 202, section = GUIDE)
	default boolean highlightPatch()
	{
		return true;
	}

	@ConfigItem(keyName = "showBox", name = "Show the next step on screen",
		description = "A small box with what to do next", position = 203, section = GUIDE)
	default boolean showBox()
	{
		return true;
	}

	@ConfigItem(keyName = "highlightItems", name = "Point out items",
		description = "Show what to take or use in your bank and inventory while you're being shown the way", position = 204, section = GUIDE)
	default boolean highlightItems()
	{
		return true;
	}

	@ConfigItem(keyName = "itemStyle", name = "How to point them out",
		description = "An outline, a word like Use, Drop or Wear, or both", position = 205, section = GUIDE)
	default ItemStyle itemStyle()
	{
		return ItemStyle.BOTH;
	}

	@ConfigItem(keyName = "openBankTab", name = "Open the item tab in the bank",
		description = "Switch the bank to just what you need when it's time to take it out. The button in the bank's title bar always works.",
		position = 206, section = GUIDE)
	default boolean openBankTab()
	{
		return true;
	}

	@ConfigItem(keyName = "packTeleports", name = "Use tabs and jewellery",
		description = "Add teleports that land near your patches to the packing and shopping lists, and have Shortest Path use what you carry. With the runes in your rune pouch, spells take the place of tabs.", position = 207, section = GUIDE)
	default boolean packTeleports()
	{
		return true;
	}

	@ConfigItem(keyName = "leftClickTeleports", name = "Left-click the next step",
		description = "While you're being shown the way, a left click opens the bank or the Exchange, takes out the right amount, uses the teleport to the next stop, travels with whoever has the boat, pays the gardener, resets bird houses, gets the next contract, dials fairy rings, uses what you picked when it's time to have it noted, builds and removes the furniture you're training with (and 1 on your keyboard picks it in the furniture menu), talks to your servant when you need planks, works your boat and its crates while you sail, and drops empty pots, buckets, vials, pie dishes and weeds. Hold shift for the usual click.",
		position = 208, section = GUIDE)
	default boolean leftClickTeleports()
	{
		return false;
	}

	@ConfigItem(keyName = "minigameTeleports", name = "Allow minigame teleports",
		description = "Let Shortest Path use minigame teleports", position = 209, section = GUIDE)
	default boolean minigameTeleports()
	{
		return false;
	}

	@ConfigItem(keyName = "page", name = "", description = "", hidden = true)
	default String page()
	{
		return "";
	}
}
