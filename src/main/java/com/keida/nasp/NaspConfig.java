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

	@Range(min = 2, max = 99)
	@ConfigItem(keyName = "goalLevel", name = "Goal level", description = "The Farming level to plan for", position = 0)
	default int goalLevel()
	{
		return 99;
	}

	@Range(min = 1, max = 3)
	@ConfigItem(keyName = "runsPerDay", name = "Runs per day", description = "How many tree runs you do on a normal day", position = 1)
	default int runsPerDay()
	{
		return 1;
	}

	@ConfigItem(keyName = "spendStyle", name = "Spending",
		description = "Fastest always plants the best tree you can. Balanced and Thrifty skip trees that cost too much for the XP.", position = 2)
	default SpendStyle spendStyle()
	{
		return SpendStyle.FASTEST;
	}

	@Range(min = 1, max = 14)
	@ConfigItem(keyName = "buyDays", name = "Shop ahead (days)", description = "How many days of runs the buy list covers", position = 3)
	default int buyDays()
	{
		return 3;
	}

	@ConfigItem(keyName = "notifyReady", name = "Tell me when trees are ready",
		description = "Notify once when trees finish growing, not once per patch", position = 8)
	default Notification notifyReady()
	{
		return Notification.ON;
	}

	@ConfigItem(keyName = "herbs", name = "Herb patches", description = "Add herb patches to your runs", position = 14)
	default boolean herbs()
	{
		return false;
	}

	@ConfigItem(keyName = "birdHouses", name = "Bird houses", description = "Add the bird houses on Fossil Island to your runs", position = 15)
	default boolean birdHouses()
	{
		return false;
	}

	@ConfigItem(keyName = "contracts", name = "Farming contracts", description = "Plant, harvest and hand in Farming Guild contracts on your runs", position = 16)
	default boolean contracts()
	{
		return false;
	}

	@ConfigItem(keyName = "shortRuns", name = "Runs in between",
		description = "Start a run for just herbs, bird houses or a contract. When off, they wait for your next tree run.", position = 17)
	default boolean shortRuns()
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

	@ConfigItem(keyName = "sailCharting", name = "Sea charting", description = "Suggest sea charting", position = 102, section = SAILING)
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

	@ConfigItem(keyName = "sailSalvaging", name = "Shipwreck salvaging", description = "Suggest shipwreck salvaging, which is slower but easy going", position = 105, section = SAILING)
	default boolean sailSalvaging()
	{
		return false;
	}

	@ConfigItem(keyName = "sailAlert", name = "Charting alert", description = "Light up the screen and show a sign when you reach something to chart", position = 106, section = SAILING)
	default boolean sailAlert()
	{
		return true;
	}

	@ConfigItem(keyName = "page", name = "", description = "", hidden = true)
	default String page()
	{
		return "";
	}

	@Range(min = 5, max = 1440)
	@ConfigItem(keyName = "snoozeMinutes", name = "Snooze (minutes)",
		description = "How long Snooze puts off a run that started by itself", position = 13)
	default int snoozeMinutes()
	{
		return 30;
	}

	@ConfigItem(keyName = "openBankTab", name = "Open the run tab in the bank",
		description = "Switch the bank to just your run items when it's time to take them out. The button in the bank's title bar always works.",
		position = 9)
	default boolean openBankTab()
	{
		return true;
	}

	@ConfigItem(keyName = "highlightItems", name = "Outline run items",
		description = "Outline the saplings and payments for your next run in your bank and inventory", position = 4)
	default boolean highlightItems()
	{
		return true;
	}

	@ConfigItem(keyName = "drawPath", name = "Draw the way",
		description = "On a guided run, have the Shortest Path plugin draw the way to the next patch", position = 5)
	default boolean drawPath()
	{
		return true;
	}

	@ConfigItem(keyName = "packTeleports", name = "Pack teleports",
		description = "Add tabs and jewellery that land near your patches to the packing and shopping lists, and have Shortest Path use them", position = 10)
	default boolean packTeleports()
	{
		return true;
	}

	@ConfigItem(keyName = "stamina", name = "Stamina",
		description = "Which stamina potion to pack. How many depends on how far the run is on foot, your Agility and your weight.", position = 12)
	default Stamina stamina()
	{
		return Stamina.EXTENDED;
	}

	@ConfigItem(keyName = "minigameTeleports", name = "Allow minigame teleports",
		description = "Let Shortest Path use minigame teleports on a guided run", position = 11)
	default boolean minigameTeleports()
	{
		return false;
	}

	@ConfigItem(keyName = "highlightPatch", name = "Highlight the patch",
		description = "On a guided run, outline the patch and gardener and point the game's arrow at the patch", position = 6)
	default boolean highlightPatch()
	{
		return true;
	}

	@ConfigItem(keyName = "showBox", name = "Show the next step on screen",
		description = "A small box with what to do next when patches are ready", position = 7)
	default boolean showBox()
	{
		return true;
	}
}
