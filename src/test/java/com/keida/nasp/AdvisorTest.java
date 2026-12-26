package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.keida.nasp.core.Account;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.SpendStyle;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.PatchReader;
import com.keida.nasp.farming.PatchReading;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Experience;
import net.runelite.api.Skill;
import org.junit.Test;

public class AdvisorTest
{
	private static final long NOW = 1_800_000_000L;
	private final FarmingPack pack = new FarmingPack();

	/** @param tree what every ordinary tree patch reads; other patches are freshly planted if growing is true */
	private View view(int level, String tree, boolean growing, Map<Integer, Integer> owned, boolean ironman)
	{
		PatchReader reader = new PatchReader(pack.options());
		Map<Slot, PatchReading> readings = new LinkedHashMap<>();
		for (Slot slot : pack.slots())
		{
			String saved = slot.getKind().equals(FarmingPack.TREE) ? tree : growing ? "8:" + NOW : null;
			readings.put(slot, reader.read(slot.getKind(), saved, NOW, null, null));
		}
		return NaspPlugin.build(pack, new Account(Map.of(Skill.FARMING, level), Map.of(), ironman), Experience.getXpForLevel(level),
			Map.of(), readings, owned, owned, true, Set.of(), SpendStyle.FASTEST, 1, 99, 3);
	}

	@Test
	public void newPlayersAreSentToAQuestFirst()
	{
		View view = view(1, null, false, Map.of(), false);
		assertTrue(view.headline, view.headline.contains("Fairytale I"));
		assertTrue(view.detail, view.detail.contains("78 bagged plant 1s"));
		assertTrue(view.patches.isEmpty());
	}

	@Test
	public void shortOnSuppliesMeansShopping()
	{
		assertEquals("Buy for a tree run", view(60, "3:" + NOW, false, Map.of(), false).headline);
		assertEquals("Gather for a tree run", view(60, "3:" + NOW, false, Map.of(), true).headline);
	}

	@Test
	public void fullyStockedMeansGo()
	{
		Map<Integer, Integer> owned = new HashMap<>();
		pack.options().forEach(o ->
		{
			owned.put(o.getPlant().getItemId(), 100);
			owned.put(o.getPayment().getItemId(), 1000);
		});
		View view = view(60, "3:" + NOW, false, owned, false);
		assertEquals("Do a tree run", view.headline);
		assertEquals(0, view.now.getMissingItems());
	}

	@Test
	public void nothingReadyMeansSomethingUseful()
	{
		View view = view(60, "35:" + NOW, true, Map.of(), false);
		assertEquals(0, view.due);
		assertTrue(view.headline, view.headline.startsWith("While you wait: "));
		assertTrue(view.detail, view.detail.contains("Next up: "));
	}

	@Test
	public void goalReached()
	{
		assertTrue(view(99, null, false, Map.of(), false).headline.contains("touch grass"));
	}

	@Test
	public void stockSurvivesSaving()
	{
		Stock stock = new Stock(Set.of(1, 2));
		assertTrue(stock.set("bank", Map.of(1, 5, 2, 7, 3, 9)));
		Stock copy = new Stock(Set.of(1, 2));
		copy.load("bank", stock.save("bank"));
		assertEquals(Map.of(1, 5, 2, 7), copy.total());
		copy.load("vault", "broken,1:x,2:1");
		assertEquals(Integer.valueOf(8), copy.total().get(2));
	}
}
