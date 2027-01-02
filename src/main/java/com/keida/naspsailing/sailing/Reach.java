package com.keida.naspsailing.sailing;

/**
 * How close the boat has to be to chart something. Nobody has written that down, so it starts with a careful guess and
 * learns from the clicks that worked and the ones that didn't.
 */
public final class Reach
{
	private static final int UNKNOWN = 99;
	private static final int LEAST = 1;
	/** Further than this isn't about reach any more. */
	private static final int MOST = 15;

	private final int guess;
	private int worked;
	private int failed = UNKNOWN;

	private Reach(int guess)
	{
		this.guess = guess;
	}

	/** @param saved from {@link #save}, or null */
	public static Reach of(String kind, String saved)
	{
		Reach reach = new Reach(kind.equals("GENERIC") ? 5 : kind.equals("SPYGLASS") || kind.equals("CURRENT") ? 1 : 2);
		String[] parts = saved == null ? new String[0] : saved.split(":");
		if (parts.length == 2)
		{
			try
			{
				reach.worked = Integer.parseInt(parts[0]);
				reach.failed = Integer.parseInt(parts[1]);
			}
			catch (NumberFormatException e)
			{
				// Damaged, so it's learned again.
			}
		}
		return reach;
	}

	public String save()
	{
		return worked + ":" + failed;
	}

	/** Charted something from this many tiles away. */
	public void worked(int tiles)
	{
		worked = Math.max(worked, Math.min(tiles, MOST));
		if (failed <= worked)
		{
			// That click must have failed for some other reason.
			failed = UNKNOWN;
		}
	}

	/** Clicked it from this many tiles away and nothing came of it. */
	public void failed(int tiles)
	{
		if (tiles > Math.max(worked, LEAST))
		{
			failed = Math.min(failed, tiles);
		}
	}

	/** Close enough, as far as we know. */
	public int getTiles()
	{
		return Math.max(worked, Math.min(guess, failed - 1));
	}
}
