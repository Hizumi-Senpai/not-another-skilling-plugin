package com.keida.nasp;

import com.keida.nasp.sailing.Courier;
import com.keida.nasp.sailing.Port;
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
import net.runelite.api.Client;
import net.runelite.api.gameval.DBTableID;

/** Reads the courier tasks from the game's own tables, the way the Port Tasks plugin does (BSD 2-Clause). */
final class CourierReader
{
	private CourierReader()
	{
	}

	static List<Courier> read(Client client)
	{
		Map<Integer, Integer> xp = rewards();
		List<Courier> tasks = new ArrayList<>();
		for (int row : client.getDBTableRows(DBTableID.PortTask.ID))
		{
			Port board = port(client, row, DBTableID.PortTask.COL_STARTING_PORT);
			Port from = port(client, row, DBTableID.PortTask.COL_CARGO_PORT);
			Port to = port(client, row, DBTableID.PortTask.COL_ENDING_PORT);
			Object id = field(client, row, DBTableID.PortTask.COL_TASK_ID, 0);
			Object level = field(client, row, DBTableID.PortTask.COL_LEVEL_REQUIRED, 0);
			Object name = field(client, row, DBTableID.PortTask.COL_NAME, 0);
			Object crates = field(client, row, DBTableID.PortTask.COL_CARGO, 1);
			Object item = field(client, row, DBTableID.PortTask.COL_CARGO, 0);
			// A bounty comes back to where it started, and quests use ports of their own.
			if (board == null || from == null || to == null || from == to || !xp.containsKey(row)
				|| !(id instanceof Integer) || !(level instanceof Integer) || !(name instanceof String))
			{
				continue;
			}
			tasks.add(new Courier(row, (Integer) id, (String) name, (Integer) level, board, from, to,
				crates instanceof Integer && (Integer) crates > 0 ? (Integer) crates : 1, xp.get(row), item instanceof Integer ? (Integer) item : -1));
		}
		return tasks;
	}

	private static Port port(Client client, int row, int column)
	{
		Object port = field(client, row, column, 0);
		return port instanceof Integer ? Port.fromRow((Integer) port) : null;
	}

	/** @param part which one, for a column that holds more than one thing */
	private static Object field(Client client, int row, int column, int part)
	{
		Object[] values = client.getDBTableField(row, column, part);
		return values == null || values.length == 0 ? null : values[0];
	}

	private static Map<Integer, Integer> rewards()
	{
		Map<Integer, Integer> xp = new HashMap<>();
		try (InputStream in = CourierReader.class.getResourceAsStream("port-task-xp.txt");
			BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
		{
			for (String line = lines.readLine(); line != null; line = lines.readLine())
			{
				if (!line.startsWith("#") && !line.isEmpty())
				{
					String[] parts = line.split(" ");
					xp.put(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
				}
			}
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
		return xp;
	}
}
