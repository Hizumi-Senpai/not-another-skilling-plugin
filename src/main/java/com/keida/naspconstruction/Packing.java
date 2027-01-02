package com.keida.naspconstruction;

import com.keida.naspconstruction.core.Supply;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** What to take out of the bank, and how much room that needs. */
final class Packing
{
	static final int INVENTORY = 28;

	static final class Line
	{
		final Supply need;
		/** Still to come out of the bank, or to be swapped from notes. */
		final int toTake;
		private final boolean carrying;
		private final int away;
		/** Whether some of it is on the player as notes that have to go in the bank first. */
		private boolean swap;

		Line(Supply need, int carried, int owned)
		{
			this.need = need;
			carrying = carried > 0;
			away = owned - carried;
			toTake = Math.max(0, need.getQuantity() - carried);
		}

		/** How many of these can come out of the bank right now. */
		int getTakeNow()
		{
			return Math.min(toTake, Math.max(0, away));
		}

		/** Whether the player has all of it. */
		boolean isTaken()
		{
			return toTake == 0;
		}

		/** Whether the bank would hand this out as a note, which can't be built with. @param notes whether the Note switch is on @param stackable never comes as a note */
		boolean isWrongWay(boolean notes, boolean stackable)
		{
			return getTakeNow() > 0 && !stackable && notes;
		}

		/** Whether there's more in the bank. */
		boolean hasSpare()
		{
			return away > 0;
		}

		/** Whether what the bank has isn't enough without the notes the player is carrying. */
		boolean isSwap()
		{
			return swap;
		}

		/** Inventory slots all of it takes up. */
		int getSlots()
		{
			return need.isStacking() ? 1 : need.getQuantity();
		}

		/** Slots that are still empty. */
		int slotsStillNeeded()
		{
			return toTake == 0 || (need.isStacking() && carrying) ? 0 : need.isStacking() ? 1 : toTake;
		}
	}

	private final List<Line> lines = new ArrayList<>();

	/** @param carried what's in the inventory or worn @param owned the same and the bank together */
	Packing(Collection<Supply> gear, Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		Map<Integer, Supply> needs = new LinkedHashMap<>();
		gear.forEach(g -> g.addTo(needs));
		needs.forEach((id, need) -> lines.add(new Line(need, carried.getOrDefault(id, 0), owned.getOrDefault(id, 0))));
	}

	/** @param notes what the player has as notes, which can't be built with */
	Packing withNotes(Map<Integer, Integer> notes)
	{
		lines.forEach(l -> l.swap = l.getTakeNow() > 0 && l.away - notes.getOrDefault(l.need.getItemId(), 0) < l.getTakeNow());
		return this;
	}

	/** Whether a word in a name starts with what's typed. Nothing typed finds nothing, and spaces don't matter. */
	static boolean isFound(String name, String typed)
	{
		String start = squeezed(typed);
		String[] words = name.split(" ");
		return !start.isEmpty() && IntStream.range(0, words.length).anyMatch(i -> squeezed(String.join("", Arrays.copyOfRange(words, i, words.length))).startsWith(start));
	}

	private static String squeezed(String text)
	{
		return text == null ? "" : text.toLowerCase(Locale.ENGLISH).replace(" ", "");
	}

	/** Everything for this trip, whether or not it still has to be taken out. */
	List<Line> getLines()
	{
		return lines;
	}

	List<Integer> getItems()
	{
		return lines.stream().map(l -> l.need.getItemId()).collect(Collectors.toList());
	}

	/** With what a click takes out now in front, so one spot in the bank can be clicked until it's all out. What you have to type an amount for comes after the rest. @param wrong whether the Note switch has to be flipped first */
	List<Line> inOrder(Predicate<Line> wrong)
	{
		return lines.stream().sorted(Comparator.comparingInt(l -> rank(l, wrong.test(l)))).collect(Collectors.toList());
	}

	private static int rank(Line line, boolean wrong)
	{
		return line.getTakeNow() > 0 ? line.isSwap() ? 3 : wrong ? 2 : BankClicks.isTyped(line.getTakeNow()) ? 1 : 0 : line.isTaken() ? 5 : 4;
	}

	/** What can come out of the bank right now, even if other things still need buying. */
	List<Line> getToTake()
	{
		return lines.stream().filter(l -> l.getTakeNow() > 0).collect(Collectors.toList());
	}

	/** How many slots the player has to clear before the rest of it fits. */
	int getSlotsToClear(int empty)
	{
		return Math.max(0, lines.stream().mapToInt(Line::slotsStillNeeded).sum() - empty);
	}
}
