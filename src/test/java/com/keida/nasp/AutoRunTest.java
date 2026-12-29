package com.keida.nasp;

import static org.junit.Assert.assertEquals;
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
		assertFalse(auto.shouldAsk(patches(MAPLE_MINUTES * 2), NOW, true));
		assertFalse("the small box still shows", auto.isQuiet(NOW));
		auto.set(true);
		assertTrue(auto.shouldAsk(patches(MAPLE_MINUTES * 2), NOW, true));
	}

	@Test
	public void theChoiceIsRememberedPerAccount()
	{
		auto.load(true, null, 0);
		assertTrue(auto.shouldAsk(patches(MAPLE_MINUTES * 2), NOW, true));
		auto.load(false, null, 0);
		assertFalse(auto.shouldAsk(patches(MAPLE_MINUTES * 2), NOW, true));
		assertTrue(auto.isQuiet(NOW));
	}

	@Test
	public void growingTreesDontStartARun()
	{
		assertFalse(auto.shouldAsk(patches(0, 0), NOW, true));
	}

	@Test
	public void aTreeThatsNearlyDoneIsWorthWaitingFor()
	{
		// Trees finish on fixed 40 minute marks and NOW is one of them, so this one finishes at NOW + 40 minutes.
		int planted = MAPLE_MINUTES - 40;
		assertFalse("15 minutes to go", auto.shouldAsk(patches(NOW + 25 * 60, MAPLE_MINUTES * 2, planted), NOW, true));
		assertTrue("35 minutes to go", auto.shouldAsk(patches(NOW + 5 * 60, MAPLE_MINUTES * 2, planted), NOW, true));
		assertTrue("done", auto.shouldAsk(patches(NOW + 40 * 60, MAPLE_MINUTES * 2, planted), NOW, true));
	}

	@Test
	public void loggingInTellsWhatsReadyRightAway()
	{
		Map<Slot, PatchReading> nearly = patches(NOW + 25 * 60, MAPLE_MINUTES * 2, MAPLE_MINUTES - 40);
		assertEquals(List.of(15), AutoRun.soon(nearly));
		assertTrue(auto.shouldAsk(nearly, NOW, false));
	}

	@Test
	public void aMissedMessageComesBackAfterARestart()
	{
		Map<Slot, PatchReading> patches = patches(MAPLE_MINUTES * 2);
		auto.asked(patches);
		assertFalse("once is enough", auto.shouldAsk(patches, NOW, false));
		assertTrue("something else is ready", auto.shouldAsk(patches(MAPLE_MINUTES * 2, MAPLE_MINUTES * 2), NOW, true));
		auto.asked(patches);
		auto.load(true, auto.save(NOW), NOW - 1800);
		assertTrue(auto.shouldAsk(patches, NOW, false));
	}

	@Test
	public void snoozingPutsItOffAndThenItComesBack()
	{
		Map<Slot, PatchReading> patches = patches(MAPLE_MINUTES * 2);
		auto.snooze(NOW + 1800);
		assertFalse(auto.shouldAsk(patches, NOW, true));
		assertTrue(auto.isQuiet(NOW));
		auto.newSession();
		assertFalse("logging back in doesn't end a snooze", auto.shouldAsk(patches, NOW + 60, true));
		assertTrue(auto.shouldAsk(patches, NOW + 1800, true));
		assertFalse(auto.isQuiet(NOW + 1800));
	}

	@Test
	public void leftoversDontStartTheSameRunAgain()
	{
		auto.runOver(patches(-1, 0), Set.of(trees.get(0)));
		assertFalse(auto.shouldAsk(patches(-1, 0), NOW, true));
		assertTrue("another tree finished", auto.shouldAsk(patches(-1, MAPLE_MINUTES * 2), NOW, true));
		auto.runOver(patches(-1, 0), Set.of(trees.get(0)));
		auto.newSession();
		assertTrue("a new day", auto.shouldAsk(patches(-1, 0), NOW, true));
	}

	@Test
	public void aReplantedPatchCountsAgainNextTime()
	{
		auto.runOver(patches(MAPLE_MINUTES * 2), Set.of(trees.get(0)));
		assertFalse(auto.shouldAsk(patches(0), NOW, true));
		assertTrue(auto.shouldAsk(patches(MAPLE_MINUTES * 2), NOW, true));
	}

	@Test
	public void aTreeThatFinishedDuringTheRunGetsAnother()
	{
		auto.runOver(patches(-1, MAPLE_MINUTES * 2), Set.of(trees.get(0)));
		assertTrue(auto.shouldAsk(patches(-1, MAPLE_MINUTES * 2), NOW, true));
	}

	@Test
	public void aSnoozeStaysWithItsAccount()
	{
		auto.snooze(NOW + 1800);
		auto.load(true, null, 0);
		assertTrue(auto.shouldAsk(patches(MAPLE_MINUTES * 2), NOW, true));
	}

	@Test
	public void aRestartDoesntBringItAllUpAgain()
	{
		Map<Slot, PatchReading> patches = patches(MAPLE_MINUTES * 2);
		auto.runOver(patches, patches.keySet());
		String saved = auto.save(NOW);
		auto.load(true, saved, NOW - 1800);
		assertFalse("left alone on the last run", auto.shouldAsk(patches, NOW, true));
		assertTrue("something else is ready", auto.shouldAsk(patches(MAPLE_MINUTES * 2, MAPLE_MINUTES * 2), NOW, true));
		auto.load(true, saved, NOW + 1);
		assertTrue("that was a while ago", auto.shouldAsk(patches, NOW, true));

		auto.snooze(NOW + 1800);
		auto.load(true, auto.save(NOW), NOW - 1800);
		assertFalse("still snoozed", auto.shouldAsk(patches, NOW + 60, true));
		assertTrue(auto.shouldAsk(patches, NOW + 1800, true));
		auto.load(true, "what's this", 0);
		assertTrue("nothing to go by", auto.shouldAsk(patches, NOW, true));
	}
}
