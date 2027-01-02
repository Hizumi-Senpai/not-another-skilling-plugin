package com.keida.naspsailing;

import com.keida.naspsailing.sailing.RepairKit;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;

/** Warns that the boat could sink, and what to do about it. Only there while it's low. */
class BoatHealthBox extends SignBox
{
	private final SailingGuide guide;
	private final SailingConfig config;

	@Inject
	BoatHealthBox(NaspSailingPlugin plugin, SailingGuide guide, SailingConfig config)
	{
		super(plugin);
		this.guide = guide;
		this.config = config;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		BoatHealth health = guide.getHealth();
		if (!config.sailHealth() || !guide.isAboard() || !health.isHurt())
		{
			return null;
		}
		RepairKit kit = health.getKit();
		line(kit != null ? "Click your " + kit.getName() + " to mend it" : "No repair kits on you. Steer clear of rapids and get some before you go far", Sign.GOLD);
		return draw(graphics, "Boat health " + health.getLabel(), Ui.RED);
	}
}
