package com.keida.nasp;

import com.keida.nasp.core.Account;
import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.Hespori;
import com.keida.nasp.farming.PatchReading;
import com.keida.nasp.hunter.BirdHouses;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.Quest;
import net.runelite.api.Skill;

/** Adds herbs, bird houses and the farming contract to what the tree plan came up with. */
final class Extras
{
	static final Extras NONE = new Extras(EnumSet.of(Extra.TREES), Map.of(), null, List.of());

	private final Set<Extra> on;
	private final Map<Slot, PatchReading> readings;
	/** The crop the contract asks for, or null without one. */
	private final Option contract;

	/**
	 * @param readings every herb patch, contract patch and bird house spot this account could use. The tree patches too when
	 *                 trees are switched off, since a contract can still ask for one
	 * @param contract the key of the crop the contract is for, or null
	 * @param crops everything a contract can be for, trees included
	 */
	Extras(Set<Extra> on, Map<Slot, PatchReading> readings, String contract, Collection<Option> crops)
	{
		this.on = on;
		this.readings = readings;
		this.contract = crops.stream().filter(o -> o.getKey().equals(contract)).findFirst().orElse(null);
	}

	boolean hasTrees()
	{
		return on.contains(Extra.TREES);
	}

	/** Trees have to be in the view already. */
	void addTo(View view, Account account, Map<Integer, Long> prices, Map<Integer, Integer> owned, Set<String> skipped)
	{
		view.on = on;
		for (Extra extra : Extra.values())
		{
			view.notes.put(extra, extra.pitch);
		}
		if (hasTrees())
		{
			view.notes.put(Extra.TREES, "Your main Farming XP");
		}
		if (on.contains(Extra.FRUIT))
		{
			view.notes.put(Extra.FRUIT, "Pick it before clearing the tree");
		}
		herbs(view, account, prices, owned, skipped);
		birdHouses(view, account, prices, owned, skipped);
		contract(view, account, skipped);
		hespori(view, account, owned);
		if (on.contains(Extra.SHORT_RUNS))
		{
			view.notes.put(Extra.SHORT_RUNS, "Go as soon as anything's ready");
		}
	}

	private void herbs(View view, Account account, Map<Integer, Long> prices, Map<Integer, Integer> owned, Set<String> skipped)
	{
		int level = account.level(Skill.FARMING);
		Option herb = CropPack.bestHerb(level, prices, h -> !account.isIronman() || owned.getOrDefault(h.getSeedId(), 0) > 0);
		if (herb == null)
		{
			herb = CropPack.bestHerb(level, prices, h -> true);
		}
		if (herb == null)
		{
			lock(view, Extra.HERBS, "Needs 9 Farming");
			return;
		}
		if (!on.contains(Extra.HERBS))
		{
			return;
		}
		Set<Slot> added = new HashSet<>();
		for (Slot slot : CropPack.herbPatches())
		{
			if (readings.containsKey(slot) && slot.isOpen(account) && level >= slot.getLevel() && add(view, slot, readings.get(slot), herb, skipped))
			{
				added.add(slot);
			}
		}
		view.notes.put(Extra.HERBS, when(view, added) + ", plant " + herb.getName().toLowerCase(Locale.ENGLISH));
	}

	private void birdHouses(View view, Account account, Map<Integer, Long> prices, Map<Integer, Integer> owned, Set<String> skipped)
	{
		int level = account.level(Skill.HUNTER);
		if (!BirdHouses.slots().get(0).isOpen(account))
		{
			lock(view, Extra.BIRD_HOUSES, "Needs " + Quest.BONE_VOYAGE.getName());
			return;
		}
		if (level < BirdHouses.lowestLevel())
		{
			lock(view, Extra.BIRD_HOUSES, "Needs " + BirdHouses.lowestLevel() + " Hunter");
			return;
		}
		if (!on.contains(Extra.BIRD_HOUSES))
		{
			return;
		}
		int due = (int) BirdHouses.slots().stream().filter(s -> !skipped.contains(s.getKey()) && readings.containsKey(s) && readings.get(s).isDue()).count();
		Option house = BirdHouses.best(level, due, owned, prices, !account.isIronman());
		Set<Slot> added = BirdHouses.slots().stream().filter(s -> readings.containsKey(s) && add(view, s, readings.get(s), house, skipped))
			.collect(Collectors.toSet());
		view.notes.put(Extra.BIRD_HOUSES, when(view, added) + ", " + house.getName().toLowerCase(Locale.ENGLISH).replaceFirst(" ?bird house$", " houses").trim());
	}

