package com.keida.naspsailing;

import java.time.temporal.ChronoUnit;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Constants;
import net.runelite.api.events.ChatMessage;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;
import net.runelite.client.ui.overlay.infobox.Timer;

/** Counts down the burst of speed after trimming the sails or releasing a wind mote. */
@Singleton
class SpeedBoost
{
	/** Both of the messages for it end this way. */
	private static final String MESSAGE = "for a burst of speed!";
	/** The game's own picture for trimming the sails. */
	private static final int TRIM_SPRITE = 7075;

	/** How long it lasts in ticks by what the mast is made of, plain wood first. From the OSRS Wiki. */
	private static final int[] TICKS = {20, 22, 24, 27, 30, 33, 36};
	private static final int MAHOGANY = 3;
	private static final int MAHOGANY_RAFT_TICKS = 26;

	private final InfoBoxManager infoBoxes;
	private final SpriteManager sprites;
	private final SailingConfig config;
	private final SailingGuide guide;
	private final Deck deck;
	private Timer timer;

	@Inject
	SpeedBoost(InfoBoxManager infoBoxes, SpriteManager sprites, SailingConfig config, SailingGuide guide, Deck deck)
	{
		this.infoBoxes = infoBoxes;
		this.sprites = sprites;
		this.config = config;
		this.guide = guide;
		this.deck = deck;
	}

	void onChat(ChatMessage message, Plugin plugin)
	{
		boolean fromGame = message.getType() == ChatMessageType.GAMEMESSAGE || message.getType() == ChatMessageType.SPAM;
		if (!fromGame || !message.getMessage().endsWith(MESSAGE) || !config.sailBoost() || !guide.isAboard())
		{
			return;
		}
		stop();
		timer = new Timer((long) ticks(deck.getMast()) * Constants.GAME_TICK_LENGTH, ChronoUnit.MILLIS, null, plugin);
		timer.setTooltip("Speed boost");
		sprites.getSpriteAsync(TRIM_SPRITE, 0, timer);
		infoBoxes.addInfoBox(timer);
	}

	/** Call once a tick. Getting off the boat ends it. */
	void onTick()
	{
		if (timer != null && !guide.isAboard())
		{
			stop();
		}
	}

	void stop()
	{
		if (timer != null)
		{
			infoBoxes.removeInfoBox(timer);
			timer = null;
		}
	}

	/** @param mast how good the mast is, counted from 0 through a raft's, then a skiff's, then a sloop's, or -1 if it isn't known */
	static int ticks(int mast)
	{
		int wood = Math.max(mast, 0) % TICKS.length;
		return mast == MAHOGANY ? MAHOGANY_RAFT_TICKS : TICKS[wood];
	}
}
