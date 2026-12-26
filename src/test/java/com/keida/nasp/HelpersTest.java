package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.Test;

public class HelpersTest
{
	private static List<String> advice(Helpers.State path, Helpers.State tracking)
	{
		return Helpers.advice(Map.of(Helpers.SHORTEST_PATH, path, Helpers.TIME_TRACKING, tracking)::get);
	}

	@Test
	public void nothingToSayWhenBothAreRunning()
	{
		assertEquals(List.of(), advice(Helpers.State.ON, Helpers.State.ON));
	}

	@Test
	public void missingAndTurnedOffAreDifferentAdvice()
	{
		assertTrue(advice(Helpers.State.MISSING, Helpers.State.ON).get(0).startsWith("Get Shortest Path from the Plugin Hub"));
		assertTrue(advice(Helpers.State.OFF, Helpers.State.ON).get(0).startsWith("Turn on Shortest Path"));
	}

	@Test
	public void patchTimersMatterMost()
	{
		List<String> both = advice(Helpers.State.MISSING, Helpers.State.OFF);
		assertEquals(2, both.size());
		assertTrue(both.get(0).startsWith("Turn on Time Tracking"));
	}
}