	private void hespori(View view, Account account, Map<Integer, Integer> owned)
	{
		if (account.level(Skill.FARMING) < Hespori.LEVEL)
		{
			lock(view, Extra.HESPORI, "Needs " + Hespori.LEVEL + " Farming");
			return;
		}
		if (!on.contains(Extra.HESPORI) || !readings.containsKey(Hespori.SLOT))
		{
			return;
		}
		view.hespori = readings.get(Hespori.SLOT);
		boolean seed = owned.getOrDefault(Hespori.SEED.getSeedId(), 0) > 0;
		if (seed)
		{
			view.planting.put(Hespori.SLOT.getKey(), Hespori.SEED);
		}
		String note;
		switch (view.hespori.getState())
		{
			case UNSEEN:
				note = "Go in the cave once so I can see it";
				break;
			case GROWING:
				note = "Ready " + Format.clock(LocalDateTime.now(), view.hespori.getMinutesLeft());
				break;
			case EMPTY:
				note = seed ? "Empty, and you have a seed" : "Empty, and you need a seed";
				break;
			default:
				note = view.hespori.getState() == PatchReading.State.READY ? "Ready to fight" : "Go clear the patch for your loot";
		}
		view.notes.put(Extra.HESPORI, note);
	}

	private void contract(View view, Account account, Set<String> skipped)
	{
		int level = account.level(Skill.FARMING);
		if (level < CropPack.CONTRACT_LEVEL)
		{
			lock(view, Extra.CONTRACTS, "Needs " + CropPack.CONTRACT_LEVEL + " Farming");
			return;
		}
		if (!on.contains(Extra.CONTRACTS))
		{
			return;
		}
		PatchReading free = PatchReading.of(PatchReading.State.EMPTY, 0);
		if (contract == null)
		{
			add(view, CropPack.JANE, free, null, skipped);
			view.notes.put(Extra.CONTRACTS, "Get one from Guildmaster Jane");
			return;
		}

		Slot patch = patchFor(view);
		if (patch == null)
		{
			view.notes.put(Extra.CONTRACTS, contract.getName() + ", but that patch isn't open to you");
			return;
		}
		boolean known = view.patches.containsKey(patch);
		PatchReading reading = known ? view.patches.get(patch) : readings.get(patch);
		boolean ours = contract.equals(reading.getCrop());
		boolean done = ours && reading.getState() == PatchReading.State.READY;
		if (known)
		{
			// The contract goes first, and what would have gone there anyway comes after it.
			if (!done && reading.isDue())
			{
				view.planting.put(patch.getKey(), contract);
			}
		}
		else if (!add(view, patch, reading, done || !reading.isDue() ? null : contract, skipped))
		{
			view.notes.put(Extra.CONTRACTS, contract.getName() + ", skipped");
			return;
		}
		view.contract = patch;
		if (done)
		{
			add(view, CropPack.JANE, free, null, skipped);
		}
		view.notes.put(Extra.CONTRACTS, contract.getName() + ": " + (done ? "ready" : reading.isDue() ? "time to plant it"
			: (ours ? "ready at " : "patch in use until ") + Format.clock(LocalDateTime.now(), reading.getMinutesLeft())));
	}

	/** The guild patch the contract is already growing in, or else the first one that's free, or else any. */
	private Slot patchFor(View view)
	{
		Slot best = null;
		int bestScore = -1;
		Set<Slot> all = new HashSet<>(CropPack.contractPatches());
		all.addAll(view.patches.keySet());
		all.addAll(readings.keySet());
		for (Slot slot : all)
		{
			PatchReading reading = view.patches.containsKey(slot) ? view.patches.get(slot) : readings.get(slot);
			if (reading == null || !slot.getKind().equals(contract.getKind()) || !slot.getPlace().equals("Farming Guild") || view.level < slot.getLevel())
			{
				continue;
			}
			boolean ours = contract.equals(reading.getCrop()) && (reading.getState() == PatchReading.State.GROWING || reading.getState() == PatchReading.State.READY);
			int score = ours ? 2 : reading.isDue() ? 1 : 0;
			// The two allotments are alike, so always settle on the same one.
			if (score > bestScore || (score == bestScore && slot.getKey().compareTo(best.getKey()) < 0))
			{
				best = slot;
				bestScore = score;
			}
		}
		return best;
	}

	/** @param planting what goes in there next, or null for nothing */
	private static boolean add(View view, Slot slot, PatchReading reading, Option planting, Set<String> skipped)
	{
		if (skipped.contains(slot.getKey()))
		{
			view.skipped.add(slot);
			return false;
		}
		view.patches.put(slot, reading);
		view.extras.add(slot);
		if (planting != null)
		{
			view.planting.put(slot.getKey(), planting);
		}
		return true;
	}

	private static String when(View view, Set<Slot> slots)
	{
		long due = slots.stream().filter(s -> view.patches.get(s).isDue()).count();
		if (due > 0 || slots.isEmpty())
		{
			return due + " of " + slots.size() + " ready";
		}
		long soonest = slots.stream().mapToLong(s -> view.patches.get(s).getMinutesLeft()).min().orElse(0);
		return "Ready at " + Format.clock(LocalDateTime.now(), soonest);
	}

	private static void lock(View view, Extra extra, String why)
	{
		view.notes.put(extra, why);
		view.locked.add(extra);
	}
}
