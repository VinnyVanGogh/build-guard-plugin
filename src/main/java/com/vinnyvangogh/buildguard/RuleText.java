package com.vinnyvangogh.buildguard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.Skill;

/**
 * Reads the plain-text rule box in the config panel.
 *
 * <p>One {@code Skill: limit} per line or per comma:
 * <pre>
 * Defence: 1          hard cap at level 1
 * Prayer: none        no XP at all (also "no xp")
 * Strength: goal 99   goal, informs only
 * Ranged: soft        soft cap, informs only
 * </pre>
 *
 * <p>This is the manual per-skill entry questpath-plugin has, in the one input
 * RuneLite's config panel offers without a custom editor. Whether presets come
 * later is still open in {@code docs/SPEC.md}. A line that does not parse is
 * reported by {@link #problems} and never guessed at: a rule silently read as
 * something else is a rule that does not protect the account.
 */
final class RuleText
{
	private RuleText()
	{
	}

	static List<BuildRule> parse(String text)
	{
		List<BuildRule> rules = new ArrayList<>();
		for (String entry : entries(text))
		{
			Parsed p = parseEntry(entry);
			if (p.problem == null)
			{
				rules = BuildRuleCodec.set(rules, p.skill, p.type, p.value, "", p.buffer);
			}
		}
		return rules;
	}

	/** One readable sentence per entry that did not parse. */
	static List<String> problems(String text)
	{
		List<String> out = new ArrayList<>();
		for (String entry : entries(text))
		{
			Parsed p = parseEntry(entry);
			if (p.problem != null)
			{
				out.add("\"" + entry + "\": " + p.problem);
			}
		}
		return out;
	}

	private static List<String> entries(String text)
	{
		if (text == null)
		{
			return Collections.emptyList();
		}
		List<String> out = new ArrayList<>();
		// Rules end at a line break or a comma, but a comma straight before a
		// digit is a thousands separator ("buffer 47,000"), not the end of a rule.
		for (String piece : text.replace(' ', ' ').split("[\\n\\r]|,(?!\\d)"))
		{
			String t = piece.trim();
			if (!t.isEmpty())
			{
				out.add(t);
			}
		}
		return out;
	}

	private static final class Parsed
	{
		String skill;
		String type;
		int value;
		Integer buffer;
		String problem;
	}

	private static Parsed parseEntry(String entry)
	{
		Parsed p = new Parsed();
		int colon = entry.indexOf(':');
		if (colon < 0)
		{
			p.problem = "expected \"Skill: limit\"";
			return p;
		}
		String skillText = entry.substring(0, colon).trim();
		String limit = entry.substring(colon + 1).trim().toLowerCase(Locale.ROOT);

		for (Skill s : Skill.values())
		{
			if (s.getName().equalsIgnoreCase(skillText))
			{
				p.skill = s.getName();
			}
		}
		if (p.skill == null)
		{
			p.problem = "unknown skill";
			return p;
		}

		if (limit.equals("none") || limit.equals("no xp") || limit.equals("noxp"))
		{
			p.type = BuildRule.NO_XP;
		}
		else if (limit.equals("quests only") || limit.equals("quest only")
			|| limit.equals("quests") || limit.equals("quest"))
		{
			p.type = BuildRule.QUESTS_ONLY;
		}
		else if (limit.equals("soft"))
		{
			p.type = BuildRule.SOFT_CAP;
		}
		else if (limit.startsWith("goal"))
		{
			p.type = BuildRule.GOAL;
			p.value = level(limit.substring(4).trim());
		}
		else
		{
			p.type = BuildRule.HARD_CAP;
			parseHardCap(limit, p);
		}

		if (p.problem == null && (BuildRule.HARD_CAP.equals(p.type) || BuildRule.GOAL.equals(p.type)) && p.value < 1)
		{
			p.problem = "expected a level from 1 to 99, \"none\", \"soft\" or \"goal N\"";
		}
		return p;
	}

	/**
	 * Parses a hard cap with an optional XP buffer override:
	 * {@code 65}, {@code cap 65}, {@code 65 buffer 1500}, or {@code cap 65 buffer 1500}.
	 */
	private static void parseHardCap(String limit, Parsed p)
	{
		String[] tokens = limit.split("\\s+");
		int idx = 0;
		if (idx < tokens.length && "cap".equals(tokens[idx]))
		{
			idx++;
		}
		if (idx >= tokens.length)
		{
			p.value = -1;
			return;
		}
		p.value = level(tokens[idx]);
		idx++;
		if (p.value < 1)
		{
			return;
		}
		if (idx == tokens.length)
		{
			return;
		}
		if (tokens.length - idx >= 2 && "buffer".equals(tokens[idx]))
		{
			// "47 000" arrives as two tokens, so the amount is the rest of the entry.
			long parsedBuffer = amount(String.join(" ", Arrays.copyOfRange(tokens, idx + 1, tokens.length)));
			if (parsedBuffer < 0)
			{
				p.problem = "expected an XP buffer after \"buffer\" such as 1500, 47,000, 47 000 or 47k";
				return;
			}
			p.buffer = (int) parsedBuffer;
			return;
		}
		p.problem = "expected optional \"buffer N\" after cap level";
	}

	private static final Pattern PLAIN = Pattern.compile("\\d{1,9}");
	private static final Pattern GROUPED = Pattern.compile("\\d{1,3}(?:[, ]\\d{3}){1,3}");
	private static final Pattern KILO = Pattern.compile("(\\d{1,6})(?:\\.(\\d{1,3}))?k");

	/**
	 * A non-negative whole number written as 47000, 47,000, 47 000 or 47k (also
	 * 1.5k), or -1 for anything else. Groups must be exactly three digits: 47,00
	 * is refused, not read as 47, because the wrong number is a wrong safe limit.
	 */
	static long amount(String s)
	{
		String t = s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
		if (PLAIN.matcher(t).matches())
		{
			return Long.parseLong(t);
		}
		if (GROUPED.matcher(t).matches())
		{
			return Long.parseLong(t.replace(",", "").replace(" ", ""));
		}
		Matcher m = KILO.matcher(t);
		if (m.matches())
		{
			String frac = m.group(2) == null ? "" : m.group(2);
			if (frac.length() > 3)
			{
				return -1;
			}
			StringBuilder digits = new StringBuilder(m.group(1)).append(frac);
			for (int i = frac.length(); i < 3; i++)
			{
				digits.append('0');
			}
			return Long.parseLong(digits.toString());
		}
		return -1;
	}

	private static int level(String s)
	{
		long v = amount(s);
		return v >= 1 && v <= 99 ? (int) v : -1;
	}

	/** The parsed rule read back as the panel shows it: "Attack 65, buffer 47,000". */
	static String echo(BuildRule rule)
	{
		String skill = rule.skillName();
		switch (rule.type())
		{
			case BuildRule.NO_XP:
				return skill + " no XP";
			case BuildRule.HARD_CAP:
				return skill + " " + rule.value()
					+ (rule.hasBuffer() ? ", buffer " + String.format(Locale.US, "%,d", rule.buffer()) : "");
			case BuildRule.GOAL:
				return skill + " goal " + rule.value();
			case BuildRule.SOFT_CAP:
				return skill + " soft cap";
			case BuildRule.QUESTS_ONLY:
				return skill + " quests only";
			default:
				return skill + " " + rule.describe();
		}
	}
}
