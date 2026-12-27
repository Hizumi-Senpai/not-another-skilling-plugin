package com.keida.nasp.farming;

import com.keida.nasp.core.Option;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Reads the patch notes RuneLite's Time Tracking plugin keeps ("varbit value:time seen") and works out
 * what each patch is doing now. The value table and tick maths follow Time Tracking (BSD 2-Clause).
 */
public final class PatchReader
{
	private static final class Rule
	{
		String kind;
		int from;
		int to;
		String crop;
		PatchReading.State state;
		/** Growth stage, or -1 to count up from the first value. */
		int stage;
	}

	/** A checked fruit tree or calquat goes from none to this many, one value each. Its stump has a value of its own. */
	private static final int MOST_FRUIT = 6;

	private final List<Rule> rules = new ArrayList<>();
	private final Map<String, Option> crops;

	public PatchReader(List<Option> options)
	{
		crops = options.stream().collect(Collectors.toMap(Option::getKey, o -> o));
		try (InputStream in = PatchReader.class.getResourceAsStream("/com/keida/nasp/patch-states.txt");
			BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
		{
			for (String line = lines.readLine(); line != null; line = lines.readLine())
			{
				if (line.startsWith("#") || line.isEmpty())
				{
					continue;
				}
				String[] parts = line.split(" ");
				Rule rule = new Rule();
				rule.kind = parts[0];
				rule.from = Integer.parseInt(parts[1]);
				rule.to = Integer.parseInt(parts[2]);
				rule.crop = parts[3];
				rule.state = PatchReading.State.valueOf(parts[4]);
				rule.stage = parts[5].equals("+") ? -1 : Integer.parseInt(parts[5]);
				rules.add(rule);
			}
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * @param saved Time Tracking's note for the patch, or null if there is none
	 * @param now the time in seconds
	 * @param offsetMinutes how far this account's farming ticks run from the clock, from Time Tracking
	 * @param offsetPrecision the tick length that offset was measured with
	 */
	public PatchReading read(String kind, String saved, long now, Integer offsetMinutes, Integer offsetPrecision)
	{
		if (saved == null)
		{
			return PatchReading.UNSEEN;
		}
		int value;
		long seen;
		try
		{
			String[] parts = saved.split(":");
			value = Integer.parseInt(parts[0]);
			seen = Long.parseLong(parts[1]);
		}
		catch (NumberFormatException | ArrayIndexOutOfBoundsException e)
		{
			return PatchReading.UNSEEN;
		}

		for (Rule rule : rules)
		{
			if (!rule.kind.equals(kind) || value < rule.from || value > rule.to)
			{
				continue;
			}
			Option crop = crops.get(rule.crop);
			if (rule.state != PatchReading.State.GROWING || crop == null)
			{
				boolean bearing = rule.state == PatchReading.State.CHECKED && rule.to - rule.from == MOST_FRUIT;
				// A celastrus has bark on it for as long as it's in the first of its two ranges.
				boolean bark = rule.state == PatchReading.State.CHECKED && kind.equals(FarmingPack.CELASTRUS) && rule.to > rule.from;
				return new PatchReading(rule.state, crop, 0, bearing ? value - rule.from : bark ? 1 : 0);
			}

			int tick = tickMinutes(kind, crop.getKey());
			int lastStage = crop.getMinutes() / tick;
			int stage = rule.stage < 0 ? value - rule.from : rule.stage;
			long offset = 0;
			if (offsetMinutes != null && offsetPrecision != null && (offsetPrecision >= tick || offsetPrecision >= 40))
			{
				offset = (offsetMinutes % tick) * 60L;
			}
			long shifted = seen + offset;
			long done = shifted - shifted % (tick * 60L) + (long) (lastStage - stage) * tick * 60L - offset;
			if (stage >= lastStage || done <= now)
			{
				return new PatchReading(PatchReading.State.READY, crop, 0);
			}
			return new PatchReading(PatchReading.State.GROWING, crop, (done - now + 59) / 60);
		}
		return PatchReading.UNSEEN;
	}

	static int tickMinutes(String kind, String crop)
	{
		switch (kind)
		{
			case CropPack.FLOWER:
				return 5;
			case CropPack.ALLOTMENT:
				return 10;
			case CropPack.HERB:
			case CropPack.BUSH:
				return 20;
			case CropPack.CACTUS:
				return crop.equals("POTATO_CACTUS") ? 10 : 80;
			case FarmingPack.TREE:
				return 40;
			case FarmingPack.HARDWOOD:
			case FarmingPack.REDWOOD:
			case Hespori.KIND:
				return 640;
			default:
				return 160;
		}
	}
}
