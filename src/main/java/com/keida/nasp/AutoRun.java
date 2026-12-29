package com.keida.nasp;

import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.PatchReading;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Decides when to ask about a run. The player switches this on by starting one, and can snooze it or turn it off. */
final class AutoRun
{
	/** Trees finishing within this many minutes are worth waiting for, so it's one run and not two. */
	static final int WAIT_MINUTES = 20;

	/** Null until the player has started their first run. */
	private Boolean on;
	private long snoozedUntil;
	/** Patches the player was asked about, or left as they were on the last run, by key. They're no reason to ask again. */
	private Set<String> passed = Set.of();

	/**
	 * @param saved true or false as last chosen on this account, or null if never
	 * @param state from {@link #save}, or null
	 * @param since anything older than this is long enough ago to ask again
	 */
	void load(Boolean saved, String state, long since)
	{
		on = saved;
		snoozedUntil = 0;
		newSession();
		String[] parts = state == null ? new String[0] : state.split(" ", -1);
		if (parts.length == 3 && parts[0].matches("\\d{1,12}") && parts[1].matches("\\d{1,12}"))
		{
			snoozedUntil = Long.parseLong(parts[1]);
			passed = Long.parseLong(parts[0]) < since ? Set.of() : new HashSet<>(Arrays.asList(parts[2].split(",")));
		}
	}

	/** The snooze and the patches, so a restart doesn't bring it all up again. */
	String save(long now)
	{
		return now + " " + getState();
	}

	String getState()
	{
		return snoozedUntil + " " + String.join(",", new TreeSet<>(passed));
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
		passed = due(patches).stream().filter(planned::contains).map(Slot::getKey).collect(Collectors.toSet());
	}

	boolean shouldStart(Map<Slot, PatchReading> patches, long now)
	{
		Set<String> due = due(patches).stream().map(Slot::getKey).collect(Collectors.toSet());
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
