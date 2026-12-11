package com.vinnyvangogh.buildguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;

/**
 * Pure XP-buffer cap maths, near-cap / at-limit warning snapshot building,
 * and opt-in combat-style widget hiding decisions.
 *
 * <p>For a {@link BuildRule#HARD_CAP} rule at level {@code C} with effective
 * XP buffer {@code B}:
 * <pre>
 *   nextLevelXp = XpTable.xpFor(C + 1)
 *   safeLimit   = max(0, nextLevelXp - B)
 *   xpToSafe    = safeLimit - currentXp
 * </pre>
 * <ul>
 *   <li>{@code xpToSafe <= 0}: {@link Severity#AT_LIMIT} (strongest warning,
 *       chat warning, party at-risk, and hidden if {@code hideCappedStyles} is on)</li>
 *   <li>{@code 0 < xpToSafe <= B}: {@link Severity#NEAR} (amber near-cap banner
 *       and overlay warning)</li>
 *   <li>{@code xpToSafe > B}: {@link Severity#NONE} (safe to train)</li>
 * </ul>
 * {@link BuildRule#NO_XP} ignores the buffer and is always {@link Severity#AT_LIMIT}.
 */
final class StyleGuard
{
	/** Default global XP buffer below the next level on a hard cap. */
	static final int DEFAULT_XP_BUFFER = 2_000;

	/** Combat interface widget component IDs matching weapon-style slots 0..5. */
	private static final int[] STYLE_WIDGET_IDS = {
		InterfaceID.CombatInterface._0,
		InterfaceID.CombatInterface._1,
		InterfaceID.CombatInterface._2,
		InterfaceID.CombatInterface._3,
		InterfaceID.CombatInterface.AUTOCAST_NORMAL,
		InterfaceID.CombatInterface.AUTOCAST_DEFENSIVE
	};

	enum Severity
	{
		NONE,
		NEAR,
		AT_LIMIT
	}

	static final class Finding
	{
		private final BuildRule rule;
		private final Severity severity;
		private final long safeLimit;
		private final long xpToSafeLimit;
		private final long xpToNextLevel;
		private final boolean unknownXp;
		private final boolean overCap;

		Finding(
			BuildRule rule,
			Severity severity,
			long safeLimit,
			long xpToSafeLimit,
			long xpToNextLevel,
			boolean unknownXp,
			boolean overCap)
		{
			this.rule = rule;
			this.severity = severity;
			this.safeLimit = safeLimit;
			this.xpToSafeLimit = xpToSafeLimit;
			this.xpToNextLevel = xpToNextLevel;
			this.unknownXp = unknownXp;
			this.overCap = overCap;
		}

		BuildRule rule()
		{
			return rule;
		}

		Severity severity()
		{
			return severity;
		}

		long safeLimit()
		{
			return safeLimit;
		}

		long xpToSafeLimit()
		{
			return xpToSafeLimit;
		}

		long xpToNextLevel()
		{
			return xpToNextLevel;
		}

		boolean unknownXp()
		{
			return unknownXp;
		}

		boolean overCap()
		{
			return overCap;
		}
	}

	static final class Assessment
	{
		private final Severity severity;
		private final List<Finding> findings;

		Assessment(Severity severity, List<Finding> findings)
		{
			this.severity = severity;
			this.findings = Collections.unmodifiableList(new ArrayList<>(findings));
		}

		Severity severity()
		{
			return severity;
		}

		List<Finding> findings()
		{
			return findings;
		}

		/** Whether any finding is blocked only because that skill's XP has not loaded yet. */
		boolean anyXpUnknown()
		{
			for (Finding f : findings)
			{
				if (f.unknownXp())
				{
					return true;
				}
			}
			return false;
		}

		/** Rules currently at or past their safe limit (or NO_XP). */
		List<BuildRule> atLimitRules()
		{
			List<BuildRule> out = new ArrayList<>();
			for (Finding f : findings)
			{
				if (f.severity() == Severity.AT_LIMIT)
				{
					out.add(f.rule());
				}
			}
			return out;
		}
	}

	/**
	 * Everything one refresh decides from the same inputs: the assessment of the
	 * selected style, the banner/overlay snapshot, and the style widgets to hide.
	 * One code path for the plugin and its tests, so banner, overlay, chat and
	 * hiding cannot disagree about whether a style is blocked.
	 */
	static final class Decision
	{
		final Assessment assessment;
		final WarningSnapshot snapshot;
		final Set<Integer> hide;

