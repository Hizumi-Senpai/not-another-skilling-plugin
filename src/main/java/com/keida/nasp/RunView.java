package com.keida.nasp;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.GardenPie;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.runelite.api.gameval.ItemID;

/** What the panel, box and highlights show about the run in progress. */
final class RunView
{
	final Slot stop;
	final int number;
	final int total;
	final RunGuide.Step step;
	/** The step in words, with what to plant or pay. */
	final String todo;
	/** What goes in here, or null if nothing does. */
	final Option plant;
	/** What to plant here, or what to pay the gardener with. Null while packing or if there's nothing to use. */
	final Supply use;
	/** Set while getting ready, before the first patch. */
	final Packing packing;
	/** Slots to clear before everything fits, while packing. */
	final int slotsToClear;
	/** "Trip 1 of 2", or null when it all fits in one. */
	final String trip;
	/** What's left of the way there, in words. */
	final List<String> travel;
	/** The jump to make next, or null when the rest is on foot. */
	final Hop next;
	final boolean arrived;
	/** A tool to get from the tool leprechaun before anything else, or null. */
	final String tool;
	/** Something to use before the step itself: a closed herb sack to open or a garden pie to eat. Or null. */
	final Supply first;
	/** What's left to pick on this tree, in words, or null if there's nothing or it can go. */
	final String fruit;
	/** Who to buy plant cure from now, or null. */
	final String seller;
	/** Whether there's no room left to pick anything. */
	final boolean full;
	/** What clearing the old tree costs if the player can't, or 0. */
	final int unpaid;
	/** What comes after this step at the same stop, in words. */
	final List<String> after;
	/** Whether Shortest Path answered. */
	final boolean pathFound;

	/**
	 * @param plant what goes in here, or null if nothing does
	 * @param care what looks after it: the gardener's payment, compost, or seeds for a bird house. Null if there's nothing.
	 *             For an old tree, it's the coins to have it cut down, or null to do that by hand
	 * @param travel the jumps still to make
	 */
	RunView(RunGuide guide, Option plant, Supply care, List<Hop> travel, boolean pathFound)
	{
		this(guide, plant, care, travel, pathFound, null, null, null);
	}

	RunView(RunGuide guide, Option plant, Supply care, List<Hop> travel, boolean pathFound, String tool, Supply first, String fruit)
	{
		this(guide, plant, care, travel, pathFound, tool, first, fruit, null, false, 0);
	}

	/**
	 * @param tool what the player has to get from the tool leprechaun first, or null
	 * @param first a closed herb sack to open first, or a pie to eat, or null
	 * @param fruit what's left to pick before the tree can go, or null
	 * @param seller who by the patch sells what cures this crop, or null if there's no need to buy it
	 * @param full whether there's no room left to pick anything
	 * @param unpaid what clearing the old tree costs, if the player can't pay for it and has no axe either, or 0
	 */
	RunView(RunGuide guide, Option plant, Supply care, List<Hop> travel, boolean pathFound, String tool, Supply first, String fruit, String seller, boolean full, int unpaid)
	{
		this.unpaid = unpaid;
		this.seller = seller;
		this.full = full && first == null;
		this.plant = plant;
		this.tool = tool;
		this.first = first;
		this.fruit = fruit;
		stop = guide.getCurrent();
		number = guide.getStopNumber();
		total = guide.getTotal();
		step = guide.getStep();
		packing = null;
		use = first != null ? first : isCaring(step) ? care : plant == null ? null : plant.getPlant();
		slotsToClear = 0;
		trip = null;
		arrived = guide.hasArrived();
		todo = first != null ? firstThing()
			: this.full ? "No room left. Use what you picked on the tool leprechaun to note it, or drop something"
			: fruit != null ? "Pick the fruit. " + fruit
			: seller != null ? "Buy a plant cure from " + seller
			: unpaid > 0 ? "Get " + unpaid + " coins from a bank to clear the old tree, or press Next stop"
			: tool == null ? todo(step, use) : "Get " + tool + " from the tool leprechaun first";
		after = after(plant);
		this.travel = travel.stream().map(Hop::getText).collect(Collectors.toList());
		next = travel.isEmpty() ? null : travel.get(0);
		this.pathFound = pathFound;
	}

