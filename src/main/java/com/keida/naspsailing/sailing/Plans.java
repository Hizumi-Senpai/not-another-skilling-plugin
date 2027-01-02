package com.keida.naspsailing.sailing;

import com.keida.naspsailing.core.Lines;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Plans for a part that are in a lockbox on one island, with the key to it buried on another. */
public final class Plans
{
	private static final List<Plans> ALL = Lines.of("plans.txt").stream().map(Plans::new).collect(Collectors.toList());

	/** The variables that say they've been read and the box has been opened, the plans, the key, the box and where that is, and where to dig. */
	private final int[] numbers;
	private final String island;
	private final String spot;

	private Plans(String line)
	{
		String[] halves = line.split(" \\| ");
		String[] parts = halves[0].split(" ", 10);
		numbers = Arrays.stream(parts).limit(9).mapToInt(Integer::parseInt).toArray();
		island = parts[9];
		spot = halves[1];
	}

	/** @param found the variable that's 1 once they've been read */
	public static Plans of(int found)
	{
		return ALL.stream().filter(p -> p.numbers[0] == found).findFirst().orElse(null);
	}

	public static Stream<Integer> items()
	{
		return ALL.stream().flatMap(p -> Stream.of(p.getItem(), p.getKey()));
	}

	/** The variable that's 1 once the box is open. */
	public int getOpened()
	{
		return numbers[1];
	}

	public int getItem()
	{
		return numbers[2];
	}

	public int getKey()
	{
		return numbers[3];
	}

	/** The box that's still locked. */
	public int getBox()
	{
		return numbers[4];
	}

	public int getBoxX()
	{
		return numbers[5];
	}

	public int getBoxY()
	{
		return numbers[6];
	}

	public int getDigX()
	{
		return numbers[7];
	}

	public int getDigY()
	{
		return numbers[8];
	}

	/** Where the key is buried, and where on that island. */
	public String getIsland()
	{
		return island;
	}

	public String getSpot()
	{
		return spot;
	}
}
