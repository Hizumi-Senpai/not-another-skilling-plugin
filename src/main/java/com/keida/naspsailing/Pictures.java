package com.keida.naspsailing;

import com.keida.naspsailing.sailing.Method;
import net.runelite.api.gameval.ItemID;

/** Which item's picture stands for what. */
final class Pictures
{
	private Pictures()
	{
	}

	static int of(Method method)
	{
		return method == Method.CHARTING ? ItemID.SAILING_CHARTING_SPYGLASS
			: method == Method.COURIERS ? ItemID.SAILING_CHARTING_DRINK_CRATE_PLATINUM_RUM
			: method == Method.SALVAGING ? ItemID.SAILING_LARGE_SHIPWRECK_SALVAGE
			: ItemID.SAILING_BT_TEMPOR_TANTRUM_RUM_SUPPLIES;
	}
}
