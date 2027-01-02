package com.keida.nasp;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.GardenPie;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import net.runelite.api.gameval.ItemID;

/** What the panel, box and highlights show about the run in progress. */
final class RunView
{
	private static final String RAKE = "Rake the weeds";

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
	/** What the tool leprechaun is needed for now, or null. Goes before anything else here. */
	final Errand errand;
	/** Who to buy plant cure from now, or null. */
	final String seller;
	/** Whether what goes in here has to come out of a bank first. */
	final boolean fetching;
	/** Whether there are weeds to rake here before anything can be planted. */
	final boolean weedy;
	/** What comes after this step at the same stop, in words. */
	final List<String> after;
	/** Whether Shortest Path answered. */
	final boolean pathFound;

	/**
	 * @param plant what goes in here, or null if nothing does
	 * @param care what looks after it: the gardener's payment, compost, or seeds for a bird house. Null if there's nothing.
	 *             For an old tree, it's the coins to have it cut down, or null to do that by hand
	 * @param travel the jumps still to make
	 * @param tool what the player has to get from the tool leprechaun first, or null
	 * @param first a closed herb sack to open first, or a pie to eat, or null
	 * @param fruit what's left to pick before the tree can go, or null
	 * @param errand what the tool leprechaun is needed for, or null
	 * @param seller who sells what cures this crop, or the seeds for it, or null if there's no need to buy anything
	 * @param fetching whether what goes in here is in the bank and not on the player
	 */
	RunView(RunGuide guide, Option plant, Supply care, List<Hop> travel, boolean pathFound, String tool, Supply first, String fruit, Errand errand, String seller, boolean fetching)
	{
		this.fetching = fetching;
		this.seller = seller;
		this.errand = first == null ? errand : null;
		this.plant = plant;
		this.tool = tool;
		this.first = first;
		this.fruit = fruit;
		stop = guide.getCurrent();
		number = guide.getStopNumber();
		total = guide.getTotal();
		step = guide.getStep();
		weedy = guide.isWeedy();
		packing = null;
		use = first != null ? first : errand != null ? errand.use : isCaring(step) ? care : plant == null ? null : plant.getPlant();
		slotsToClear = 0;
		trip = null;
		arrived = guide.hasArrived();
		todo = first != null ? firstThing() : errand != null ? errand.todo : fruit != null ? "Pick the fruit. " + fruit
			: seller != null ? "Buy " + (isBuyingSeeds() ? amount(use) : "a plant cure") + " from " + seller : fetching && tool == null ? "Get " + amount(use) + " from the bank first, or press Next stop" : tool == null ? planting(todo(step, use)) : "Get " + tool + " from the tool leprechaun first";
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
		errand = null;
		seller = null;
		fetching = false;
		weedy = false;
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

	/** Whether there's nothing new to show. */
	boolean isLike(RunView other)
	{
		return plant == other.plant && fetching == other.fetching && Objects.equals(seller, other.seller) && todo.equals(other.todo) && Objects.equals(getUseName(), other.getUseName());
	}

	private String firstThing()
	{
		boolean planting = step == RunGuide.Step.PLANT && arrived && plant != null;
		return !isPie() ? "Open your herb sack, then pick the herbs"
			: "Eat a garden pie, then " + (planting ? "plant the " + plant.getPlant().getName().toLowerCase(Locale.ENGLISH) : step == RunGuide.Step.TALK ? "talk to Guildmaster Jane for a harder contract" : "go in");
	}

	private boolean isPie()
	{
		return GardenPie.ITEMS.contains(first.getItemId());
	}

	private List<String> after(Option plant)
	{
		List<String> after = new ArrayList<>();
		if (plant != null && plant.getLevel() > 1 && step.ordinal() < RunGuide.Step.PLANT.ordinal() && step != RunGuide.Step.REVIVE && step != RunGuide.Step.CURE)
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
		return first != null ? isPie() ? "Eat a garden pie first" : "Open it, then pick" : errand != null ? errand.sign : seller != null ? isBuyingSeeds() ? "Buy " + amount(use) + " here" : "Buy a plant cure here" : fetching && tool == null ? "Get this from the bank" : tool != null ? "Get " + tool + " here"
			: step == RunGuide.Step.CURE && use != null ? use.getItemId() == ItemID.PLANT_CURE ? "Use it here" : "Prune it here"
			: step == RunGuide.Step.PLANT ? !arrived ? step.getLabel() : weedy ? RAKE : "Plant it here" : step != RunGuide.Step.CLEAR ? step.getLabel() : use == null ? isBush() ? "Pick it, then dig it up" : "Chop it, then dig up the stump" : "Pay to clear the old tree";
	}

	/** Whether to rake is only a question until the player gets there. */
	private String planting(String todo)
	{
		return step != RunGuide.Step.PLANT || !arrived ? todo : weedy ? RAKE : use == null ? "Plant it" : "Plant " + amount(use);
	}

	/** Whether the seeds for this patch come from the shop in the Farming Guild. */
	boolean isBuyingSeeds()
	{
		return seller != null && step == RunGuide.Step.PLANT;
	}

	/** What to buy from whoever is selling, or -1. */
	int getWanted()
	{
		return seller == null ? -1 : isBuyingSeeds() ? plant.getPlant().getItemId() : ItemID.PLANT_CURE;
	}

	/** Whether there's something to get for this patch first, from the bank or the seed vault. */
	boolean isAway()
	{
		return fetching || isInVault();
	}

	boolean isInVault()
	{
		return errand != null && errand.vault;
	}

	/** Whether it's off to the bank first, for what goes in here. */
	boolean isFetching()
	{
		return fetching && tool == null && first == null && errand == null && seller == null;
	}

	/** Whether to make room by dropping empty pots and the like. */
	boolean isDropping()
	{
		return errand != null && errand.kind == Errand.Kind.JUNK;
	}

	/** Whether the tool leprechaun is who to go to now. */
	boolean isAtLeprechaun()
	{
		return arrived && first == null && (tool != null || errand != null && errand.kind != Errand.Kind.DROP && !isDropping());
	}

	/** Whether what's been picked has to be used on him, as opposed to something to store or take out. */
	boolean isNoting()
	{
		return errand != null && errand.kind == Errand.Kind.NOTE;
	}

	/** Whether the gardener is next: to look after what's planted, or to clear the old tree. */
	boolean isPaying()
	{
		return packing == null && arrived && !fetching && tool == null && first == null && use != null && (step == RunGuide.Step.PAY || step == RunGuide.Step.CLEAR);
	}

	/** Whether it's time to use the item right now. */
	boolean isUsing()
	{
		return isNaming() && (first != null || errand != null || arrived && step != RunGuide.Step.CLEAR);
	}

	/** Whether the item itself has to be clicked for that. The gardener takes his pay himself, and a bird house goes up with a click on the spot. */
	boolean isClickingItem()
	{
		return isUsing() && !isPaying() && (first != null || errand != null || step != RunGuide.Step.RESET && step != RunGuide.Step.BUILD);
	}

	/** What to do with that item, in a word. */
	String getWord()
	{
		return first == null ? "Use" : isPie() ? "Eat" : "Open";
	}

	/** Whether this step takes an item. What goes in here after it would look like the name of what's growing here now. */
	boolean isNaming()
	{
		return use != null && (first != null || errand != null
			|| tool == null && (isCaring(step) || step == RunGuide.Step.PLANT && !weedy || step == RunGuide.Step.BUILD || step == RunGuide.Step.RESET));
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

	/** "3 x watermelon seed", "200 coins" or "a yew sapling". */
	static String amount(Supply use)
	{
		String name = use.getName().toLowerCase(Locale.ENGLISH);
		if (use.getItemId() == ItemID.COINS)
		{
			return use.getQuantity() + " " + name;
		}
		return use.isStacking() && use.getQuantity() > 1 ? use.getQuantity() + " x " + name : one(name);
	}

	/** Something with berries or spines on it, and no stump. */
	private boolean isBush()
	{
		return stop.getKind().equals(CropPack.BUSH) || stop.getKind().equals(CropPack.CACTUS);
	}

	private String todo(RunGuide.Step step, Supply use)
	{
		if (step == RunGuide.Step.CLEAR)
		{
			return use == null ? isBush() ? "Pick what's on it, then dig it up" : "Chop the old tree down, then dig up the stump" : "Pay the gardener " + use.getQuantity() + " coins to clear the old tree";
		}
		if (use == null)
		{
			return step.getLabel();
		}
		String name = use.getName().toLowerCase(Locale.ENGLISH);
		switch (step)
		{
			case PLANT:
				return step.getLabel() + " " + amount(use);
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
