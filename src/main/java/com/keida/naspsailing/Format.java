package com.keida.naspsailing;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Short, readable numbers. */
final class Format
{
	private Format()
	{
	}

	static String number(long n)
	{
		return String.format(Locale.ENGLISH, "%,d", n);
	}

	static String gp(long n)
	{
		if (n >= 10_000_000)
		{
			return String.format(Locale.ENGLISH, "%.1fm", n / 1_000_000.0);
		}
		if (n >= 1_000_000)
		{
			return String.format(Locale.ENGLISH, "%.2fm", n / 1_000_000.0);
		}
		if (n >= 10_000)
		{
			return n / 1000 + "k";
		}
		return number(n) + " gp";
	}

	/** An XP rate, such as "19.3k". */
	static String xp(double n)
	{
		return number(Math.round(n / 100) * 100);
	}

	static String hours(double hours)
	{
		long minutes = Math.round(hours * 60);
		return minutes < 60 ? minutes + "m" : hours < 10 ? minutes / 60 + "h " + minutes % 60 + "m" : Math.round(hours) + "h";
	}

	static String time(long minutes)
	{
		if (minutes >= 1440)
		{
			return minutes / 1440 + "d " + minutes % 1440 / 60 + "h";
		}
		if (minutes >= 60)
		{
			return minutes / 60 + "h " + minutes % 60 + "m";
		}
		return minutes + "m";
	}

	/** The time of day something finishes, with the weekday if that isn't today. */
	static String clock(LocalDateTime now, long minutes)
	{
		LocalDateTime then = now.plusMinutes(minutes);
		return then.format(DateTimeFormatter.ofPattern(then.toLocalDate().equals(now.toLocalDate()) ? "h:mm a" : "EEE h:mm a", Locale.ENGLISH))
			.replace("AM", "am").replace("PM", "pm");
	}

	static String days(double days)
	{
		return count((int) Math.round(days), "day");
	}

	/** "1 stop" or "3 stops". */
	static String count(int n, String thing)
	{
		return n + " " + thing + (n == 1 ? "" : "s");
	}
}
