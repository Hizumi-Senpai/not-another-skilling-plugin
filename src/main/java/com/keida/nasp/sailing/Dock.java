package com.keida.nasp.sailing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A place where boats are moored. */
public final class Dock
{
	private static final List<Dock> ALL = read();

	private final int id;
	private final int x;
	private final int y;
	private final int level;
	private final int gangplank;
	private final boolean shipwright;
	private final String name;

	private Dock(String[] parts)
	{
		id = Integer.parseInt(parts[0]);
		x = Integer.parseInt(parts[1]);
		y = Integer.parseInt(parts[2]);
		level = Integer.parseInt(parts[3]);
		gangplank = parts[4].equals("-") ? -1 : Integer.parseInt(parts[4]);
		shipwright = parts[5].equals("Y");
		name = parts[6];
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
					docks.add(new Dock(line.split(" ", 7)));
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

	public int getX()
	{
		return x;
	}

	public int getY()
	{
		return y;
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
