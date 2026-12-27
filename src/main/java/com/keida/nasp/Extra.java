package com.keida.nasp;

/** What a run can cover. Trees are where the XP is, so only those start switched on. */
enum Extra
{
	TREES("Trees", "trees", "Off: runs are for the rest"),
	HERBS("Herb patches", "herbs", "Money, every 80 minutes"),
	BIRD_HOUSES("Bird houses", "birdHouses", "Hunter XP, every 50 minutes"),
	CONTRACTS("Farming contracts", "contracts", "Seed packs from the guild"),
	/** Only means anything along with one of the others. */
	SHORT_RUNS("Runs in between", "shortRuns", "Off: they wait for a tree run");

	final String label;
	/** The setting it's saved as. */
	final String key;
	/** What it's for, shown while it's off. */
	final String pitch;

	Extra(String label, String key, String pitch)
	{
		this.label = label;
		this.key = key;
		this.pitch = pitch;
	}
}
