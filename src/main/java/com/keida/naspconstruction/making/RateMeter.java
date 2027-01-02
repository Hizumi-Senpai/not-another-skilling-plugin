package com.keida.naspconstruction.making;

/** Measures XP an hour while the player is at it. Long breaks don't count. */
public final class RateMeter
{
	/** Longest gap between XP that still counts as training: a long delivery takes a few minutes. */
	private static final int LONGEST_GAP = 8 * 60;
	/** Seconds of training before the number means anything. */
	private static final int ENOUGH = 5 * 60;
	/** Older training counts for less once there's this much of it, so the number keeps up with the player. */
	private static final int REMEMBERED = 2 * 60 * 60;

	private double xp;
	private double seconds;
	private long last;

	/** @param now in seconds */
	public void gain(int amount, long now)
	{
		long gap = now - last;
		if (last > 0 && gap <= LONGEST_GAP)
		{
			xp += amount;
			seconds += gap;
			if (seconds > REMEMBERED)
			{
				xp *= REMEMBERED / seconds;
				seconds = REMEMBERED;
			}
		}
		last = now;
	}

	/** Starts timing now, so the first XP counts too. */
	public void start(long now)
	{
		last = now;
	}

	/** XP an hour, or 0 if it hasn't been long enough to tell. */
	public double getRate()
	{
		return seconds < ENOUGH ? 0 : xp * 3600 / seconds;
	}

	public String save()
	{
		return Math.round(xp) + ":" + Math.round(seconds);
	}

	/** @param saved from {@link #save}, or null */
	public static RateMeter load(String saved)
	{
		RateMeter meter = new RateMeter();
		if (saved != null && saved.matches("\\d{1,9}:\\d{1,9}"))
		{
			String[] parts = saved.split(":");
			meter.xp = Integer.parseInt(parts[0]);
			meter.seconds = Integer.parseInt(parts[1]);
		}
		return meter;
	}
}
