package com.keida.nasp.sailing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.gameval.ObjectID;

/**
 * Ports with a ledger table for courier tasks. Table rows and objects are from the Port Tasks plugin, and the tile where
 * you step ashore and the level are from Shortest Path (both BSD 2-Clause).
 */
public enum Port
{
	MUSA_POINT(8590, "Musa Point", 10, ObjectID.PORT_TASK_BOARD_MUSA_POINT, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_MUSA_POINT, 2960, 3146),
	PORT_SARIM(8587, "Port Sarim", 1, ObjectID.PORT_TASK_BOARD_PORT_SARIM, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_PORT_SARIM, 3050, 3193),
	PANDEMONIUM(8588, "The Pandemonium", 1, ObjectID.PORT_TASK_BOARD_PANDEMONIUM, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_PANDEMONIUM, 3069, 2987),
	ENTRANA(8599, "Entrana", 36, -1, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_ENTRANA, 2878, 3336),
	RUINS_OF_UNKAH(8606, "Ruins of Unkah", 48, ObjectID.PORT_TASK_BOARD_RUINS_OF_UNKAH, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_RUINS_OF_UNKAH, 3145, 2825),
	RED_ROCK(8609, "Red Rock", 52, ObjectID.PORT_TASK_BOARD_RED_ROCK, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_RED_ROCK, 2808, 2509),
	ARDOUGNE(8596, "Ardougne", 28, ObjectID.PORT_TASK_BOARD_ARDOUGNE, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_ARDOUGNE, 2671, 3266),
	BRIMHAVEN(8595, "Brimhaven", 25, ObjectID.PORT_TASK_BOARD_BRIMHAVEN, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_BRIMHAVEN, 2760, 3230),
	CATHERBY(8593, "Catherby", 20, ObjectID.PORT_TASK_BOARD_CATHERBY, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_CATHERBY, 2796, 3413),
	PORT_KHAZARD(8597, "Port Khazard", 30, ObjectID.PORT_TASK_BOARD_PORT_KHAZARD, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_PORT_KHAZARD, 2685, 3162),
	CORSAIR_COVE(8601, "Corsair Cove", 40, ObjectID.PORT_TASK_BOARD_CORSAIR_COVE, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_CORSAIR_COVE, 2579, 2844),
	DEEPFIN_POINT(8613, "Deepfin Point", 67, ObjectID.PORT_TASK_BOARD_DEEPFIN_POINT, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_DEEPFIN_POINT, 1923, 2759),
	SUNSET_COAST(8603, "Sunset Coast", 44, -1, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_SUNSET_COAST, 1513, 2974),
	ALDARIN(8605, "Aldarin", 46, ObjectID.PORT_TASK_BOARD_ALDARIN, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_ALDARIN, 1452, 2969),
	SUMMER_SHORE(8604, "The Summer Shore", 45, ObjectID.PORT_TASK_BOARD_THE_SUMMER_SHORE, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_THE_SUMMER_SHORE, 3174, 2368),
	VOID_KNIGHTS_OUTPOST(8607, "Void Knights' Outpost", 50, ObjectID.PORT_TASK_BOARD_VOID_KNIGHTS_OUTPOST, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_VOID_KNIGHTS_OUTPOST, 2651, 2677),
	PORT_TYRAS(8612, "Port Tyras", 66, ObjectID.PORT_TASK_BOARD_PORT_TYRAS, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_PORT_TYRAS, 2144, 3121),
	PORT_ROBERTS(8608, "Port Roberts", 50, ObjectID.PORT_TASK_BOARD_PORT_ROBERTS, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_PORT_ROBERTS, 1862, 3307),
	LANDS_END(8589, "Land's End", 5, ObjectID.PORT_TASK_BOARD_LANDS_END, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_LANDS_END, 1506, 3403),
	HOSIDIUS(8591, "Hosidius", 5, -1, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_HOSIDIUS, 1726, 3453),
	CIVITAS_ILLA_FORTIS(8600, "Civitas illa Fortis", 38, ObjectID.PORT_TASK_BOARD_CIVITAS_ILLA_FORTIS, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_CIVITAS_ILLA_FORTIS, 1776, 3142),
	PORT_PISCARILIUS(8594, "Port Piscarilius", 15, ObjectID.PORT_TASK_BOARD_PORT_PISCARILIUS, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_PORT_PISCARILIUS, 1845, 3688),
	CAIRN_ISLE(8602, "Cairn Isle", 42, -1, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_CAIRN_ISLE, 2751, 2952),
	PRIFDDINAS(8616, "Prifddinas", 70, ObjectID.PORT_TASK_BOARD_PRIFDDINAS, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_PRIFDDINAS, 2158, 3325),
	PISCATORIS(8617, "Piscatoris", 75, -1, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_PISCATORIS, 2305, 3689),
	LUNAR_ISLE(8618, "Lunar Isle", 76, ObjectID.PORT_TASK_BOARD_LUNAR_ISLE, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_LUNAR_ISLE, 2151, 3881),
	RELLEKKA(8610, "Rellekka", 62, ObjectID.PORT_TASK_BOARD_RELLEKKA, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_RELLEKKA, 2630, 3704),
	JATIZSO(8614, "Jatizso", 68, -1, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_JATIZSO, 2412, 3781),
	ETCETERIA(8611, "Etceteria", 65, ObjectID.PORT_TASK_BOARD_ETCETERIA, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_ETCETERIA, 2613, 3841),
	NEITIZNOT(8615, "Neitiznot", 68, -1, ObjectID.DOCK_LOADING_BAY_LEDGER_TABLE_NEITIZNOT, 2310, 3782);

