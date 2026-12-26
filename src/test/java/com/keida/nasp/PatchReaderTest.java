package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.PatchReader;
import com.keida.nasp.farming.PatchReading;
import org.junit.Test;

public class PatchReaderTest
{
	/** A moment every kind of patch ticks on: 5,760 minutes is a multiple of 40, 160 and 640. */
	private static final long DAY = 1_800_000_000L - 1_800_000_000L % (5760 * 60);
	private final PatchReader reader = new PatchReader(new FarmingPack().options());

	private PatchReading read(String kind, int value, long seen, long now)
	{
		return reader.read(kind, value + ":" + seen, now, null, null);
	}

	@Test
	public void freshMagicTakesEightHours()
	{
		PatchReading r = read(FarmingPack.TREE, 48, DAY, DAY);
		assertEquals(PatchReading.State.GROWING, r.getState());
		assertEquals("Magic", r.getCrop().getName());
		assertEquals(480, r.getMinutesLeft());
	}

	@Test
	public void growsWhileYouAreAway()
	{
		assertEquals(PatchReading.State.GROWING, read(FarmingPack.TREE, 48, DAY, DAY + 479 * 60).getState());
		assertEquals(PatchReading.State.READY, read(FarmingPack.TREE, 48, DAY, DAY + 480 * 60).getState());
	}

	@Test
	public void partGrownTreesNeedLess()
	{
		// Six of twelve growth steps done.
		assertEquals(240, read(FarmingPack.TREE, 54, DAY, DAY).getMinutesLeft());
	}

	@Test
	public void checkHealthIsReadyAtOnce()
	{
		assertEquals(PatchReading.State.READY, read(FarmingPack.TREE, 60, DAY, DAY).getState());
		assertEquals(PatchReading.State.READY, read(FarmingPack.FRUIT, 34, DAY, DAY).getState());
		assertEquals(PatchReading.State.READY, read(FarmingPack.HARDWOOD, 38, DAY, DAY).getState());
		assertEquals(PatchReading.State.READY, read(FarmingPack.REDWOOD, 37, DAY, DAY).getState());
	}

	@Test
	public void otherStates()
	{
		assertEquals(PatchReading.State.EMPTY, read(FarmingPack.TREE, 3, DAY, DAY).getState());
		assertEquals(PatchReading.State.CHECKED, read(FarmingPack.TREE, 61, DAY, DAY).getState());
		assertEquals(PatchReading.State.DISEASED, read(FarmingPack.FRUIT, 21, DAY, DAY).getState());
		assertEquals(PatchReading.State.DEAD, read(FarmingPack.FRUIT, 27, DAY, DAY).getState());
		assertNull(read(FarmingPack.TREE, 61, DAY, DAY).toGrowing());
	}

	@Test
	public void missingOrBrokenNotesAreUnseen()
	{
		for (String saved : new String[]{null, "", "48", "x:y", "9999:1"})
		{
			assertEquals(PatchReading.State.UNSEEN, reader.read(FarmingPack.TREE, saved, DAY, null, null).getState());
		}
	}

	@Test
	public void accountOffsetMovesTheTick()
	{
		// Ticks land 10 minutes before the clock's 40-minute marks, so planting on the mark leaves 10 minutes less.
		PatchReading r = reader.read(FarmingPack.TREE, "48:" + DAY, DAY, 10, 40);
		assertEquals(470, r.getMinutesLeft());
		// An offset measured too roughly is ignored.
		assertEquals(480, reader.read(FarmingPack.TREE, "48:" + DAY, DAY, 10, 5).getMinutesLeft());
	}

	@Test
	public void everyTreeHasAGrowingRule()
	{
		new FarmingPack().options().forEach(o ->
		{
			boolean found = false;
			for (int v = 0; v < 256; v++)
			{
				PatchReading r = read(o.getKind(), v, DAY, DAY);
				found |= r.getState() == PatchReading.State.GROWING && r.getCrop() == o && r.getMinutesLeft() == o.getMinutes();
			}
			assertTrue(o.getName() + " never reads as freshly planted", found);
		});
	}
}
