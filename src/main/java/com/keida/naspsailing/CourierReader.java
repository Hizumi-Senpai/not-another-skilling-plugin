package com.keida.naspsailing;

import com.keida.naspsailing.core.Lines;
import com.keida.naspsailing.sailing.Bounty;
import com.keida.naspsailing.sailing.Courier;
import com.keida.naspsailing.sailing.Port;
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

	/** Bounties are in the same table, and come back to where they started. */
	static List<Bounty> readBounties(Client client)
	{
		Map<Integer, Integer> xp = rewards();
		List<Bounty> bounties = new ArrayList<>();
		for (int row : client.getDBTableRows(DBTableID.PortTask.ID))
		{
			Port port = port(client, row, DBTableID.PortTask.COL_ENDING_PORT);
			int alive = number(client, row, DBTableID.PortTask.COL_BOUNTY_TARGET_ALIVE);
			Object name = field(client, row, DBTableID.PortTask.COL_NAME, 0);
			if (port != null && alive > 0 && name instanceof String)
			{
				bounties.add(new Bounty(row, number(client, row, DBTableID.PortTask.COL_TASK_ID), (String) name, number(client, row, DBTableID.PortTask.COL_LEVEL_REQUIRED), port,
					number(client, row, DBTableID.PortTask.COL_BOUNTY_OBJECT_AMOUNT), alive, number(client, row, DBTableID.PortTask.COL_BOUNTY_TARGET_DEAD), xp.getOrDefault(row, 0)));
			}
		}
		return bounties;
	}

	private static int number(Client client, int row, int column)
	{
		Object value = field(client, row, column, 0);
		return value instanceof Integer ? (Integer) value : 0;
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
		for (String line : Lines.of("port-task-xp.txt"))
		{
			String[] parts = line.split(" ");
			xp.put(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
		}
		return xp;
	}
}
