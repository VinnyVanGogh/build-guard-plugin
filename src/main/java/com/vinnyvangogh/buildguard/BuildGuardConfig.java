package com.vinnyvangogh.buildguard;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

/**
 * Settings for Build Guard.
 *
 * <p>The group name and every {@code keyName} below are frozen once a version
 * is live on the Plugin Hub: renaming one silently resets that setting for
 * every user who has it. Choose them as if they were permanent, because they
 * are.
 *
 * <p>The Group Ironman keys ({@code group*}) were retired when those features
 * moved to the GIM Utilities plugin. Their stored values are left alone and
 * never read again, except once by {@link GimMoved} to tell the player where
 * the features went. Do not reuse those key names.
 */
@ConfigGroup(BuildGuardConfig.GROUP)
public interface BuildGuardConfig extends Config
{
	/** Frozen. See the class javadoc. */
	String GROUP = "build-guard";

	/** Hidden key holding the last update-notes stamp handled ({@link UpdateNotes}). */
	String LAST_SEEN_VERSION = "lastSeenVersion";

	/** Frozen key for the sidebar button order. */
	String SIDEBAR_POSITION_KEY = "sidebarPosition";

	/** Frozen key: use Quest Route's rules while it is present. */
	String RULES_FROM_QUEST_ROUTE_KEY = "rulesFromQuestRoute";

	/** The "Import from Quest Route" switch, which the plugin unticks after copying. */
	String IMPORT_FROM_QUEST_ROUTE_KEY = "importFromQuestRoute";

	/** Where the sidebar button sat before it became a setting. */
	int DEFAULT_SIDEBAR_POSITION = 9;

	/** The "Show what's new" switch, which the plugin unticks after posting. */
	String WHATS_NEW_KEY = "showWhatsNew";

	@ConfigSection(
		name = "Display",
		description = "What is shown and where",
		position = 0
	)
	String displaySection = "display";

	@ConfigSection(
		name = "Group (RuneLite Party)",
		description = "Share your build with your RuneLite Party, e.g. a Group Ironman team. Everything here is off until you turn it on.",
		position = 1
	)
	String partySection = "party";

	@ConfigItem(
		keyName = "enabled",
		name = "Enabled",
		description = "Turns the readout on and off without disabling the plugin",
		section = displaySection,
		position = 0
	)
	default boolean enabled()
	{
		return true;
	}

	@ConfigItem(
		keyName = "buildRules",
		name = "Build rules",
		description = "One per line or comma: 'Defence: 1' caps Defence at 1, 'Attack: 65 buffer 1500' overrides"
			+ " the XP buffer (47,000 / 47 000 / 47k all work), 'Prayer: none' means no XP,"
			+ " 'Defence: quests only' flags any style that trains it, 'Strength: goal 99' and 'Ranged: soft' only inform",
		section = displaySection,
		position = 1
	)
	default String buildRules()
	{
		return "";
	}

	@ConfigItem(
		keyName = "warnAttackStyle",
		name = "Warn on attack style",
		description = "Banner, overlay and chat warning when your selected attack style trains a capped skill",
		section = displaySection,
		position = 2
	)
	default boolean warnAttackStyle()
	{
		return true;
	}

	@Range(min = 0)
	@ConfigItem(
		keyName = "xpBuffer",
		name = "XP buffer",
		description = "Keep at least this much XP below the next level on a hard cap (override per rule with 'Skill: 65 buffer 1500')",
		section = displaySection,
		position = 3
	)
	default int xpBuffer()
	{
		return StyleGuard.DEFAULT_XP_BUFFER;
	}

	@ConfigItem(
		keyName = "hideCappedStyles",
		name = "Hide capped attack styles",
		description = "Hide combat style buttons that train a no-XP skill or a hard-capped skill at or past its safe limit",
		section = displaySection,
		position = 4
	)
	default boolean hideCappedStyles()
	{
		return false;
	}

	@ConfigItem(
		keyName = "notifyOnRisk",
		name = "Notify when a rule would break",
		description = "Also send a RuneLite notification the moment a style switch or an XP drop puts a rule at its limit (follows your RuneLite notification settings)",
		section = displaySection,
		position = 10
	)
	default boolean notifyOnRisk()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showUpdateNotes",
		name = "Show update notes in chat",
		description = "After the plugin updates, say what is new in the game chat once, on your next login.",
		section = displaySection,
		position = 5
	)
	default boolean showUpdateNotes()
	{
		return true;
	}

	@ConfigItem(
		keyName = WHATS_NEW_KEY,
		name = "Show what's new",
		description = "Tick to post the update notes in the game chat now. It unticks itself.",
		section = displaySection,
		position = 6
	)
	default boolean showWhatsNew()
	{
		return false;
	}

	@Range(min = -99, max = 99)
	@ConfigItem(
		keyName = SIDEBAR_POSITION_KEY,
		name = "Sidebar position",
		description = "Order of the Build Guard sidebar button. Lower numbers sit nearer the top.",
		section = displaySection,
		position = 7
	)
	default int sidebarPosition()
	{
		return DEFAULT_SIDEBAR_POSITION;
	}

	@ConfigItem(
		keyName = RULES_FROM_QUEST_ROUTE_KEY,
		name = "Rules from Quest Route",
		description = "Use the build rules from the Quest Route plugin, live, instead of the box above."
			+ " Read-only while Quest Route is installed and has sent rules; with it absent, your own rules apply.",
		section = displaySection,
		position = 8
	)
	default boolean rulesFromQuestRoute()
	{
		return true;
	}

	@ConfigItem(
		keyName = IMPORT_FROM_QUEST_ROUTE_KEY,
		name = "Import from Quest Route",
		description = "Tick to copy Quest Route's build rules into the Build rules box above. It unticks itself.",
		section = displaySection,
		position = 9
	)
	default boolean importFromQuestRoute()
	{
		return false;
	}

	/** The last version stamp whose update notes were handled; written by the plugin, never shown. */
	@ConfigItem(
		keyName = LAST_SEEN_VERSION,
		name = "",
		description = "",
		hidden = true
	)
	default String lastSeenVersion()
	{
		return "";
	}

	@ConfigItem(
		keyName = "partyShareBuild",
		name = "Share build with party",
		description = "Send your build rules and the levels of those skills to your RuneLite Party,"
			+ " and show the party's builds in a side panel",
		section = partySection,
		position = 0
	)
	default boolean partyShareBuild()
	{
		return false;
	}

	@ConfigItem(
		keyName = "partyShareRisk",
		name = "Tell party when at risk",
		description = "Also show your party a line when your attack style is about to give XP your rules cap",
		section = partySection,
		position = 1
	)
	default boolean partyShareRisk()
	{
		return false;
	}

	@ConfigItem(
		keyName = "partyShareGear",
		name = "Share gear list",
		description = "Also send the names of the items you are wearing and carrying, for the panel's 'who has what' list",
		section = partySection,
		position = 2
	)
	default boolean partyShareGear()
	{
		return false;
	}

	@ConfigItem(
		keyName = GimMoved.NOTICE_KEY,
		name = "",
		description = "Set once the 'Group Ironman features moved' chat note has been shown",
		hidden = true
	)
	default boolean gimMovedNoticeShown()
	{
		return false;
	}

	@ConfigItem(
		keyName = GimMoved.NOTICE_KEY,
		name = "",
		description = "",
		hidden = true
	)
	void gimMovedNoticeShown(boolean shown);
}