		Decision(Assessment assessment, WarningSnapshot snapshot, Set<Integer> hide)
		{
			this.assessment = assessment;
			this.snapshot = snapshot;
			this.hide = hide;
		}
	}

	static Decision decide(
		boolean enabled,
		boolean warnAttackStyle,
		boolean hideCappedStyles,
		List<String> styles,
		int comMode,
		int defensiveCasting,
		List<BuildRule> rules,
		SkillXp xp,
		Map<Skill, Integer> realLevels,
		int globalBuffer,
		Map<Skill, QuestLockoutStore.Lockout> lockouts)
	{
		Set<Skill> trained = AttackStyleXp.skillsTrained(styles, comMode, defensiveCasting);
		String style = AttackStyleXp.styleName(styles, comMode, defensiveCasting);
		Assessment assessment = assess(trained, rules, xp, globalBuffer);
		WarningSnapshot snapshot = enabled && warnAttackStyle
			? buildSnapshot(style, trained, rules, xp, realLevels, globalBuffer, lockouts)
			: WarningSnapshot.NONE;
		Set<Integer> hide = widgetIdsToHide(enabled, hideCappedStyles, styles, rules, xp, globalBuffer);
		return new Decision(assessment, snapshot, hide);
	}

	private StyleGuard()
	{
	}

	/** Safe XP limit for a hard cap at {@code capLevel} keeping {@code buffer} XP below {@code capLevel + 1}. */
	static long safeLimit(int capLevel, int buffer)
	{
		long nextLevelXp = XpTable.xpFor(capLevel + 1);
		long safe = nextLevelXp - Math.max(0, buffer);
		return Math.max(0L, safe);
	}

	/** Evaluates all blocking rules against the skills trained by one attack style. */
	static Assessment assess(Set<Skill> trained, List<BuildRule> rules, SkillXp xp, int globalBuffer)
	{
		if (trained == null || trained.isEmpty() || rules == null || rules.isEmpty())
		{
			return new Assessment(Severity.NONE, Collections.emptyList());
		}

		SkillXp skillXp = xp == null ? SkillXp.unknown() : xp;
		List<Finding> findings = new ArrayList<>();
		Severity worst = Severity.NONE;

		for (BuildRule rule : rules)
		{
			Skill skill = rule.skill();
			if (skill == null || !trained.contains(skill) || !rule.styleBlocking())
			{
				continue;
			}
			Finding finding = evaluateRule(rule, skill, skillXp, globalBuffer);
			if (finding.severity() != Severity.NONE)
			{
				findings.add(finding);
				if (finding.severity().ordinal() > worst.ordinal())
				{
					worst = finding.severity();
				}
			}
		}
		return new Assessment(worst, findings);
	}

	private static Finding evaluateRule(BuildRule rule, Skill skill, SkillXp skillXp, int globalBuffer)
	{
		if (BuildRule.NO_XP.equals(rule.type()) || BuildRule.QUESTS_ONLY.equals(rule.type()) || !rule.hasValue())
		{
			return new Finding(rule, Severity.AT_LIMIT, 0L, 0L, 0L, false, false);
		}
		if (!skillXp.known(skill))
		{
			return new Finding(rule, Severity.AT_LIMIT, 0L, 0L, 0L, true, false);
		}

		int effectiveBuffer = rule.effectiveBuffer(globalBuffer);
		long currentXp = skillXp.get(skill);
		long nextLevelXp = XpTable.xpFor(rule.value() + 1);
		long limit = safeLimit(rule.value(), effectiveBuffer);
		long xpToSafe = limit - currentXp;
		long xpToNext = nextLevelXp - currentXp;

		if (xpToSafe <= 0L)
		{
			return new Finding(rule, Severity.AT_LIMIT, limit, xpToSafe, xpToNext, false, currentXp >= nextLevelXp);
		}
		if (effectiveBuffer > 0 && xpToSafe <= effectiveBuffer)
		{
			return new Finding(rule, Severity.NEAR, limit, xpToSafe, xpToNext, false, false);
		}
		return new Finding(rule, Severity.NONE, limit, xpToSafe, xpToNext, false, false);
	}

