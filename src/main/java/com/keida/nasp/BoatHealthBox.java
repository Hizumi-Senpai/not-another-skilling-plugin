package com.keida.nasp;

import com.keida.nasp.sailing.RepairKit;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** Warns that the boat could sink, and what to do about it. Only there while it's low. */
class BoatHealthBox extends OverlayPanel
{
	private final SailingGuide guide;
	private final NaspConfig config;

	@Inject
	BoatHealthBox(NaspPlugin plugin, SailingGuide guide, NaspConfig config)
	{
		super(plugin);
		this.guide = guide;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		BoatHealth health = guide.getHealth();
		if (!config.sailHealth() || !guide.isAboard() || !health.isHurt())
		{
			return null;
		}
		panelComponent.getChildren().add(TitleComponent.builder().text("Boat health " + health.getLabel()).color(Ui.RED).build());
		RepairKit kit = health.getKit();
		panelComponent.getChildren().add(LineComponent.builder().left(kit != null ? "Click your " + kit.getName() + " to mend it"
			: "No repair kits on you. Steer clear of rapids and get some before you go far").leftColor(Sign.GOLD).build());
		return super.render(graphics);
	}
}
