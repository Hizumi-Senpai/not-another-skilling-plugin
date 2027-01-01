package com.keida.nasp.sailing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** A place where boats are moored. */
public final class Dock
{
	/** About how far off a boat can be at a dock nobody has measured. */
	private static final int REACH = 8;
	private static final List<Dock> ALL = read();

	private final int id;
	private final int x;
	private final int y;
	private final int level;
	private final int gangplank;
	private final boolean shipwright;
	/** West, south, east and north, or null. */
	private final int[] area;
	private final int land;
	private final String name;

	private Dock(String[] parts)
	{
		id = Integer.parseInt(parts[0]);
		x = Integer.parseInt(parts[1]);
		y = Integer.parseInt(parts[2]);
		level = Integer.parseInt(parts[3]);
		gangplank = parts[4].equals("-") ? -1 : Integer.parseInt(parts[4]);
		shipwright = parts[5].equals("Y");
		area = parts[6].equals("-") ? null : Arrays.stream(parts[6].split(",")).mapToInt(Integer::parseInt).toArray();
		land = Integer.parseInt(parts[7]);
		name = parts[8];
	}

	private static List<Dock> read()
	{
		List<Dock> docks = new ArrayList<>();
		try (InputStream in = Dock.class.getResourceAsStream("/com/keida/nasp/docks.txt");
			BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
		{
			for (String line = lines.readLine(); line != null; line = lines.readLine())
			{
				if (!line.startsWith("#") && !line.isEmpty())
				{
					docks.add(new Dock(line.split(" ", 9)));
				}
			}
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
		return Collections.unmodifiableList(docks);
	}

	public static List<Dock> all()
	{
		return ALL;
	}

	/** @param id how the game numbers docks. @return null if there's no such dock, as for a boat that was lost. */
	public static Dock of(int id)
	{
		return ALL.stream().filter(d -> d.id == id).findFirst().orElse(null);
	}

	/** The dock closest to a tile, on any land or only on this one. @param land or -1 for any @return null if there's none */
	public static Dock closest(int x, int y, int land, int sailing)
	{
		return ALL.stream().filter(d -> d.level <= sailing && (land < 0 || d.land == land))
			.min(Comparator.comparingDouble(d -> Math.hypot(d.x - x, d.y - y))).orElse(null);
	}

	/** The Sailing level it takes to dock anywhere on this stretch of land. */
	static int levelFor(int land)
	{
		return ALL.stream().filter(d -> d.land == land).mapToInt(d -> d.level).min().orElse(1);
	}

	/** Where a boat can dock from: the furthest tiles west, south, east and north. */
	public int[] getArea()
	{
		return area == null ? new int[]{x - REACH, y - REACH, x + REACH, y + REACH} : area.clone();
	}

	/** Which stretch of land it's on. Anywhere on the same one can be walked to. */
	public int getLand()
	{
		return land;
	}

	public int getX()
	{
		return x;
	}

	public int getY()
	{
		return y;
	}

	/** How the game numbers it. */
	public int getId()
	{
		return id;
	}

	public int getLevel()
	{
		return level;
	}

	/** The gangplank to board by, or -1 if it isn't known. */
	public int getGangplank()
	{
		return gangplank;
	}

	/** Whether someone here can bring a boat over from anywhere. */
	public boolean hasShipwright()
	{
		return shipwright;
	}

	public String getName()
	{
		return name;
	}
}