	/**
	 * Builds the immutable {@link WarningSnapshot} for the currently selected
	 * attack style, combining cap-buffer warnings and quest-lockout warnings.
	 */
	static WarningSnapshot buildSnapshot(
		String styleName,
		Set<Skill> trained,
		List<BuildRule> rules,
		SkillXp xp,
		Map<Skill, Integer> realLevels,
		int globalBuffer,
		Map<Skill, QuestLockoutStore.Lockout> lockouts)
	{
		Assessment assessment = assess(trained, rules, xp, globalBuffer);
		List<String> lockedQuests = matchingLockoutQuests(trained, realLevels, lockouts);
		String lockoutLine = QuestLockoutStore.formatLockoutLine(lockedQuests);

		Severity severity = assessment.severity();
		if (severity == Severity.NONE && !lockoutLine.isEmpty())
		{
			severity = Severity.NEAR;
		}
		if (severity == Severity.NONE)
		{
			return WarningSnapshot.NONE;
		}

		String safeStyle = styleName == null || styleName.isEmpty() ? "Selected style" : styleName;
		if (assessment.findings().isEmpty())
		{
			return new WarningSnapshot(
				severity,
				safeStyle,
				"BUILD GUARD: QUEST LOCKOUT RISK",
				safeStyle + " trains a skill at a quest lockout level",
				lockoutLine,
				"Build Guard",
				lockedQuests.size() == 1 ? "Locks out " + lockedQuests.get(0) : "Locks out " + lockedQuests.size() + " quests");
		}

		Finding primary = pickPrimary(assessment.findings());
		String skillUpper = primary.rule().skillName().toUpperCase(Locale.ROOT);
		String headline = buildHeadline(primary, skillUpper);
		String detail = buildDetail(safeStyle, assessment.findings());
		String overlayLeft = BuildRule.QUESTS_ONLY.equals(primary.rule().type())
			? primary.rule().skillName()
			: primary.rule().skillName() + " cap";
		String overlayRight = buildOverlayRight(primary);

		return new WarningSnapshot(severity, safeStyle, headline, detail, lockoutLine, overlayLeft, overlayRight);
	}

	/**
	 * Returns the Combat Interface widget component IDs to hide for the current
	 * weapon styles. Always empty when {@code enabled} or {@code hideConfigOn}
	 * is false.
	 */
	static Set<Integer> widgetIdsToHide(
		boolean enabled,
		boolean hideConfigOn,
		List<String> styles,
		List<BuildRule> rules,
		SkillXp xp,
		int globalBuffer)
	{
		if (!enabled || !hideConfigOn || styles == null || styles.isEmpty() || rules == null || rules.isEmpty())
		{
			return Collections.emptySet();
		}

		Set<Integer> toHide = new LinkedHashSet<>();
		int limit = Math.min(styles.size(), STYLE_WIDGET_IDS.length);
		for (int i = 0; i < limit; i++)
		{
			String style = styles.get(i);
			if (style == null)
			{
				continue;
			}
			Set<Skill> trained = AttackStyleXp.skillsFor(style);
			if (assess(trained, rules, xp, globalBuffer).severity() == Severity.AT_LIMIT)
			{
				toHide.add(STYLE_WIDGET_IDS[i]);
			}
		}
		return toHide;
	}

	private static List<String> matchingLockoutQuests(
		Set<Skill> trained,
		Map<Skill, Integer> realLevels,
		Map<Skill, QuestLockoutStore.Lockout> lockouts)
	{
		if (trained == null || trained.isEmpty() || lockouts == null || lockouts.isEmpty())
		{
			return Collections.emptyList();
		}
		Set<String> quests = new LinkedHashSet<>();
		for (Skill skill : trained)
		{
			QuestLockoutStore.Lockout lockout = lockouts.get(skill);
			if (lockout == null)
			{
				continue;
			}
			Integer current = realLevels == null ? null : realLevels.get(skill);
			if (current != null && current == lockout.level())
			{
				quests.addAll(lockout.quests());
			}
		}
		return new ArrayList<>(quests);
	}

	private static Finding pickPrimary(List<Finding> findings)
	{
		Finding best = findings.get(0);
		for (int i = 1; i < findings.size(); i++)
		{
			Finding candidate = findings.get(i);
			if (candidate.severity().ordinal() > best.severity().ordinal())
			{
				best = candidate;
			}
			else if (candidate.severity() == best.severity()
				&& candidate.xpToSafeLimit() < best.xpToSafeLimit())
			{
				best = candidate;
			}
		}
		return best;
	}

