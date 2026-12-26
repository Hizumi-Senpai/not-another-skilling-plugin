package com.keida.nasp;

import com.keida.nasp.core.BuyList;
import com.keida.nasp.core.Option;
import com.keida.nasp.core.Plan;
import com.keida.nasp.core.RankedUnlock;
import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.PatchReading;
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
	/** Grand Exchange prices the plan used, by item. */
	Map<Integer, Long> prices;
	/** What the plan would put in each patch right now, by slot key. */
	Map<String, Option> planting;

	Plan plan;
	BuyList now;
	BuyList buy;
	List<RankedUnlock> unlocks;

	/** Items to outline in the bank and inventory: what the next run plants and pays with. */
	Set<Integer> runItems;
}
