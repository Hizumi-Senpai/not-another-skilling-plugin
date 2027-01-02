package com.keida.naspconstruction.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

/** The tables that come with the plugin. */
public final class Lines
{
	private Lines()
	{
	}

	/** Every line of one of our files, without empty ones and notes. */
	public static List<String> of(String file)
	{
		try (BufferedReader lines = new BufferedReader(new InputStreamReader(Lines.class.getResourceAsStream("/com/keida/naspconstruction/" + file), StandardCharsets.UTF_8)))
		{
			return lines.lines().filter(l -> !l.startsWith("#") && !l.isEmpty()).collect(Collectors.toList());
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}
}
