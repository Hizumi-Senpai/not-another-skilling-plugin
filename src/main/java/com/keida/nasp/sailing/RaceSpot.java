package com.keida.nasp.sailing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Something to do or pass in a Barracuda Trial. The letters are explained in trials.txt. */
public final class RaceSpot
{
	public static final char CRATE = 'S';
	public static final char RUM = 'R';
	public static final char DELIVERY = 'D';
	public static final char TOADS = 'T';
	public static final char ROCK = 'P';
	public static final char PORTAL = 'I';
	public static final char EXIT = 'O';
	public static final char GUST = 'W';
	public static final char HINT = 'H';
	private static final Map<String, List<RaceSpot>> ROUTES = read();

	private final char kind;
	private final int number;
	private final int x;
	private final int y;

	private RaceSpot(char kind, int number, int x, int y)
	{
		this.kind = kind;
		this.number = number;
		this.x = x;
		this.y = y;
	}

	private static Map<String, List<RaceSpot>> read()
	{
		Map<String, List<RaceSpot>> routes = new HashMap<>();
		try (InputStream in = RaceSpot.class.getResourceAsStream("/com/keida/nasp/trials.txt");
			BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
		{
			List<RaceSpot> route = List.of();
			for (String line = lines.readLine(); line != null; line = lines.readLine())
			{
				if (line.startsWith("= "))
				{
					route = new ArrayList<>();
					routes.put(line.substring(2), route);
				}
				else if (!line.startsWith("#") && !line.isEmpty())
				{
					String[] parts = line.split(" ");
					int number = parts[0].length() > 1 ? Integer.parseInt(parts[0].substring(1)) : 0;
					route.add(new RaceSpot(line.charAt(0), number, Integer.parseInt(parts[1]), Integer.parseInt(parts[2])));
				}
			}
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
		return routes;
	}

	/** @param rank 1 for Swordfish, 2 for Shark, 3 for Marlin */
	public static List<RaceSpot> route(Method trial, int rank)
	{
		return ROUTES.getOrDefault(trial + " " + rank, List.of());
	}

	/** Whether it only helps on the way to something else. */
	public boolean isHelper()
	{
		return kind == HINT || kind == GUST || kind == EXIT;
	}

	/** How many tiles away is close enough. */
	public int getReach()
	{
		return kind == CRATE || kind == GUST ? 2 : kind == PORTAL ? 1 : kind == ROCK ? 11 : 9;
	}

	/** Tiles from here to somewhere, counting a diagonal as one. */
	public int distanceTo(int toX, int toY)
	{
		return Math.max(Math.abs(x - toX), Math.abs(y - toY));
	}

	public char getKind()
	{
		return kind;
	}

	/** Which rock it is. */
	public int getNumber()
	{
		return number;
	}

	public int getX()
	{
		return x;
	}

	public int getY()
	{
		return y;
	}
}
