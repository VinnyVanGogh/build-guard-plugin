package com.vinnyvangogh.buildguard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.runelite.api.Skill;
import net.runelite.client.events.PluginMessage;

/**
 * Receives Quest Route's build rules over RuneLite's {@link PluginMessage} bus.
 * No reflection and no compile-time link between the two plugins.
 *
 * <p>Quest Route to Build Guard: namespace {@code "questroute"}, name
 * {@code "build-rules"}, data {@code {v: 1, rules: [{skill: String, cap: int
 * (1..99), buffer: int (optional, XP), noXp: boolean (optional)}]}}. Quest Route
 * sends it on startup, whenever its rules change, and in reply to the request
 * below. Each message carries the complete list, so it replaces what was held;
 * an empty list clears it.
 *
 * <p>Build Guard to Quest Route: namespace {@code "build-guard"}, name
 * {@code "build-rules-request"}, no data. Asks Quest Route to send its rules now.
 *
 * <p>A malformed message is ignored whole and leaves the held rules alone.
 */
final class QuestRouteRules
{
	static final String NAMESPACE = "questroute";
	static final String MESSAGE_NAME = "build-rules";
	static final String REQUEST_NAMESPACE = "build-guard";
	static final String REQUEST_NAME = "build-rules-request";

	/** Shown by Import when the request got no reply. */
	static final String NOT_ANSWERING = "Quest Route not answering. Is Quest Route installed and turned on?";

	private static final int MAX_RULES = 40;

	private volatile List<BuildRule> rules = Collections.emptyList();
	private volatile boolean received;
	private volatile boolean importPending;

	/** @return {@code true} if the message matched this protocol and was valid. */
	boolean accept(PluginMessage event)
	{
		if (event == null
			|| !NAMESPACE.equals(event.getNamespace())
			|| !MESSAGE_NAME.equals(event.getName()))
		{
			return false;
		}
		Map<String, Object> data = event.getData();
		if (data == null)
		{
			return false;
		}
		Object version = data.get("v");
		if (version != null && !(version instanceof Number && ((Number) version).intValue() == 1))
		{
			return false;
		}
		Object raw = data.get("rules");
		if (!(raw instanceof Collection<?>))
		{
			return false;
		}
		List<BuildRule> parsed = new ArrayList<>();
		for (Object item : (Collection<?>) raw)
		{
			if (parsed.size() >= MAX_RULES)
			{
				break;
			}
			BuildRule rule = parseRule(item);
			if (rule == null)
			{
				return false;
			}
			parsed.add(rule);
		}
		rules = BuildRule.ordered(parsed);
		received = true;
		return true;
	}

	private static BuildRule parseRule(Object item)
	{
		if (!(item instanceof Map<?, ?>))
		{
			return null;
		}
		Map<?, ?> map = (Map<?, ?>) item;
		Object skillRaw = map.get("skill");
		if (!(skillRaw instanceof String))
		{
			return null;
		}
		Skill skill = null;
		for (Skill candidate : Skill.values())
		{
			if (candidate.getName().equalsIgnoreCase(((String) skillRaw).trim()))
			{
				skill = candidate;
			}
		}
		if (skill == null)
		{
			return null;
		}
		if (Boolean.TRUE.equals(map.get("noXp")))
		{
			return BuildRule.local(skill.getName(), BuildRule.NO_XP, 0, "");
		}
		int cap = intOf(map.get("cap"), -1);
		if (cap < 1 || cap > 99)
		{
			return null;
		}
		Object bufferRaw = map.get("buffer");
		Integer buffer = null;
		if (bufferRaw != null)
		{
			int b = intOf(bufferRaw, -1);
			if (b < 0)
			{
				return null;
			}
			buffer = b;
		}
		return BuildRule.local(skill.getName(), BuildRule.HARD_CAP, cap, "", buffer);
	}

	private static int intOf(Object o, int fallback)
	{
		return o instanceof Number ? ((Number) o).intValue() : fallback;
	}

	/** The rules Quest Route last sent; empty before any arrive. */
	List<BuildRule> rules()
	{
		return rules;
	}

	/** Whether Quest Route has sent anything since this was created or cleared. */
	boolean received()
	{
		return received;
	}

	/**
	 * Marks an Import as waiting for Quest Route's reply. Call before posting the
	 * request: the event bus delivers synchronously, so the reply can arrive
	 * before the post returns.
	 */
	void beginImport()
	{
		importPending = true;
	}

	/** Whether an Import is still waiting for Quest Route's reply. */
	boolean importPending()
	{
		return importPending;
	}

	/**
	 * Call after a valid message was accepted. True once per {@link #beginImport},
	 * meaning "this message answers the Import: copy the rules now".
	 */
	boolean takeImportReply()
	{
		if (!importPending)
		{
			return false;
		}
		importPending = false;
		return true;
	}

	/** Call when the wait for a reply is over. True if no reply came: Quest Route is not answering. */
	boolean timeOutImport()
	{
		if (!importPending)
		{
			return false;
		}
		importPending = false;
		return true;
	}

	void clear()
	{
		rules = Collections.emptyList();
		received = false;
		importPending = false;
	}

	/** Rules as the text box reads them, one per line, for the Import button. */
	static String toText(List<BuildRule> rules)
	{
		StringBuilder sb = new StringBuilder();
		for (BuildRule rule : BuildRule.ordered(rules))
		{
			String line;
			if (BuildRule.NO_XP.equals(rule.type()))
			{
				line = rule.skillName() + ": none";
			}
			else if (BuildRule.HARD_CAP.equals(rule.type()) && rule.hasValue())
			{
				line = rule.skillName() + ": " + rule.value() + (rule.hasBuffer() ? " buffer " + rule.buffer() : "");
			}
			else
			{
				continue;
			}
			if (sb.length() > 0)
			{
				sb.append('\n');
			}
			sb.append(line);
		}
		return sb.toString();
	}
}
