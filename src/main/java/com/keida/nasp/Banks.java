package com.keida.nasp;

import com.keida.nasp.core.Slot;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Places to stop before a run. Tiles are from Shortest Path's bank list (BSD 2-Clause). */
final class Banks
{
	private static final String KIND = "BANK";

	/** Has both the Exchange and a bank, so it's the place to go when supplies are short. */
	static final Slot EXCHANGE = bank("Grand Exchange", 3167, 3489);

	/** Inside, so only for who can get in. */
	static final Slot GUILD = bank("Farming Guild bank", 1253, 3741);

	/** Where Sailing goes too. The ones that take a quest are in places that take the same quest. Shortest Path picks the quickest one. */
	private static final List<Slot> COMMON = Collections.unmodifiableList(Arrays.asList(
		EXCHANGE,
		bank("Varrock west bank", 3185, 3436),
		bank("Varrock east bank", 3253, 3420),
		bank("Falador east bank", 3013, 3355),
		bank("Falador west bank", 2946, 3368),
		bank("Edgeville bank", 3094, 3491),
		bank("Draynor bank", 3092, 3243),
		bank("Al Kharid bank", 3269, 3167),
		bank("Seers' Village bank", 2724, 3493),
		bank("Catherby bank", 2809, 3441),
		bank("Ardougne south bank", 2655, 3283),
		bank("Castle Wars bank", 2443, 3083),
		bank("Ferox Enclave bank", 3130, 3631),
		bank("Hosidius bank", 1748, 3599),
		bank("Fortis west bank", 1647, 3118),
		bank("Fortis east bank", 1780, 3094),
		bank("Tal Teklan bank", 1243, 3121),
		bank("Quetzacalli Gorge bank", 1519, 3229),
		bank("Auburnvale bank", 1416, 3350),
		bank("Nemus Retreat bank", 1387, 3309),
		bank("Aldarin bank", 1399, 2925),
		bank("Mistrock bank", 1380, 2866)));

	/** Every bank a farming run can start at. All of them are on the ground floor. */
	static final List<Slot> ALL = Collections.unmodifiableList(Stream.concat(COMMON.stream(), Stream.of(
		bank("Ardougne north bank", 2618, 3332),
		bank("Yanille bank", 2613, 3092),
		bank("Port Khazard bank", 2661, 3162),
		bank("Shantay Pass bank", 3308, 3120),
		bank("Nardah bank", 3427, 2891),
		bank("Canifis bank", 3512, 3480),
		bank("Arceuus bank", 1635, 3744),
		bank("Shayzien bank", 1488, 3592),
		bank("Port Piscarilius bank", 1804, 3790),
		bank("Mount Karuulm bank", 1324, 3824),
		GUILD)).collect(Collectors.toList()));

	/** Those and one that only sailors get to. */
	static final List<Slot> SAILOR = Collections.unmodifiableList(Stream.concat(COMMON.stream(), Stream.of(bank("The Pandemonium bank", 3038, 3000))).collect(Collectors.toList()));

	/** Those and the one on Fossil Island, for who has built it. */
	static final List<Slot> ISLAND = Collections.unmodifiableList(Stream.concat(ALL.stream(), Stream.of(bank("Fossil Island bank", 3741, 3805))).collect(Collectors.toList()));

	private Banks()
	{
	}

	private static Slot bank(String name, int x, int y)
	{
		return new Slot("bank." + name, name, KIND, 1, x, y);
	}
}
