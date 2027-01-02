package com.keida.nasp;

import com.keida.nasp.sailing.Refit.Part;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Animation;
import net.runelite.api.Client;
import net.runelite.api.DynamicObject;
import net.runelite.api.GameObject;
import net.runelite.api.WorldEntity;
import net.runelite.api.WorldView;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;

/**
 * What's built on each of the player's boats besides the boat itself. The game only tells which spots are taken, so this looks around on
 * board and remembers it.
 */
@Singleton
class Fittings
{
	private static final String SAVED = "sailingFittings.";
	/** How the crystal extractor moves when there's something to harvest, from the Sailing plugin. */
	private static final int READY = 13177;
	private static final int HOOKS = 7;
	private static final int NETS = 4;
	/** The parts this is about, in the order they're saved in. */
	private static final Part[] PARTS = {Part.HOOK, Part.STATION, Part.CATCHER, Part.INOCULATION, Part.EXTRACTOR, Part.BRAZIER, Part.HOLD, Part.KEG, Part.CANNON, Part.NET};

	private final Client client;
	private final ConfigManager configManager;
	private final Map<Integer, String> saved = new HashMap<>();
	private volatile GameObject mote;
	private volatile GameObject station;
	private volatile GameObject hold;

	@Inject
	Fittings(Client client, ConfigManager configManager)
	{
		this.client = client;
		this.configManager = configManager;
	}

	/** For another account to read its own. */
	void reset()
	{
		saved.clear();
		clear();
	}

	/** The crystal extractor while there's a mote to harvest, or null. */
	GameObject getMote()
	{
		return mote;
	}

	/** Where to sort salvage on board, and the cargo hold, or null. */
	GameObject getStation()
	{
		return station;
	}

	GameObject getHold()
	{
		return hold;
	}

	private void clear()
	{
		mote = null;
		station = null;
		hold = null;
	}

	/** Looks around on board. Call once a tick on the client thread. @return whether something was built or taken down */
	boolean refresh()
	{
		clear();
		int slot = client.getVarbitValue(VarbitID.SAILING_LAST_PERSONAL_BOAT_BOARDED);
		WorldView boat = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldView();
		WorldEntity entity = boat == null || boat.isTopLevel() ? null : client.getTopLevelWorldView().worldEntities().byIndex(boat.getId());
		// Someone else's boat says nothing about the player's.
		if (slot <= 0 || entity == null || entity.getOwnerType() != WorldEntity.OWNER_TYPE_SELF_PLAYER || boat.getScene() == null)
		{
			return false;
		}
		List<GameObject> deck = Scenery.all(boat, o -> true);
		// The boat is still loading without its mast.
		if (deck.stream().noneMatch(o -> Deck.isMast(o.getId())))
		{
			return false;
		}
		mote = deck.stream().filter(Fittings::isReady).findFirst().orElse(null);
		station = first(deck, Part.STATION);
		hold = first(deck, Part.HOLD);
		List<Integer> hooks = deck.stream().map(o -> hook(o.getId())).filter(t -> t > 0).sorted(Comparator.reverseOrder()).collect(Collectors.toList());
		// Two fit on a sloop, and it's only as good as the one that's behind.
		int pair = deck.stream().anyMatch(o -> o.getId() >= ObjectID.SALVAGING_HOOK_LARGE_BRONZE && o.getId() <= ObjectID.SALVAGING_HOOK_LARGE_DRAGON_B) ? 1 : 0;
		String now = (hooks.size() > pair ? hooks.get(pair) : 0) + "," + Arrays.stream(PARTS).skip(1)
			.map(p -> String.valueOf(deck.stream().mapToInt(o -> tier(p, o.getId())).max().orElse(0))).collect(Collectors.joining(","));
		if (now.equals(load(slot)))
		{
			return false;
		}
		saved.put(slot, now);
		configManager.setRSProfileConfiguration(NaspConfig.GROUP, SAVED + slot, now);
		return true;
	}

	private static GameObject first(List<GameObject> deck, Part part)
	{
		return deck.stream().filter(o -> tier(part, o.getId()) > 0).findFirst().orElse(null);
	}

