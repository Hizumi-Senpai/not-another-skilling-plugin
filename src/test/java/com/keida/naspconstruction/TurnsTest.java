package com.keida.naspconstruction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.runelite.client.events.PluginMessage;
import org.junit.Test;

public class TurnsTest
{
	private final List<Object> sent = new ArrayList<>();
	private final Turns turns = new Turns("Farming", sent::add);

	@Test
	public void onlyOneLeadsTheWay()
	{
		turns.lead(true);
		turns.lead(true);
		assertEquals("said once", 1, sent.size());
		assertEquals("start", ((PluginMessage) sent.get(0)).getName());

		assertTrue("Sailing starts, so this one makes way", turns.isTakenOver(from("start", "Sailing")));
		turns.lead(false);
		assertEquals("Sailing", turns.getOther());
		assertEquals("done", ((PluginMessage) sent.get(1)).getName());
		assertFalse("that wasn't the one leading", turns.isFreed(from("done", "Construction")));
		assertTrue(turns.isFreed(from("done", "Sailing")));
		assertNull(turns.getOther());
	}

	@Test
	public void othersAndItselfAreLeftAlone()
	{
		assertFalse("its own message", turns.isTakenOver(from("start", "Farming")));
		assertFalse("for someone else", turns.isTakenOver(new PluginMessage("shortestpath", "start", Map.of("skill", "Sailing"))));
		assertFalse("nothing in it", turns.isTakenOver(new PluginMessage("nasp", "start", Map.of())));
		turns.isTakenOver(from("start", "Sailing"));
		turns.lead(true);
		assertNull("took over from Sailing", turns.getOther());
		assertFalse("which then says it's done", turns.isFreed(from("done", "Sailing")));
	}

	private static PluginMessage from(String what, String skill)
	{
		return new PluginMessage("nasp", what, Map.of("skill", skill));
	}
}
