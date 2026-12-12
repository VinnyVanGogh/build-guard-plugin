package com.vinnyvangogh.buildguard;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Skill;

/**
 * The panel's "Recent warnings": newest first, capped. A skill is logged when it
 * first goes near its cap and again only if it gets worse (near to at limit), so
 * repeated XP drops in the same state do not fill the list. A skill that leaves
 * the assessment (style switched away, or back to safe) is forgotten and will be
 * logged again if it returns.
 */
final class WarningLog
{
	static final int MAX = 5;

	private final Deque<String> lines = new ArrayDeque<>();
	private final Map<Skill, StyleGuard.Severity> seen = new EnumMap<>(Skill.class);

	/** Client thread. Records what is new in this assessment; returns how many lines were added. */
	synchronized int observe(String styleName, StyleGuard.Assessment assessment)
	{
		Map<Skill, StyleGuard.Severity> now = new EnumMap<>(Skill.class);
		int added = 0;
		String style = styleName == null || styleName.isEmpty() ? "This style" : styleName;
		if (assessment != null)
		{
			for (StyleGuard.Finding f : assessment.findings())
			{
				Skill skill = f.rule().skill();
				if (skill == null)
				{
					continue;
				}
				StyleGuard.Severity severity = f.severity();
				StyleGuard.Severity prior = seen.get(skill);
				now.put(skill, prior != null && prior.ordinal() > severity.ordinal() ? prior : severity);
				if (prior == null || prior.ordinal() < severity.ordinal())
				{
					lines.addFirst(StyleGuard.buildDetail(style, Collections.singletonList(f)));
					added++;
				}
			}
		}
		seen.clear();
		seen.putAll(now);
		while (lines.size() > MAX)
		{
			lines.pollLast();
		}
		return added;
	}

	synchronized List<String> snapshot()
	{
		return new ArrayList<>(lines);
	}

	synchronized void clear()
	{
		lines.clear();
		seen.clear();
	}
}
