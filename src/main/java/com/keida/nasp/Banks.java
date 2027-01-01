package com.keida.nasp;

import com.keida.nasp.core.Slot;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;

/** Places to stop before a run. Tiles are from Shortest Path's bank list (BSD 2-Clause). */
final class Banks
{
	private static final String KIND = "BANK";
	/** How close a bank has to be to count as where the player is. */
	private static final int HERE = 8;

	/** Has both the Exchange and a bank, so it's the place to go when supplies are short. */
	static final Slot EXCHANGE = bank("Grand Exchange", 3167, 3489);

	/** Inside, so only for who can get in. */
	static final Slot GUILD = bank("Farming Guild bank", 1253, 3741);

	/** Common banks. The ones that take a quest are in places that take the same quest. Shortest Path picks the quickest one. */
	static final List<Slot> ALL = Collections.unmodifiableList(Arrays.asList(
		EXCHANGE,
		bank("Varrock west bank", 3185, 3436),
		bank("Varrock east bank", 3253, 3420),
		bank("Falador east bank", 3013, 3355),
		bank("Falador west bank", 2946, 3368),
		bank("Edgeville bank", 3094, 3491),
		bank("Draynor bank", 3092, 3243),
		bank("Al Kharid bank", 3269, 3167),
		bank("Lumbridge bank", 3208, 3220, 2),
		bank("Kourend Castle bank", 1610, 3681, 2),
		bank("Gnome Stronghold bank", 2445, 3424, 1),
		bank("Seers' Village bank", 2724, 3493),
		bank("Catherby bank", 2809, 3441),
		bank("Ardougne south bank", 2655, 3283),
		bank("Ardougne north bank", 2618, 3332),
		bank("Yanille bank", 2613, 3092),
		bank("Port Khazard bank", 2661, 3162),
		bank("Castle Wars bank", 2443, 3083),
		bank("Shantay Pass bank", 3308, 3120),
		bank("Nardah bank", 3427, 2891),
		bank("Canifis bank", 3512, 3480),
		bank("Ferox Enclave bank", 3130, 3631),
		bank("Hosidius bank", 1748, 3599),
		bank("Arceuus bank", 1635, 3744),
		bank("Shayzien bank", 1488, 3592),
		bank("Port Piscarilius bank", 1804, 3790),
		bank("Mount Karuulm bank", 1324, 3824),
		bank("Fortis west bank", 1647, 3118),
		bank("Fortis east bank", 1780, 3094),
		bank("Tal Teklan bank", 1243, 3121),
		bank("Quetzacalli Gorge bank", 1519, 3229),
		bank("Auburnvale bank", 1416, 3350),
		bank("Nemus Retreat bank", 1387, 3309),
		bank("Aldarin bank", 1399, 2925),
		bank("Mistrock bank", 1380, 2866),
		GUILD));

	/** The ones on the ground and one that only sailors get to. Not the one in the guild, which takes Farming levels. */
	static final List<Slot> SAILOR = Collections.unmodifiableList(Stream.concat(ALL.stream().filter(b -> b != GUILD && b.getFloor() == 0), Stream.of(bank("The Pandemonium bank", 3038, 3000))).collect(Collectors.toList()));

	/** Those and the one on Fossil Island, for who has built it. */
	static final List<Slot> ISLAND = Collections.unmodifiableList(Stream.concat(ALL.stream(), Stream.of(bank("Fossil Island bank", 3741, 3805))).collect(Collectors.toList()));

	private Banks()
	{
	}

	/** Where to go: the bank the player is standing at if there is one, or else any of these. */
	static List<Slot> from(Client client, List<Slot> banks)
	{
		WorldPoint at = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldLocation();
		boolean here = at != null && banks.stream().noneMatch(b -> WayFinder.tile(b).distanceTo(at) <= HERE)
			&& (Scenery.findTeller(client, at, HERE, "Bank") != null || Scenery.findBank(client, at, HERE) != null);
		return here ? List.of(bank("The bank here", at.getX(), at.getY(), at.getPlane())) : banks;
	}

	private static Slot bank(String name, int x, int y)
	{
		return bank(name, x, y, 0);
	}

	private static Slot bank(String name, int x, int y, int floor)
	{
		return new Slot("bank." + name, name, KIND, 1, new int[]{x, y, floor});
	}
}
