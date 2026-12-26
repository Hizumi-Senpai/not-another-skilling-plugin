package com.keida.nasp;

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
		long whole = Math.round(days);
		return whole + (whole == 1 ? " day" : " days");
	}
}
