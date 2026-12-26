package com.keida.nasp;

import com.keida.nasp.core.Slot;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/** A farming run as it was left, so it can go on after a restart or after doing something else. */
final class SavedRun
{
	private static final int PARTS = 6;

	/** In seconds. */
	final long time;
	/** Whether the player chose to do something else, as opposed to closing the game. */
	final boolean paused;
	/** Whether everything was packed. */
	final boolean packed;
	/** Keys of the patches left on this trip and on later ones. */
	final List<String> left;
	final List<String> later;
	/** The patch that was planted but not paid for yet, or empty. */
	final String working;

	private SavedRun(String[] parts)
	{
		time = Long.parseLong(parts[0]);
		paused = Boolean.parseBoolean(parts[1]);
		packed = Boolean.parseBoolean(parts[2]);
		left = keys(parts[3]);
		later = keys(parts[4]);
		working = parts[5];
	}

	private static List<String> keys(String joined)
	{
		return joined.isEmpty() ? List.of() : List.of(joined.split(","));
	}

	static String write(long time, boolean paused, boolean packed, Collection<Slot> left, Collection<Slot> later, Slot working)
	{
		return time + "|" + paused + "|" + packed + "|" + join(left) + "|" + join(later) + "|" + (working == null ? "" : working.getKey());
	}

	private static String join(Collection<Slot> slots)
	{
		return slots.stream().map(Slot::getKey).collect(Collectors.joining(","));
	}

	/** @return null if there's nothing there or it can't be read */
	static SavedRun read(String saved)
	{
		String[] parts = saved == null ? new String[0] : saved.split("\\|", -1);
		try
		{
			return parts.length == PARTS ? new SavedRun(parts) : null;
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}
}