	/** Getting ready, at or on the way to a bank. */
	RunView(Slot bank, Packing packing, int slotsToClear, String trip, boolean arrived, List<Hop> travel, boolean pathFound)
	{
		plant = null;
		tool = null;
		first = null;
		fruit = null;
		seller = null;
		full = false;
		unpaid = 0;
		stop = bank;
		number = 0;
		total = 0;
		step = RunGuide.Step.LOOK;
		this.packing = packing;
		after = List.of();
		use = null;
		this.slotsToClear = slotsToClear;
		this.trip = trip;
		this.arrived = arrived;
		todo = packing.getTodoText();
		this.travel = travel.stream().map(Hop::getText).collect(Collectors.toList());
		next = travel.isEmpty() ? null : travel.get(0);
		this.pathFound = pathFound;
	}

	private String firstThing()
	{
		boolean planting = step == RunGuide.Step.PLANT && arrived && plant != null;
		return !isPie() ? "Open your herb sack, then pick the herbs"
			: "Eat a garden pie, then " + (planting ? "plant the " + plant.getPlant().getName().toLowerCase(Locale.ENGLISH) : "go in");
	}

	private boolean isPie()
	{
		return GardenPie.ITEMS.contains(first.getItemId());
	}

	private List<String> after(Option plant)
	{
		List<String> after = new ArrayList<>();
		if (plant != null && plant.getLevel() > 1 && step.ordinal() < RunGuide.Step.PLANT.ordinal() && step != RunGuide.Step.CURE)
		{
			after.add("Plant the " + plant.getPlant().getName().toLowerCase(Locale.ENGLISH));
			if (plant.getPayment() != null)
			{
				after.add("Pay the gardener");
			}
		}
		return after;
	}

	/** The item to use by name, with how many if it's more than one. */
	String getUseName()
	{
		return use == null ? null : use.getQuantity() == 1 ? use.getName() : use.getQuantity() + " x " + use.getName();
	}

	/** What the sign says: the step in a few words. */
	String getSign()
	{
		return first != null ? isPie() ? "Eat a garden pie first" : "Open it, then pick"
			: full ? "Use what you picked on him"
			: seller != null ? "Buy a plant cure here"
			: tool != null ? "Get " + tool + " here"
			: unpaid > 0 ? "Needs " + unpaid + " coins"
			: step == RunGuide.Step.CURE && use != null ? use.getItemId() == ItemID.PLANT_CURE ? "Use it here" : "Prune it here"
			: step != RunGuide.Step.CLEAR ? step.getLabel() : use == null ? "Chop it, then dig up the stump" : "Pay to clear the old tree";
	}

	/** Whether it's time to use the item right now. */
	boolean isUsing()
	{
		return isNaming() && (first != null || arrived && step != RunGuide.Step.CLEAR);
	}

	/** Whether this step takes an item. What goes in here after it would look like the name of what's growing here now. */
	boolean isNaming()
	{
		return use != null && (first != null
			|| tool == null && (isCaring(step) || step == RunGuide.Step.PLANT || step == RunGuide.Step.BUILD || step == RunGuide.Step.RESET));
	}

	private static boolean isCaring(RunGuide.Step step)
	{
		return step == RunGuide.Step.PAY || step == RunGuide.Step.COMPOST || step == RunGuide.Step.FEED || step == RunGuide.Step.CLEAR || step == RunGuide.Step.CURE;
	}

	/** "a willow sapling" or "an oak sapling". */
	private static String one(String name)
	{
		return ("aeiou".indexOf(name.charAt(0)) < 0 ? "a " : "an ") + name;
	}

	private static String todo(RunGuide.Step step, Supply use)
	{
		if (step == RunGuide.Step.CLEAR)
		{
			return use == null ? "Chop the old tree down, then dig up the stump" : "Right-click the gardener and pay " + use.getQuantity() + " coins to clear the old tree";
		}
		if (use == null)
		{
			return step.getLabel();
		}
		String name = use.getName().toLowerCase(Locale.ENGLISH);
		switch (step)
		{
			case PLANT:
				return step.getLabel() + (use.isStacking() && use.getQuantity() > 1 ? " " + use.getQuantity() + " x " + name : " " + one(name));
			case PAY:
				return step.getLabel() + " " + use.getQuantity() + " x " + use.getName();
			case CURE:
				return use.getItemId() == ItemID.PLANT_CURE ? "Use the plant cure on it" : "Prune it with your secateurs";
			case FEED:
				return "Add " + use.getQuantity() + " x " + name;
			case BUILD:
				return "Build " + one(name) + " here";
			case RESET:
				return step.getLabel() + ", with " + one(name) + " on you";
			default:
				return step.getLabel();
		}
	}
}
