package com.vinnyvangogh.buildguard;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * The one-time note for players who used Build Guard's Group Ironman features
 * before they moved to the GIM Utilities plugin.
 *
 * <p>Build Guard no longer declares the {@code group*} config keys, so RuneLite
 * never reads them; they stay in the player's profile untouched. This class
 * looks at their raw stored strings once, to decide whether the player had
 * any of those features turned on.
 */
final class GimMoved
{
	/** Hidden key, set once the note has been shown. */
	static final String NOTICE_KEY = "gimMovedNoticeShown";

	/**
	 * Names the plugin by its Hub name: the Hub already has an unrelated plugin
	 * called "Group Iron Man", so "the Group Ironman plugin" would point at it.
	 */
	static final String MESSAGE = "Build Guard: Group Ironman features moved to the GIM Utilities plugin.";

	/** The retired on/off switches. {@code groupFindCommand} is left out: it defaulted to on, so it says nothing about use. */
	static final List<String> LEGACY_SWITCHES = Collections.unmodifiableList(Arrays.asList(
		"groupShareBank",
		"groupShareStorage",
		"groupShareStats",
		"groupShareCarried",
		"groupShareExtras",
		"groupShareDrops",
		"groupWorldMap"));

	/** The retired free-text minimums; any non-blank value means the player set it up. */
	static final String LEGACY_LOW_STOCK = "groupLowStock";

	/** Every retired key, for the test that pins none of them is declared again. */
	static final List<String> LEGACY_KEYS = Collections.unmodifiableList(Arrays.asList(
		"groupShareBank",
		"groupShareStorage",
		"groupShareStats",
		"groupShareCarried",
		"groupLowStock",
		"groupShareExtras",
		"groupShareDrops",
		"groupDropMinValue",
		"groupWorldMap",
		"groupFindCommand"));

	private GimMoved()
	{
	}

	/**
	 * Whether the stored config shows any Group Ironman feature turned on.
	 *
	 * @param stored the raw stored value for a key in Build Guard's group, null when unset
	 */
	static boolean hadGimOn(Function<String, String> stored)
	{
		for (String key : LEGACY_SWITCHES)
		{
			if ("true".equalsIgnoreCase(trim(stored.apply(key))))
			{
				return true;
			}
		}
		return !trim(stored.apply(LEGACY_LOW_STOCK)).isEmpty();
	}

	private static String trim(String s)
	{
		return s == null ? "" : s.trim();
	}
}