	/** A boat's parts in the order of {@link Part}, with only these filled in: -1 for what we haven't seen, and 0 for what isn't there. */
	int[] read(int slot)
	{
		int[] parts = new int[Part.values().length];
		String[] tiers = load(slot).split(",");
		for (int i = 0; i < PARTS.length; i++)
		{
			parts[PARTS[i].ordinal()] = tiers.length == PARTS.length && tiers[i].matches("\\d") ? Integer.parseInt(tiers[i]) : -1;
		}
		return parts;
	}

	private String load(int slot)
	{
		return saved.computeIfAbsent(slot, s ->
		{
			String before = configManager.getRSProfileConfiguration(NaspConfig.GROUP, SAVED + s);
			return before == null ? "" : before;
		});
	}

	private static boolean isReady(GameObject object)
	{
		if (object.getId() != ObjectID.SAILING_CRYSTAL_EXTRACTOR_ACTIVATED || !(object.getRenderable() instanceof DynamicObject))
		{
			return false;
		}
		Animation moving = ((DynamicObject) object.getRenderable()).getAnimation();
		return moving != null && moving.getId() == READY;
	}

	/** How good a salvaging hook this is, from 1 for bronze, or 0 if it isn't one. On a sloop each comes in two shapes. */
	static int hook(int id)
	{
		return id >= ObjectID.SALVAGING_HOOK_LARGE_BRONZE && id <= ObjectID.SALVAGING_HOOK_LARGE_DRAGON_B ? (id - ObjectID.SALVAGING_HOOK_LARGE_BRONZE) / 2 + 1
			: id >= ObjectID.SALVAGING_HOOK_RAFT_BRONZE && id <= ObjectID.SALVAGING_HOOK_DRAGON ? (id - ObjectID.SALVAGING_HOOK_RAFT_BRONZE) % HOOKS + 1 : 0;
	}

	static int tier(Part part, int id)
	{
		if (part == Part.HOLD)
		{
			return Cargo.tier(id);
		}
		if (id >= ObjectID.SAILING_BRONZE_CANNON && id <= ObjectID.SAILING_DRAGON_CANNON)
		{
			return part == Part.CANNON ? id - ObjectID.SAILING_BRONZE_CANNON + 1 : 0;
		}
		if (id >= ObjectID.SAILING_ROPE_TRAWLING_NET && id <= ObjectID.SAILING_COTTON_TRAWLING_NET_3X8_PORT)
		{
			return part == Part.NET ? (id - ObjectID.SAILING_ROPE_TRAWLING_NET) % NETS + 1 : 0;
		}
		if (id >= ObjectID.SAILING_KEG_EMPTY && id <= ObjectID.SAILING_KEG_HORIZONS_LURE)
		{
			return part == Part.KEG ? 1 : 0;
		}
		switch (id)
		{
			case ObjectID.SAILING_SALVAGING_STATION_2X5A:
			case ObjectID.SAILING_SALVAGING_STATION_2X5B:
			case ObjectID.SAILING_SALVAGING_STATION_3X8:
				return part == Part.STATION ? 1 : 0;
			case ObjectID.SAILING_WIND_CATCHER_ACTIVATED:
			case ObjectID.SAILING_WIND_CATCHER_DEACTIVATED:
				return part == Part.CATCHER ? 1 : 0;
			case ObjectID.SAILING_GALE_CATCHER_ACTIVATED:
			case ObjectID.SAILING_GALE_CATCHER_DEACTIVATED:
				return part == Part.CATCHER ? 2 : 0;
			case ObjectID.SAILING_FACILITY_2X5_INOCULATION_STATION:
			case ObjectID.SAILING_FACILITY_2X5_INOCULATION_STATION_NOOP:
			case ObjectID.SAILING_FACILITY_3X8_INOCULATION_STATION:
				return part == Part.INOCULATION ? 1 : 0;
			case ObjectID.SAILING_CRYSTAL_EXTRACTOR_ACTIVATED:
			case ObjectID.SAILING_CRYSTAL_EXTRACTOR_DEACTIVATED:
				return part == Part.EXTRACTOR ? 1 : 0;
			case ObjectID.SAILING_BOAT_1X3_ETERNAL_BRAZIER:
			case ObjectID.SAILING_BOAT_SKIFF_ETERNAL_BRAZIER:
			case ObjectID.SAILING_BOAT_SLOOP_ETERNAL_BRAZIER:
				return part == Part.BRAZIER ? 1 : 0;
			default:
				return 0;
		}
	}
}
