package com.keida.nasp;

import com.keida.nasp.core.BuyList;
import com.keida.nasp.core.Option;
import com.keida.nasp.core.Picks;
import com.keida.nasp.core.Plan;
import com.keida.nasp.core.RankedUnlock;
import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.PatchReading;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Everything the panel and overlays show, worked out once and handed over whole. */
final class View
{
	int level;
	int goalLevel;
	/** 0 to 1. */
	double progress;
	boolean ironman;
	boolean bankSeen;
	int buyDays;

	String headline;
	String detail;

	/** Open patches the player hasn't skipped, in pack order. */
	Map<Slot, PatchReading> patches;
	List<Slot> skipped;
	int due;
	/** The XP that what goes in the ground on this run gives once it has grown. */
	double worth;
	/** Grand Exchange prices the plan used, by item. */
	Map<Integer, Long> prices;
	/** What the plan would put in each patch right now, by slot key. */
	Map<String, Option> planting;

	/** What the player can choose to plant, for each kind of tree they have a patch for. */
	List<Picks.Choice> choices = List.of();

	Plan plan;
	BuyList now;
	BuyList buy;
	List<RankedUnlock> unlocks;

	/** The things besides trees: what's switched on, a line about each, and which ones the account can't do yet. */
	Set<Extra> on = Set.of();
	final Map<Extra, String> notes = new EnumMap<>(Extra.class);
	final Set<Extra> locked = EnumSet.noneOf(Extra.class);
	/** Stops that are there because of one of those. */
	final Set<Slot> extras = new HashSet<>();
	/** How the Hespori patch is doing, or null when it's switched off or locked. It's never one of the patches above. */
	PatchReading hespori;
	/** The patch the farming contract is for, or null. */
	Slot contract;

	/** Items to outline in the bank and inventory: what the next run plants and pays with. */
	Set<Integer> runItems;
}
