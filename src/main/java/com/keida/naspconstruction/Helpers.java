package com.keida.naspconstruction;

import java.util.List;

/** The plugin this one leans on, and what to tell the player when it isn't running. */
final class Helpers
{
	static final String SHORTEST_PATH = "Shortest Path";

	enum State
	{
		MISSING, OFF, ON
	}

	private Helpers()
	{
	}

	/** @param path what state Shortest Path is in */
	static List<String> advice(State path)
	{
		return path == State.ON ? List.of() : List.of(path == State.OFF ? "Turn on Shortest Path in RuneLite's plugin list to see the way and get the quickest stop."
			: "Get Shortest Path from the Plugin Hub: click the wrench, then Plugin Hub, and search for it. It draws the way and picks the quickest stop. Without it you only get the arrow.");
	}
}
