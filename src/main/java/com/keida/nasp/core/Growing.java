package com.keida.nasp.core;

/** What is in a slot when the plan starts. */
public final class Growing
{
	private final Option option;
	private final long minutesLeft;

	public Growing(Option option, long minutesLeft)
	{
		this.option = option;
		this.minutesLeft = Math.max(0, minutesLeft);
	}

	public Option getOption()
	{
		return option;
	}

	public long getMinutesLeft()
	{
		return minutesLeft;
	}
}
