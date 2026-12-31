package com.keida.nasp;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.Set;
import net.runelite.api.gameval.InterfaceID;
import org.junit.Test;

public class MushtreesTest
{
	@Test
	public void readsWhatsStillToFind()
	{
		assertEquals("house on the hill,verdant valley,sticky swamp",
			Mushtrees.missing(List.of("1. not yet found", "2. not yet found", "3. not yet found", "4. mushroom meadow")));
		assertEquals("", Mushtrees.missing(List.of("1. house on the hill", "2. verdant valley", "3. sticky swamp", "4. mushroom meadow")));
	}

	@Test
	public void pointsAtTheRightLine()
	{
		assertEquals(InterfaceID.FossilMushtrees.TREE_LAYER_2, Mushtrees.spotOf(Set.of("verdant valley")));
		assertEquals(-1, Mushtrees.spotOf(Set.of("falador park")));
	}
}
