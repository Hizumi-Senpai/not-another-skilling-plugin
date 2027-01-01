package com.keida.nasp;

import com.keida.nasp.core.Lines;
import com.keida.nasp.core.Need;
import com.keida.nasp.core.Slot;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarbitID;

/** Places to stop before a run. */
final class Banks
{
	private static final String KIND = "BANK";
	/** How close a bank has to be to count as where the player is. */
	private static final int HERE = 8;

	/** Every bank, whether the player can get there or not. */
	static final List<Slot> ALL = Lines.of("banks.txt").stream().map(l -> l.split(" ", 5)).map(f -> new Slot("bank." + f[4], f[4], KIND, 1,
		new int[]{Integer.parseInt(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2])}, needs(f[3])))
		.collect(Collectors.toUnmodifiableList());

	/** Has both the Exchange and a bank, so it's the place to go when supplies are short. */
	static final Slot EXCHANGE = named("Grand Exchange");

	/** Inside, so only for who can get in. */
	static final Slot GUILD = named("Farming Guild bank");

	/** The player has to build this one. */
	private static final Slot ISLAND = new Slot("bank.Fossil Island bank", "Fossil Island bank", KIND, 1, 3741, 3805);

	private Banks()
	{
	}

	/** "-", "FISHING:68" or the name of a quest. */
	private static Need[] needs(String text)
	{
		String[] level = text.split(":");
		return text.equals("-") ? new Need[0] : new Need[]{level.length > 1 ? Need.level(Skill.valueOf(level[0]), Integer.parseInt(level[1])) : Need.quest(Quest.valueOf(text))};
	}

	private static boolean isMet(Client client, Need need)
	{
		return need.getQuest() != null ? need.getQuest().getState(client) == QuestState.FINISHED : client.getRealSkillLevel(need.getSkill()) >= need.getLevel();
	}

	private static Slot named(String name)
	{
		return ALL.stream().filter(b -> b.getPlace().equals(name)).findFirst().orElseThrow();
	}

	/** Every bank the player has the quest or level for. Shortest Path picks the quickest one. */
	static List<Slot> open(Client client)
	{
		List<Slot> open = ALL.stream().filter(b -> b.getNeeds().stream().allMatch(n -> isMet(client, n))).collect(Collectors.toCollection(ArrayList::new));
		if (client.getVarbitValue(VarbitID.FOSSIL_BANK) > 0)
		{
			open.add(ISLAND);
		}
		return open;
	}

	/** For who's sailing: the ones on the ground, but not the one in the guild, which takes Farming levels. */
	static List<Slot> forSailors(Client client)
	{
		return open(client).stream().filter(b -> b != GUILD && b.getFloor() == 0).collect(Collectors.toList());
	}

	/** Where to go: the bank the player is standing at if there is one, or else any that's open. */
	static List<Slot> from(Client client)
	{
		WorldPoint at = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldLocation();
		List<Slot> open = open(client);
		boolean here = at != null && open.stream().noneMatch(b -> WayFinder.tile(b).distanceTo(at) <= HERE)
			&& (Scenery.findTeller(client, at, HERE, "Bank") != null || Scenery.findBank(client, at, HERE) != null);
		return here ? List.of(new Slot("bank.here", "The bank here", KIND, 1, new int[]{at.getX(), at.getY(), at.getPlane()})) : open;
	}
}
