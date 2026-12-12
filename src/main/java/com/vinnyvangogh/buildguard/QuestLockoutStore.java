package com.vinnyvangogh.buildguard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Skill;
import net.runelite.client.events.PluginMessage;

/**
 * Receives and stores quest-lockout warnings posted over RuneLite's
 * {@link PluginMessage} bus without reflection or cross-plugin coupling.
 *
 * <p>Protocol: namespace {@code "build-guard"}, name {@code "quest-lockouts"},
 * data {@code {skill: String, level: int (1..99), quests: List<String>}}.
 * An empty {@code quests} list clears the lockout for that skill. Malformed
 * payloads are ignored without disturbing existing entries.
 */
final class QuestLockoutStore
{
	static final String NAMESPACE = "build-guard";
	static final String MESSAGE_NAME = "quest-lockouts";

	private static final int MAX_QUESTS = 20;
	private static final int MAX_NAME_LEN = 80;

	static final class Lockout
	{
		private final Skill skill;
		private final int level;
		private final List<String> quests;

		Lockout(Skill skill, int level, List<String> quests)
		{
			this.skill = skill;
			this.level = level;
			this.quests = Collections.unmodifiableList(new ArrayList<>(quests));
		}

		Skill skill()
		{
			return skill;
		}

		int level()
		{
			return level;
		}

		List<String> quests()
		{
			return quests;
		}
	}

	private final Map<Skill, Lockout> bySkill = new EnumMap<>(Skill.class);

	/**
	 * Validates and applies a {@link PluginMessage}.
	 *
	 * @return {@code true} if the message matched this protocol and was valid.
	 */
	synchronized boolean accept(PluginMessage event)
	{
		if (event == null
			|| !NAMESPACE.equals(event.getNamespace())
			|| !MESSAGE_NAME.equals(event.getName()))
		{
			return false;
		}
		Map<String, Object> data = event.getData();
		if (data == null || data.isEmpty())
		{
			return false;
		}

		Skill skill = parseSkill(data.get("skill"));
		int level = parseLevel(data.get("level"));
		if (skill == null || level < 1)
		{
			return false;
		}

		Object rawQuests = data.get("quests");
		if (!(rawQuests instanceof Collection<?>))
		{
			return false;
		}
		Collection<?> items = (Collection<?>) rawQuests;
		if (items.isEmpty())
		{
			bySkill.remove(skill);
			return true;
		}

		Set<String> cleaned = new LinkedHashSet<>();
		for (Object item : items)
		{
			if (cleaned.size() >= MAX_QUESTS)
			{
				break;
			}
			if (!(item instanceof String))
			{
				continue;
			}
			String name = sanitizeAscii((String) item);
			if (!name.isEmpty())
			{
				cleaned.add(name);
			}
		}
		if (cleaned.isEmpty())
		{
			return false;
		}

		bySkill.put(skill, new Lockout(skill, level, new ArrayList<>(cleaned)));
		return true;
	}

	synchronized Map<Skill, Lockout> snapshot()
	{
		if (bySkill.isEmpty())
		{
			return Collections.emptyMap();
		}
		return Collections.unmodifiableMap(new EnumMap<>(bySkill));
	}

	synchronized void clear()
	{
		bySkill.clear();
	}

	/** Formats the banner lockout line in plain ASCII. */
	static String formatLockoutLine(List<String> quests)
	{
		if (quests == null || quests.isEmpty())
		{
			return "";
		}
		if (quests.size() == 1)
		{
			return "one more level locks out " + quests.get(0);
		}
		if (quests.size() == 2)
		{
			return "one more level locks out " + quests.get(0) + ", " + quests.get(1);
		}
		return "one more level locks out " + quests.get(0) + ", " + quests.get(1)
			+ " (+" + (quests.size() - 2) + " more)";
	}

	private static Skill parseSkill(Object raw)
	{
		if (!(raw instanceof String))
		{
			return null;
		}
		String name = ((String) raw).trim();
		if (name.isEmpty())
		{
			return null;
		}
		for (Skill candidate : Skill.values())
		{
			if (candidate.getName().equalsIgnoreCase(name))
			{
				return candidate;
			}
		}
		return null;
	}

	private static int parseLevel(Object raw)
	{
		if (!(raw instanceof Number))
		{
			return -1;
		}
		Number num = (Number) raw;
		double d = num.doubleValue();
		if (Double.isNaN(d) || Double.isInfinite(d) || d != Math.rint(d))
		{
			return -1;
		}
		long v = num.longValue();
		return v >= 1 && v <= 99 ? (int) v : -1;
	}

	private static String sanitizeAscii(String s)
	{
		if (s == null)
		{
			return "";
		}
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < s.length() && sb.length() < MAX_NAME_LEN; i++)
		{
			char c = s.charAt(i);
			if (c >= 0x20 && c <= 0x7E)
			{
				sb.append(c);
			}
		}
		return sb.toString().trim();
	}
}
