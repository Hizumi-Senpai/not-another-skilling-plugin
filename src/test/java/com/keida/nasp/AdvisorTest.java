package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
		assertTrue("says what the run is worth", view.worth > 0);
	}

	@Test
	public void nothingReadyMeansSomethingUseful()
	{
		View view = view(60, "35:" + NOW, true, Map.of(), false);
		assertEquals(0, view.due);
		assertEquals("nothing to plant", 0, view.worth, 0);
		assertTrue(view.headline, view.headline.startsWith("While you wait: "));
		assertTrue(view.detail, view.detail.contains("Next up: "));
	}

	@Test
	public void goalReached()
	{
		assertTrue(view(99, null, false, Map.of(), false).headline.contains("touch grass"));
	}

	@Test
	public void goalsStaySensible()
	{
		assertEquals(70, GoalPicker.clamp(70, 20));
		assertEquals("always something to aim for", 21, GoalPicker.clamp(5, 20));
		assertEquals(99, GoalPicker.clamp(120, 20));
		assertEquals(99, GoalPicker.clamp(50, 99));
		assertEquals(85, GoalPicker.parse(" 85 ", 99));
		assertEquals("not a number", 99, GoalPicker.parse("abc", 99));
	}

	@Test
	public void quickClicksAreNotUndoneByAnOlderPlan()
	{
		java.util.List<Integer> saved = new java.util.ArrayList<>();
		GoalPicker picker = new GoalPicker(saved::add, () ->
		{
		});
		picker.set(99, 20);
		javax.swing.JButton down = (javax.swing.JButton) picker.getComponent(0);
		down.doClick(0);
		picker.set(99, 20);
		down.doClick(0);
		picker.set(98, 20);
		down.doClick(0);
		assertEquals(java.util.List.of(98, 97, 96), saved);
		picker.set(96, 20);
		picker.set(80, 20);
		down.doClick(0);
		assertEquals("a change from the settings still counts", Integer.valueOf(79), saved.get(3));
	}

	@Test
	public void aLowerGoalChangesEverything()
	{
		View far = goal(99);
		View near = goal(70);
		assertEquals(70, near.goalLevel);
		assertTrue(near.plan.getDays() < far.plan.getDays());
		assertTrue(near.progress > far.progress);
		assertTrue(near.plan.getMilestones().stream().allMatch(m -> m.getLevel() < 70));
	}

	private View goal(int goal)
	{
		Map<Slot, PatchReading> readings = new LinkedHashMap<>();
		pack.slots().forEach(s -> readings.put(s, new PatchReader(pack.options()).read(s.getKind(), null, NOW, null, null)));
		return NaspPlugin.build(pack, new Account(Map.of(Skill.FARMING, 20), Map.of(), false), Experience.getXpForLevel(20), Map.of(), readings,
			Map.of(), Map.of(), true, Set.of(), SpendStyle.FASTEST, 1, goal, 3);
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

		// The bank is kept whole, so a skill added later knows what's in it.
		assertTrue(stock.setAll("bank", Map.of(1, 5, 3, 9)));
		assertFalse(stock.setAll("bank", Map.of(1, 5, 3, 9)));
		copy.load("bank", stock.save("bank"));
		assertEquals(Integer.valueOf(9), copy.total("bank").get(3));
	}

	@Test
	public void everyLookDrawsAndNothingIsDrawnUnseen()
	{
		SailingPanel page = new SailingPanel((label, item) ->
		{
		}, (setting, on) ->
		{
		}, () ->
		{
		}, () ->
		{
		}, goal ->
		{
		});
		page.show(null);
		assertEquals("nobody is looking", 0, page.getComponentCount());
		Look look = Look.CLEAN;
		for (int i = 0; i < Look.values().length; i++)
		{
			page.setLook(look);
			page.draw();
			assertEquals(1, page.getComponentCount());
			assertEquals(look.back, page.getBackground());
			look = look.next();
		}
		assertEquals("back where it started", Look.CLEAN, look);
		assertTrue(Page.class.getResource("farm.png") != null && Page.class.getResource("sea.png") != null);
	}

	@Test
	public void reportsSayWhichVersion() throws java.io.IOException
	{
		String about = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("runelite-plugin.properties")), java.nio.charset.StandardCharsets.UTF_8);
		assertTrue("the version is in two places", about.contains("version=" + Feedback.VERSION));
		assertTrue(Feedback.link("a & b").startsWith("https://github.com/") && Feedback.link("a & b").endsWith("a+%26+b"));
	}
}
