package com.keida.nasp;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.PatchReader;
import com.keida.nasp.farming.PatchReading;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.Test;

public class AutoRunTest
{
	private static final long NOW = 1_800_000_000L;
	private static final int MAPLE_MINUTES = 320;

	private final FarmingPack pack = new FarmingPack();
	private final PatchReader reader = new PatchReader(pack.options());
	private final List<Slot> trees = pack.slots().stream().filter(s -> s.getKind().equals(FarmingPack.TREE)).collect(Collectors.toList());
	private final AutoRun auto = new AutoRun();

	/** Maples in the first patches, planted this many minutes ago, or empty patches for -1. */
	private Map<Slot, PatchReading> patches(int... planted)
	{
		return patches(NOW, planted);
	}

	private Map<Slot, PatchReading> patches(long now, int... planted)
	{
		Map<Slot, PatchReading> patches = new LinkedHashMap<>();
		for (int i = 0; i < planted.length; i++)
		{
			String saved = planted[i] < 0 ? "3:" + NOW : "24:" + (NOW - planted[i] * 60L);
			patches.put(trees.get(i), reader.read(FarmingPack.TREE, saved, now, null, null));
		}
		return patches;
	}

	{
		auto.set(true);
	}

	@Test
	public void nothingHappensUntilTheFirstRunIsStartedByHand()
	{
		auto.load(null, null, 0);
		assertFalse(auto.shouldStart(patches(MAPLE_MINUTES * 2), NOW));
		assertFalse("the small box still shows", auto.isQuiet(NOW));
		auto.set(true);
		assertTrue(auto.shouldStart(patches(MAPLE_MINUTES * 2), NOW));
	}

	@Test
	public void theChoiceIsRememberedPerAccount()
	{
		auto.load(true, null, 0);
		assertTrue(auto.shouldStart(patches(MAPLE_MINUTES * 2), NOW));
		auto.load(false, null, 0);
		assertFalse(auto.shouldStart(patches(MAPLE_MINUTES * 2), NOW));
		assertTrue(auto.isQuiet(NOW));
	}

	@Test
	public void growingTreesDontStartARun()
	{
		assertFalse(auto.shouldStart(patches(0, 0), NOW));
	}

	@Test
	public void aTreeThatsNearlyDoneIsWorthWaitingFor()
	{
		// Trees finish on fixed 40 minute marks and NOW is one of them, so this one finishes at NOW + 40 minutes.
		int planted = MAPLE_MINUTES - 40;
		assertFalse("15 minutes to go", auto.shouldStart(patches(NOW + 25 * 60, MAPLE_MINUTES * 2, planted), NOW));
		assertTrue("35 minutes to go", auto.shouldStart(patches(NOW + 5 * 60, MAPLE_MINUTES * 2, planted), NOW));
		assertTrue("done", auto.shouldStart(patches(NOW + 40 * 60, MAPLE_MINUTES * 2, planted), NOW));
	}

	@Test
	public void snoozingPutsItOffAndThenItComesBack()
	{
		Map<Slot, PatchReading> patches = patches(MAPLE_MINUTES * 2);
		auto.snooze(NOW + 1800);
		assertFalse(auto.shouldStart(patches, NOW));
		assertTrue(auto.isQuiet(NOW));
		auto.newSession();
		assertFalse("logging back in doesn't end a snooze", auto.shouldStart(patches, NOW + 60));
		assertTrue(auto.shouldStart(patches, NOW + 1800));
		assertFalse(auto.isQuiet(NOW + 1800));
	}

	@Test
	public void leftoversDontStartTheSameRunAgain()
	{
		auto.runOver(patches(-1, 0), Set.of(trees.get(0)));
		assertFalse(auto.shouldStart(patches(-1, 0), NOW));
		assertTrue("another tree finished", auto.shouldStart(patches(-1, MAPLE_MINUTES * 2), NOW));
		auto.runOver(patches(-1, 0), Set.of(trees.get(0)));
		auto.newSession();
		assertTrue("a new day", auto.shouldStart(patches(-1, 0), NOW));
	}

	@Test
	public void aReplantedPatchCountsAgainNextTime()
	{
		auto.runOver(patches(MAPLE_MINUTES * 2), Set.of(trees.get(0)));
		assertFalse(auto.shouldStart(patches(0), NOW));
		assertTrue(auto.shouldStart(patches(MAPLE_MINUTES * 2), NOW));
	}

	@Test
	public void aTreeThatFinishedDuringTheRunGetsAnother()
	{
		auto.runOver(patches(-1, MAPLE_MINUTES * 2), Set.of(trees.get(0)));
		assertTrue(auto.shouldStart(patches(-1, MAPLE_MINUTES * 2), NOW));
	}

	@Test
	public void aSnoozeStaysWithItsAccount()
	{
		auto.snooze(NOW + 1800);
		auto.load(true, null, 0);
		assertTrue(auto.shouldStart(patches(MAPLE_MINUTES * 2), NOW));
	}

	@Test
	public void aRestartDoesntBringItAllUpAgain()
	{
		Map<Slot, PatchReading> patches = patches(MAPLE_MINUTES * 2);
		auto.runOver(patches, patches.keySet());
		String saved = auto.save(NOW);
		auto.load(true, saved, NOW - 1800);
		assertFalse("asked already", auto.shouldStart(patches, NOW));
		assertTrue("something else is ready", auto.shouldStart(patches(MAPLE_MINUTES * 2, MAPLE_MINUTES * 2), NOW));
		auto.load(true, saved, NOW + 1);
		assertTrue("that was a while ago", auto.shouldStart(patches, NOW));

		auto.snooze(NOW + 1800);
		auto.load(true, auto.save(NOW), NOW - 1800);
		assertFalse("still snoozed", auto.shouldStart(patches, NOW + 60));
		assertTrue(auto.shouldStart(patches, NOW + 1800));
		auto.load(true, "what's this", 0);
		assertTrue("nothing to go by", auto.shouldStart(patches, NOW));
	}
}