	private static String buildHeadline(Finding primary, String skillUpper)
	{
		if (BuildRule.NO_XP.equals(primary.rule().type()))
		{
			return "BUILD GUARD: " + skillUpper + " NO XP";
		}
		if (BuildRule.QUESTS_ONLY.equals(primary.rule().type()))
		{
			return "BUILD GUARD: " + skillUpper + " QUESTS ONLY";
		}
		if (primary.severity() == Severity.AT_LIMIT)
		{
			return primary.overCap()
				? "BUILD GUARD: " + skillUpper + " OVER CAP " + primary.rule().value()
				: "BUILD GUARD: " + skillUpper + " AT SAFE LIMIT";
		}
		return "BUILD GUARD: " + skillUpper + " NEAR CAP " + primary.rule().value();
	}

	private static String buildDetail(String styleName, List<Finding> findings)
	{
		List<String> parts = new ArrayList<>();
		for (Finding f : findings)
		{
			parts.add(describeFinding(f));
		}
		return styleName + " trains " + String.join("; ", parts);
	}

	private static String describeFinding(Finding f)
	{
		BuildRule rule = f.rule();
		if (BuildRule.NO_XP.equals(rule.type()))
		{
			return rule.skillName() + " (no xp at all)";
		}
		if (BuildRule.QUESTS_ONLY.equals(rule.type()))
		{
			return rule.skillName() + " (quests only)";
		}
		if (f.unknownXp())
		{
			return rule.skillName() + " (cap " + rule.value() + ", XP unknown)";
		}
		if (f.overCap())
		{
			return rule.skillName() + " (past cap " + rule.value() + ")";
		}
		if (f.severity() == Severity.AT_LIMIT)
		{
			long toNext = Math.max(0L, f.xpToNextLevel());
			return rule.skillName() + " (at safe limit, " + formatExact(toNext)
				+ " XP to lvl " + (rule.value() + 1) + ")";
		}
		return rule.skillName() + " (" + formatExact(f.xpToSafeLimit())
			+ " XP to safe limit, cap " + rule.value() + ")";
	}

	private static String buildOverlayRight(Finding primary)
	{
		BuildRule rule = primary.rule();
		if (BuildRule.NO_XP.equals(rule.type()))
		{
			return "NO XP";
		}
		if (BuildRule.QUESTS_ONLY.equals(rule.type()))
		{
			return "QUESTS ONLY";
		}
		if (primary.unknownXp())
		{
			return "Cap " + rule.value();
		}
		if (primary.overCap())
		{
			return "OVER CAP " + rule.value();
		}
		if (primary.severity() == Severity.AT_LIMIT)
		{
			return "AT LIMIT (" + formatExact(Math.max(0L, primary.xpToNextLevel())) + " to " + (rule.value() + 1) + ")";
		}
		return formatExact(primary.xpToSafeLimit()) + " XP left";
	}

	/** The chat line and notification text for one transition into risk. */
	static final class Alert
	{
		private final String chat;
		private final String notification;

		Alert(String chat, String notification)
		{
			this.chat = chat;
			this.notification = notification;
		}

		/** RuneLite-formatted red chat line. */
		String chat()
		{
			return chat;
		}

		/** Plain text for the RuneLite notification. */
		String notification()
		{
			return notification;
		}
	}

	/**
	 * What to tell the player when the set of at-limit rules changes, or null
	 * when nothing is new. Fires on the way into risk only -- a style switch onto
	 * a capped skill, or the first XP drop past the safe limit -- so the same
	 * risk re-read on the next stat change does not repeat.
	 */
	static Alert alertFor(List<BuildRule> previous, List<BuildRule> now, String style)
	{
		if (now == null || now.isEmpty())
		{
			return null;
		}
		boolean fresh = false;
		List<String> parts = new ArrayList<>();
		for (BuildRule rule : now)
		{
			parts.add(rule.skillName() + " (" + rule.describe() + ")");
			boolean known = false;
			if (previous != null)
			{
				for (BuildRule old : previous)
				{
					if (old.skillName().equalsIgnoreCase(rule.skillName()))
					{
						known = true;
					}
				}
			}
			fresh |= !known;
		}
		if (!fresh)
		{
			return null;
		}
		String safeStyle = style == null || style.isEmpty() ? "This attack style" : style;
		String plain = "Build Guard: " + safeStyle + " trains " + String.join(", ", parts)
			+ ". Change attack style before attacking.";
		return new Alert("<col=ff0000>" + plain + "</col>", plain);
	}

	private static String formatExact(long xp)
	{
		return String.format(Locale.US, "%,d", xp);
	}
}
