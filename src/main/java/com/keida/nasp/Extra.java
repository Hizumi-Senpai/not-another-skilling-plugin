package com.keida.nasp;

/** What a run can cover. Trees are where the XP is, so only those start switched on. */
enum Extra
{
	TREES("Trees", "trees", "Left out of your runs"),
	/** Only means anything along with trees. */
	FRUIT("Pick the fruit", "pickFruit", "Lost when the tree is cleared"),
	/** The same, and only for who can plant those. */
	ROOTS("Dig up magic roots", "digRoots", "Chop magic trees yourself and keep the roots"),
	/** Only shown at the levels where it opens something. */
	PIE("Garden pie", "gardenPie", "Guild patches and contracts 3 levels early"),
	HERBS("Herb patches", "herbs", "Money, every 80 minutes"),
	BIRD_HOUSES("Bird houses", "birdHouses", "Hunter XP, every 50 minutes"),
	CONTRACTS("Farming contracts", "contracts", "Seed packs from the guild"),
	/** Has a trip of its own, and isn't a stop on a run. */
	HESPORI("Hespori", "hespori", "Farming boss, every 32 hours"),
	/** Only means anything along with one of the others. */
	SHORT_RUNS("Don't wait for trees", "shortRuns", "Go only when trees are ready");

	final String label;
	/** The setting it's saved as. */
	final String key;
	/** What it's for, shown while it's off. */
	final String pitch;

	/** Whether it brings stops of its own, and isn't just a choice about the others. */
	boolean hasStops()
	{
		return this != FRUIT && this != ROOTS && this != PIE && this != HESPORI && this != SHORT_RUNS;
	}

	Extra(String label, String key, String pitch)
	{
		this.label = label;
		this.key = key;
		this.pitch = pitch;
	}
}