	/** Paths between ports are about this much longer than a straight line. */
	private static final double DETOUR = 1.45;
	private static final int SHORT = 5;
	private static final Map<Integer, Port> BY_ROW = new HashMap<>();
	private static final Map<String, Integer> DISTANCES = new HashMap<>();

	static
	{
		for (Port port : values())
		{
			BY_ROW.put(port.row, port);
		}
		try (InputStream in = Port.class.getResourceAsStream("/com/keida/nasp/port-distances.txt");
			BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
		{
			for (String line = lines.readLine(); line != null; line = lines.readLine())
			{
				if (!line.startsWith("#") && !line.isEmpty())
				{
					String[] parts = line.split(" ");
					DISTANCES.put(parts[0] + " " + parts[1], Integer.parseInt(parts[2]));
				}
			}
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	private final int row;
	private final String label;
	private final int level;
	private final int board;
	private final int ledger;
	private final int x;
	private final int y;

	/**
	 * @param row the game's table row for this port
	 * @param board the notice board, or -1 if there isn't one
	 * @param ledger the table crates come from and go to
	 */
	Port(int row, String label, int level, int board, int ledger, int x, int y)
	{
		this.row = row;
		this.label = label;
		this.level = level;
		this.board = board;
		this.ledger = ledger;
		this.x = x;
		this.y = y;
	}

	/** @return null if the row isn't a port with a ledger table */
	public static Port fromRow(int row)
	{
		return BY_ROW.get(row);
	}

	/** Tiles by sea to another port. */
	public int distanceTo(Port other)
	{
		if (this == other)
		{
			return 0;
		}
		Integer measured = DISTANCES.getOrDefault(name() + " " + other.name(), DISTANCES.get(other.name() + " " + name()));
		return measured != null ? measured : (int) (Math.hypot(x - other.x, y - other.y) * DETOUR);
	}

	/** A few letters that fit on an item, such as "Sarim" for Port Sarim. */
	public String getShortName()
	{
		if (this == PORT_PISCARILIUS)
		{
			// Piscatoris would look the same.
			return "P. Pis";
		}
		String name = label.replaceFirst("^(The |Port |Ruins of )", "").replace("'", "").split(" ")[0];
		return name.substring(0, Math.min(SHORT, name.length()));
	}

	public String getLabel()
	{
		return label;
	}

	public int getLevel()
	{
		return level;
	}

	public boolean hasBoard()
	{
		return board != -1;
	}

	public int getBoard()
	{
		return board;
	}

	public int getLedger()
	{
		return ledger;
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
