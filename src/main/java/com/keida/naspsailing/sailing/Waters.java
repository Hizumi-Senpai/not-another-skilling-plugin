package com.keida.naspsailing.sailing;

import com.keida.naspsailing.sailing.Refit.Part;

/** Water that damages a boat without the right part. */
public enum Waters
{
	STORM('T', Part.SAILS, 1),
	FETID('F', Part.INOCULATION, 1),
	CRYSTAL('C', Part.KEEL, 4),
	KELP('K', Part.HELM, 4),
	ICE('N', Part.BRAZIER, 1);

	/** What it's called in our lists. */
	private final char letter;
	private final Part part;
	private final int tier;

	Waters(char letter, Part part, int tier)
	{
		this.letter = letter;
		this.part = part;
		this.tier = tier;
	}

	/** @param letter as in the lists, with - for any other water @param boat what the boat has in {@link Part} order, or null without one */
	public static boolean isSafe(char letter, int[] boat)
	{
		for (Waters water : values())
		{
			if (water.letter == letter)
			{
				return boat != null && boat[water.part.ordinal()] >= water.tier;
			}
		}
		return true;
	}
}
