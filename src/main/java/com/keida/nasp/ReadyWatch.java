package com.keida.nasp;

import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.PatchReading;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Notices when trees finish growing, so the player can be told once per batch. */
final class ReadyWatch
{
	private Set<Slot> growing = new HashSet<>();

	void reset()
	{
		growing = new HashSet<>();
	}

	/** @return patches that were growing last time and are ready now */
	List<Slot> update(Map<Slot, PatchReading> patches)
	{
		List<Slot> done = new ArrayList<>();
		Set<Slot> now = new HashSet<>();
		patches.forEach((slot, reading) ->
		{
			if (reading.getState() == PatchReading.State.GROWING)
			{
				now.add(slot);
			}
			else if (reading.getState() == PatchReading.State.READY && growing.contains(slot))
			{
				done.add(slot);
			}
		});
		growing = now;
		return done;
	}

	static String message(List<Slot> done, int due)
	{
		String first = done.size() == 1 ? "The tree at " + done.get(0).getPlace() + " is ready."
			: done.size() + " trees are ready.";
		return due > done.size() ? first + " " + due + " patches to visit in all." : first;
	}
}
