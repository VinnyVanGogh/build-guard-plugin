package com.vinnyvangogh.buildguard;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.client.config.ConfigItem;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Migration from the Build Guard that had Group Ironman features: a profile
 * still holding the old {@code group*} keys must load as before, those keys
 * must be ignored, and only players who had a feature on get the "moved" note.
 *
 * <p>RuneLite reads a config key only when the config interface declares it,
 * so "ignored" is pinned by checking the interface no longer declares any of
 * them, and "loads as before" by checking every pre-split key is still there.
 */
public class GimMovedTest
{
	/** Every keyName Build Guard declared before the split that is not a Group Ironman key. Frozen. */
	private static final List<String> KEPT_KEYS = Arrays.asList(
		"enabled", "buildRules", "warnAttackStyle", "partyShareBuild", "partyShareRisk", "partyShareGear");

	private static Set<String> declaredKeys()
	{
		Set<String> keys = new HashSet<>();
		for (Method m : BuildGuardConfig.class.getDeclaredMethods())
		{
			ConfigItem item = m.getAnnotation(ConfigItem.class);
			if (item != null)
			{
				keys.add(item.keyName());
			}
		}
		return keys;
	}

	/** A profile saved by the old Build Guard with most Group Ironman features on, plus some junk values. */
	private static Map<String, String> oldProfile()
	{
		Map<String, String> p = new HashMap<>();
		p.put("buildRules", "Defence: 1");
		p.put("partyShareBuild", "true");
		p.put("groupShareBank", "true");
		p.put("groupShareStorage", "true");
		p.put("groupLowStock", "Shark: 100");
		p.put("groupDropMinValue", "not a number");
		p.put("groupFindCommand", "false");
		return p;
	}

	@Test
	public void noRetiredKeyIsDeclaredAgain()
	{
		Set<String> declared = declaredKeys();
		for (String key : GimMoved.LEGACY_KEYS)
		{
			assertFalse(key + " is retired and must stay unread", declared.contains(key));
		}
	}

	@Test
	public void everyPreSplitKeyIsStillDeclared()
	{
		Set<String> declared = declaredKeys();
		for (String key : KEPT_KEYS)
		{
			assertTrue(key + " is frozen; dropping it would reset that setting", declared.contains(key));
		}
	}

	@Test
	public void declaredKeysAreExactlyTheKeptOnesPlusTheNoticeFlag()
	{
		Set<String> expected = new HashSet<>(KEPT_KEYS);
		expected.add(GimMoved.NOTICE_KEY);
		// Update notes (RUNELITE-449): the setting, the button, the stored stamp.
		expected.add("showUpdateNotes");
		expected.add(BuildGuardConfig.WHATS_NEW_KEY);
		expected.add(BuildGuardConfig.LAST_SEEN_VERSION);
		// XP buffer and optional style hiding (RUNELITE-734).
		expected.add("xpBuffer");
		expected.add("hideCappedStyles");
		// Configurable sidebar button order (RUNELITE-745).
		expected.add(BuildGuardConfig.SIDEBAR_POSITION_KEY);
		// Quest Route rule sync and import (RUNELITE-765).
		expected.add(BuildGuardConfig.RULES_FROM_QUEST_ROUTE_KEY);
		expected.add(BuildGuardConfig.IMPORT_FROM_QUEST_ROUTE_KEY);
		// RuneLite notification when a rule would break (RUNELITE-765 send-back).
		expected.add("notifyOnRisk");
		assertEquals(expected, declaredKeys());
	}

	@Test
	public void noticeKeyIsNotARetiredKey()
	{
		assertFalse(GimMoved.LEGACY_KEYS.contains(GimMoved.NOTICE_KEY));
		assertFalse(KEPT_KEYS.contains(GimMoved.NOTICE_KEY));
	}

	@Test
	public void everySwitchCheckedIsARetiredKey()
	{
		assertTrue(GimMoved.LEGACY_KEYS.containsAll(GimMoved.LEGACY_SWITCHES));
		assertTrue(GimMoved.LEGACY_KEYS.contains(GimMoved.LEGACY_LOW_STOCK));
	}

	@Test
	public void oldProfileWithGimOnGetsTheNote()
	{
		Map<String, String> p = oldProfile();
		assertTrue(GimMoved.hadGimOn(p::get));
	}

	@Test
	public void freshProfileGetsNoNote()
	{
		assertFalse(GimMoved.hadGimOn(new HashMap<String, String>()::get));
	}

	@Test
	public void buildOnlyUserGetsNoNote()
	{
		Map<String, String> p = new HashMap<>();
		p.put("buildRules", "Defence: 1");
		p.put("partyShareBuild", "true");
		p.put("partyShareGear", "true");
		assertFalse(GimMoved.hadGimOn(p::get));
	}

	/** {@code ::find} was on by default and is useless alone, so it does not count as using the features. */
	@Test
	public void findCommandAloneGetsNoNote()
	{
		Map<String, String> p = new HashMap<>();
		p.put("groupFindCommand", "true");
		p.put("groupDropMinValue", "5000");
		assertFalse(GimMoved.hadGimOn(p::get));
	}

	@Test
	public void everySwitchOnItsOwnGetsTheNote()
	{
		for (String key : GimMoved.LEGACY_SWITCHES)
		{
			Map<String, String> p = new HashMap<>();
			p.put(key, "true");
			assertTrue(key, GimMoved.hadGimOn(p::get));
		}
	}

	@Test
	public void switchesTurnedBackOffGetNoNote()
	{
		Map<String, String> p = new HashMap<>();
		for (String key : GimMoved.LEGACY_SWITCHES)
		{
			p.put(key, "false");
		}
		p.put("groupLowStock", "   ");
		assertFalse(GimMoved.hadGimOn(p::get));
	}

	@Test
	public void lowStockAloneGetsTheNote()
	{
		Map<String, String> p = new HashMap<>();
		p.put("groupLowStock", "Shark: 100");
		assertTrue(GimMoved.hadGimOn(p::get));
	}

	@Test
	public void junkValuesDoNotThrowOrCount()
	{
		Map<String, String> p = new HashMap<>();
		p.put("groupShareBank", "yes");
		p.put("groupShareStats", "");
		p.put("groupWorldMap", "1");
		assertFalse(GimMoved.hadGimOn(p::get));
	}
}
