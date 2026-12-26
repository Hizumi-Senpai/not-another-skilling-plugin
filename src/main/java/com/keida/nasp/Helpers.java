package com.keida.nasp;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** The two plugins this one leans on, and what to tell the player when one isn't running. */
final class Helpers
{
	static final String SHORTEST_PATH = "Shortest Path";
	static final String TIME_TRACKING = "Time Tracking";

	enum State
	{
		MISSING, OFF, ON
	}

	private Helpers()
	{
	}

	/** @param find what state the plugin with this name is in */
	static List<String> advice(Function<String, State> find)
	{
		List<String> advice = new ArrayList<>();
		if (find.apply(TIME_TRACKING) != State.ON)
		{
			advice.add("Turn on Time Tracking in RuneLite's plugin list. Without it I can't see your patches.");
		}
		State path = find.apply(SHORTEST_PATH);
		if (path == State.MISSING)
		{
			advice.add("Get Shortest Path from the Plugin Hub: click the wrench, then Plugin Hub, and search for it. "
				+ "It draws the way and picks the quickest stop. Without it you only get the arrow, in list order.");
		}
		else if (path == State.OFF)
		{
			advice.add("Turn on Shortest Path in RuneLite's plugin list to see the way and get the quickest stop.");
		}
		return advice;
	}
}
