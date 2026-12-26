package com.keida.nasp;

import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.PatchReading;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Decides when a run starts by itself. The player switches this on by starting one, and can snooze it or turn it off. */
final class AutoRun
{
	/** Trees finishing within this many minutes are worth waiting for, so it's one run and not two. */
	static final int WAIT_MINUTES = 20;

	/** Null until the player has started their first run. */
	private Boolean on;
	private long snoozedUntil;
	/** Patches left as they were when the last run ended. They don't start another run on their own. */
	private Set<Slot> passed = Set.of();

	/** @param saved true or false as last chosen on this account, or null if never */
	void load(Boolean saved)
	{
		on = saved;
		snoozedUntil = 0;
		newSession();
	}

	void set(boolean on)
	{
		this.on = on;
		snoozedUntil = 0;
	}

	boolean isOn()
	{
		return Boolean.TRUE.equals(on);
	}

	/** Whether the player turned this off, as opposed to never having used it. */
	boolean isOff()
	{
		return Boolean.FALSE.equals(on);
	}

	/** @param until in seconds, like every time here */
	void snooze(long until)
	{
		snoozedUntil = until;
		passed = Set.of();
	}

	long getSnoozedUntil()
	{
		return snoozedUntil;
	}

	boolean isSnoozed(long now)
	{
		return isOn() && now < snoozedUntil;
	}

	/** Whether to leave the player alone: no box, no notifications. */
	boolean isQuiet(long now)
	{
		return isOff() || isSnoozed(now);
	}

	/** Back after a while away, so anything left undone is worth offering again. A snooze still counts. */
	void newSession()
	{
		passed = Set.of();
	}

	/** @param planned the patches the run was for. Anything that finished since is worth another run. */
	void runOver(Map<Slot, PatchReading> patches, Set<Slot> planned)
	{
		passed = due(patches);
		passed.retainAll(planned);
	}

	boolean shouldStart(Map<Slot, PatchReading> patches, long now)
	{
		Set<Slot> due = due(patches);
		passed = passed.stream().filter(due::contains).collect(Collectors.toSet());
		if (!isOn() || isSnoozed(now) || passed.containsAll(due))
		{
			return false;
		}
		return patches.values().stream().noneMatch(r -> r.getState() == PatchReading.State.GROWING && r.getMinutesLeft() > 0 && r.getMinutesLeft() <= WAIT_MINUTES);
	}

	private static Set<Slot> due(Map<Slot, PatchReading> patches)
	{
		return patches.entrySet().stream().filter(e -> e.getValue().isDue()).map(Map.Entry::getKey).collect(Collectors.toCollection(HashSet::new));
	}
}
