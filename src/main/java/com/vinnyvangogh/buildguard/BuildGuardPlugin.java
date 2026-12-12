package com.vinnyvangogh.buildguard;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ParamID;
import net.runelite.api.ScriptID;
import net.runelite.api.Skill;
import net.runelite.api.StructComposition;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PartyChanged;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.game.ItemManager;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.PartyService;
import net.runelite.client.party.WSClient;
import net.runelite.client.party.events.UserPart;
import net.runelite.client.party.messages.UserSync;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ImageUtil;

/**
 * Build Guard.
 *
 * <p>What is wired so far: the player's build rules (typed into the config
 * panel, read by {@link RuleText}), a chat warning when the selected attack
 * style trains a skill those rules cap, and the opt-in build sharing over
 * RuneLite Party: each member's rules and levels, the at-risk line, and a
 * "who has what" gear list. The Group Ironman extras (banks, the storage log,
 * live stats, search, {@code ::find}) moved to the GIM Utilities plugin; players
 * who had them on get one chat note, see {@link GimMoved}. Party traffic goes
 * only through RuneLite's own {@link PartyService}; this plugin makes no network
 * calls of its own.
 *
 * <p>The quest verdict, quest-start warning and lamp facades are still stubs
 * and still throw: see {@code SkeletonStubsTest}.
 */
@Slf4j
@PluginDescriptor(
	name = "Build Guard",
	description = "Banner, overlay and chat warnings for XP-buffered build caps, optional style hiding and party sharing",
	tags = {"build", "pure", "zerker", "skiller", "xp", "party", "group"}
)
public class BuildGuardPlugin extends Plugin
{
	/** Fewest ticks between two party sends, so a busy inventory cannot spam the relay. */
	private static final int SEND_INTERVAL_TICKS = 5;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private BuildGuardConfig config;

	@Inject
	private Gson gson;

	@Inject
	private PartyService partyService;

	@Inject
	private WSClient wsClient;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private Notifier notifier;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ItemManager itemManager;

	@Inject
	private ConfigManager configManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private EventBus eventBus;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private BuildGuardBannerOverlay bannerOverlay;

	@Inject
	private BuildGuardOverlay statusOverlay;

	private final PartyRoster roster = new PartyRoster();
	private final QuestLockoutStore lockoutStore = new QuestLockoutStore();
	private final QuestRouteRules questRouteRules = new QuestRouteRules();
	/** How long Import waits for Quest Route to answer before saying it is not answering. */
	private static final long IMPORT_REPLY_WAIT_MS = 1_500;

	/** Ticks to keep re-reading XP after a refresh found a skill's XP not loaded yet (login race). */
	private static final int XP_RETRY_TICKS = 10;

	private volatile List<String> ruleLines = Collections.emptyList();
	/** The Build rules box as parsed ("Attack 65, buffer 47,000"), and the pieces it could not read. */
	private volatile List<String> ruleReadBack = Collections.emptyList();
	private volatile List<String> ruleProblems = Collections.emptyList();
	private volatile String importStatus = "";
	private volatile ScheduledFuture<?> importTimeout;
	private volatile int xpRetryTicks;
	/** Set by the last style refresh: a trained, ruled skill's XP was not loaded. */
	private volatile boolean xpUnknown;
	private BuildGuardPartyPanel panel;
	private NavigationButton navButton;

	// Written from config changes (Swing thread) and read on the client
	// thread; each is replaced whole, never mutated, so volatile suffices.
	private volatile List<BuildRule> rules = Collections.emptyList();
	private volatile List<BuildRule> atRisk = Collections.emptyList();
	private volatile String riskReason = "";
	private volatile List<String> gear = Collections.emptyList();
	private volatile WarningSnapshot warningSnapshot = WarningSnapshot.NONE;

	// Client-thread only: combat style widget IDs hidden by this plugin for hiddenForWeaponType.
	private final Set<Integer> hiddenStyleWidgets = new HashSet<>();
	private int hiddenForWeaponType = -1;

	/** Newest first; the side panel's "Recent warnings". Written on the client thread, copied for Swing. */
	private final WarningLog recentWarnings = new WarningLog();
	private volatile PanelStatus panelStatus = PanelStatus.SAFE;

	private volatile String lastSent;
	private volatile boolean dirty;
	private int ticksSinceSend = SEND_INTERVAL_TICKS;
	private volatile boolean gimNoticePending;

	/** Whether this start found the player logged in: with no stored stamp, a fresh install (UpdateNotes). */
	private volatile boolean startedLoggedIn;

	@Provides
	BuildGuardConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(BuildGuardConfig.class);
	}

	@Override
	protected void startUp()
	{
		wsClient.registerMessage(BuildGuardPartyMessage.class);
		overlayManager.add(bannerOverlay);
		overlayManager.add(statusOverlay);
		gimNoticePending = !config.gimMovedNoticeShown()
			&& GimMoved.hadGimOn(key -> configManager.getConfiguration(BuildGuardConfig.GROUP, key));
		panel = new BuildGuardPartyPanel();
		navButton = buildNavButton(panel, config.sidebarPosition());
		reloadRules();
		updateNavButton();
		// Ask Quest Route (if installed) to send its rules now; it also sends on its own startup and changes.
		eventBus.post(new PluginMessage(QuestRouteRules.REQUEST_NAMESPACE, QuestRouteRules.REQUEST_NAME));
		// Installed or turned on mid-session: no LOGGED_IN is coming, so say it now.
		startedLoggedIn = client.getGameState() == GameState.LOGGED_IN;
		clientThread.invokeLater(() ->
		{
			// The rules list is shown even logged out, so it never waits on a stat or style event.
			refreshRuleLines();
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				postUpdateNotes();
				showGimNotice();
				refreshStyleRisk();
				refreshGear();
			}
		});
	}

	@Override
	protected void shutDown()
	{
		wsClient.unregisterMessage(BuildGuardPartyMessage.class);
		overlayManager.remove(bannerOverlay);
		overlayManager.remove(statusOverlay);
		clientToolbar.removeNavigation(navButton);
		roster.clear();
		lockoutStore.clear();
		questRouteRules.clear();
		cancelImportTimeout();
		importStatus = "";
		xpRetryTicks = 0;
		ruleLines = Collections.emptyList();
		ruleReadBack = Collections.emptyList();
		ruleProblems = Collections.emptyList();
		rules = Collections.emptyList();
		atRisk = Collections.emptyList();
		riskReason = "";
		gear = Collections.emptyList();
		warningSnapshot = WarningSnapshot.NONE;
		lastSent = null;
		recentWarnings.clear();
		panelStatus = PanelStatus.SAFE;
		panel = null;
		navButton = null;
		clientThread.invokeLater(this::restoreAllHiddenWidgets);
	}

	WarningSnapshot warningSnapshot()
	{
		return warningSnapshot;
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!BuildGuardConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}
		if (BuildGuardConfig.WHATS_NEW_KEY.equals(event.getKey()))
		{
			if ("true".equals(event.getNewValue()))
			{
				configManager.setConfiguration(BuildGuardConfig.GROUP, BuildGuardConfig.WHATS_NEW_KEY, false);
				clientThread.invokeLater(this::showWhatsNew);
			}
			return;
		}
		if (BuildGuardConfig.IMPORT_FROM_QUEST_ROUTE_KEY.equals(event.getKey()))
		{
			if ("true".equals(event.getNewValue()))
			{
				configManager.setConfiguration(BuildGuardConfig.GROUP, BuildGuardConfig.IMPORT_FROM_QUEST_ROUTE_KEY, false);
				importFromQuestRoute();
			}
			return;
		}
		reloadRules();
		updateNavButton();
		lastSent = null;
		clientThread.invokeLater(() ->
		{
			refreshRuleLines();
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				refreshStyleRisk();
				refreshGear();
			}
		});
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getVarpId() == VarPlayerID.COM_MODE
			|| event.getVarbitId() == VarbitID.COMBAT_WEAPON_CATEGORY
			|| event.getVarbitId() == VarbitID.AUTOCAST_DEFMODE)
		{
			refreshStyleRisk();
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		Skill changed = event.getSkill();
		for (BuildRule rule : rules)
		{
			if (rule.skill() == changed)
			{
				// Level may have moved: keep "Attack 65/75" current whatever the style does.
				refreshRuleLines();
				break;
			}
		}
		if (lockoutStore.snapshot().containsKey(changed))
		{
			refreshStyleRisk();
			return;
		}
		for (BuildRule rule : rules)
		{
			if (rule.skill() == changed)
			{
				refreshStyleRisk();
				return;
			}
		}
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (event.getScriptId() == ScriptID.COMBAT_INTERFACE_SETUP)
		{
			// CS2 just rebuilt the combat tab buttons; re-apply opt-in hides.
			hiddenStyleWidgets.clear();
			refreshStyleRisk();
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.COMBAT_INTERFACE)
		{
			hiddenStyleWidgets.clear();
			refreshStyleRisk();
		}
	}

	@Subscribe
	public void onPluginMessage(PluginMessage event)
	{
		if (questRouteRules.accept(event))
		{
			if (questRouteRules.takeImportReply())
			{
				finishImport();
			}
			reloadRules();
			lastSent = null;
			clientThread.invokeLater(() ->
			{
				refreshRuleLines();
				refreshStyleRisk();
			});
			return;
		}
		if (!lockoutStore.accept(event))
		{
			return;
		}
		clientThread.invokeLater(this::refreshStyleRisk);
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.INV || event.getContainerId() == InventoryID.WORN)
		{
			refreshGear();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			postUpdateNotes();
			showGimNotice();
			xpRetryTicks = XP_RETRY_TICKS;
			refreshRuleLines();
			refreshStyleRisk();
			dirty = true;
		}
		else if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			refreshRuleLines();
			warningSnapshot = WarningSnapshot.NONE;
			atRisk = Collections.emptyList();
			riskReason = "";
			hiddenStyleWidgets.clear();
			hiddenForWeaponType = -1;
			lockoutStore.clear();
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (xpUnknown && xpRetryTicks > 0)
		{
			// A skill's XP was not loaded at the last refresh (stats packet still
			// in flight after login), which reads as blocked. Look again.
			xpRetryTicks--;
			refreshRuleLines();
			refreshStyleRisk();
		}
		ticksSinceSend++;
		if (!dirty || ticksSinceSend < SEND_INTERVAL_TICKS)
		{
			return;
		}
		dirty = false;
		sendIfChanged();
	}

	/** Someone joined the party and asked everyone to resend. */
	@Subscribe
	public void onUserSync(UserSync event)
	{
		lastSent = null;
		dirty = true;
	}

	@Subscribe
	public void onUserPart(UserPart event)
	{
		roster.remove(event.getMemberId());
		redraw();
	}

	@Subscribe
	public void onPartyChanged(PartyChanged event)
	{
		roster.clear();
		lastSent = null;
		dirty = true;
		redraw();
	}

	@Subscribe
	public void onBuildGuardPartyMessage(BuildGuardPartyMessage message)
	{
		if (!config.partyShareBuild())
		{
			// Opted out: neither send nor collect.
			return;
		}
		PartyBuild build = PartyBuildCodec.decode(gson, message.getPayload());
		if (build == null)
		{
			log.debug("ignored unreadable party payload from {}", message.getMemberId());
			return;
		}
		PartyMember member = partyService.getMemberById(message.getMemberId());
		roster.put(message.getMemberId(), member == null ? null : member.getDisplayName(), build);
		redraw();
	}

	private void reloadRules()
	{
		String text = config.buildRules();
		List<String> problems = RuleText.problems(text);
		for (String problem : problems)
		{
			log.debug("build rule not understood: {}", problem);
		}
		ruleProblems = problems;
		List<BuildRule> typed = RuleText.parse(text);
		List<String> readBack = new ArrayList<>();
		for (BuildRule rule : typed)
		{
			readBack.add(RuleText.echo(rule));
		}
		ruleReadBack = readBack;
		rules = syncing() ? questRouteRules.rules() : typed;
	}

	/** Whether Quest Route's rules are in force: the setting is on and Quest Route has sent some. */
	private boolean syncing()
	{
		return config.rulesFromQuestRoute() && questRouteRules.received();
	}

	/**
	 * Import button. Always asks Quest Route for its rules and copies the reply
	 * into the Build rules box (works with sync off). If nothing answers within
	 * {@link #IMPORT_REPLY_WAIT_MS}, says Quest Route is not answering and leaves
	 * the box alone.
	 */
	private void importFromQuestRoute()
	{
		cancelImportTimeout();
		importStatus = "Asking Quest Route for its rules...";
		redraw();
		// Pending first: the bus is synchronous, so the reply can land inside post().
		questRouteRules.beginImport();
		eventBus.post(new PluginMessage(QuestRouteRules.REQUEST_NAMESPACE, QuestRouteRules.REQUEST_NAME));
		if (!questRouteRules.importPending())
		{
			// Already answered inside post().
			return;
		}
		importTimeout = executor.schedule(this::importTimedOut, IMPORT_REPLY_WAIT_MS, TimeUnit.MILLISECONDS);
	}

	/** Quest Route answered an Import: copy its rules into the box. */
	private void finishImport()
	{
		cancelImportTimeout();
		List<BuildRule> sent = questRouteRules.rules();
		configManager.setConfiguration(BuildGuardConfig.GROUP, "buildRules", QuestRouteRules.toText(sent));
		setImportStatus("Imported " + sent.size() + " rules from Quest Route.");
	}

	/** Runs on the executor once the reply wait is over. */
	private void importTimedOut()
	{
		if (questRouteRules.timeOutImport())
		{
			setImportStatus(QuestRouteRules.NOT_ANSWERING);
		}
	}

	private void setImportStatus(String text)
	{
		importStatus = text;
		redraw();
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				consoleLines(Collections.singletonList("Build Guard: " + text));
			}
		});
	}

	private void cancelImportTimeout()
	{
		ScheduledFuture<?> pending = importTimeout;
		if (pending != null)
		{
			pending.cancel(false);
			importTimeout = null;
		}
	}

	/** Client thread. Rebuilds the panel's rules list from the current rules and levels, then redraws. */
	private void refreshRuleLines()
	{
		ruleLines = buildRuleLines();
		redraw();
	}

	/** Client thread. "Attack 65/75" per rule: current level over the cap or goal. */
	private List<String> buildRuleLines()
	{
		boolean loggedIn = client.getGameState() == GameState.LOGGED_IN;
		List<String> out = new ArrayList<>();
		for (BuildRule rule : BuildRule.ordered(rules))
		{
			Skill skill = rule.skill();
			int real = skill == null || !loggedIn ? 0 : client.getRealSkillLevel(skill);
			out.add(ruleLine(rule, real > 0 ? String.valueOf(real) : "?"));
		}
		return out;
	}

	/** One rules-list line; a per-rule buffer override is shown so it is visible which buffer applies. */
	static String ruleLine(BuildRule rule, String level)
	{
		switch (rule.type())
		{
			case BuildRule.NO_XP:
				return rule.skillName() + " " + level + " (no XP at all)";
			case BuildRule.HARD_CAP:
				return rule.skillName() + " " + level + "/" + rule.value()
					+ (rule.hasBuffer() ? " (buffer " + XpTable.format(rule.buffer()) + " xp)" : "");
			case BuildRule.GOAL:
				return rule.skillName() + " " + level + "/" + rule.value() + " (goal)";
			default:
				return rule.skillName() + " " + level + " (" + rule.describe() + ")";
		}
	}

	private void updateNavButton()
	{
		if (!config.partyShareBuild())
		{
			roster.clear();
		}
		// Remove first so a repeat call does not add the button twice.
		clientToolbar.removeNavigation(navButton);
		if (navButton.getPriority() != config.sidebarPosition())
		{
			// Priority is fixed at build time: make a new button for the new position.
			navButton = buildNavButton(panel, config.sidebarPosition());
		}
		// Always shown: the panel lists this account's rules whether or not it is shared.
		clientToolbar.addNavigation(navButton);
		redraw();
	}

	static NavigationButton buildNavButton(BuildGuardPartyPanel panel, int priority)
	{
		return NavigationButton.builder()
			.tooltip("Build Guard: party")
			.icon(icon())
			.priority(priority)
			.panel(panel)
			.build();
	}

	/** Client thread. Recomputes cap-buffer risk, warning snapshot, chat alert and opt-in style hiding. */
	private void refreshStyleRisk()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			warningSnapshot = WarningSnapshot.NONE;
			panelStatus = PanelStatus.SAFE;
			return;
		}
		int weaponType = client.getVarbitValue(VarbitID.COMBAT_WEAPON_CATEGORY);
		int comMode = client.getVarpValue(VarPlayerID.COM_MODE);
		int defCast = client.getVarbitValue(VarbitID.AUTOCAST_DEFMODE);
		List<String> styles = AttackStyleXp.resolveStyles(styleNames(weaponType));
		if (styles.isEmpty())
		{
			styles = AttackStyleXp.fallbackStyles(weaponType);
		}

		Set<Skill> trained = AttackStyleXp.skillsTrained(styles, comMode, defCast);
		String style = AttackStyleXp.styleName(styles, comMode, defCast);
		Map<Skill, QuestLockoutStore.Lockout> lockouts = lockoutStore.snapshot();
		Map<Skill, Integer> levels = realLevels(trained, lockouts);
		SkillXp xp = readSkillXp(levels);
		int buffer = config.xpBuffer();

		StyleGuard.Decision decision = StyleGuard.decide(
			config.enabled(), config.warnAttackStyle(), config.hideCappedStyles(),
			styles, comMode, defCast, rules, xp, levels, buffer, lockouts);
		List<BuildRule> now = decision.assessment.atLimitRules();
		xpUnknown = decision.assessment.anyXpUnknown();
		warningSnapshot = decision.snapshot;

		updateHiddenWidgets(weaponType, decision.hide);

		StyleGuard.Alert alert = StyleGuard.alertFor(atRisk, now, style);
		atRisk = now;
		riskReason = now.isEmpty() ? "" : style + " attack style";
		// The panel reads the same buffer-aware assessment as the banner, so near
		// cap shows amber with the XP left, and at the limit shows red.
		panelStatus = PanelStatus.of(style, decision.assessment);
		if (config.enabled() && config.warnAttackStyle())
		{
			// Logs near-cap and at-limit once per skill and state, not on every XP drop.
			recentWarnings.observe(style, decision.assessment);
		}
		else
		{
			recentWarnings.clear();
		}
		refreshRuleLines();

		// Only on the transition into risk (a style switch, or the first XP drop
		// past the safe limit), so re-reading the same style on a stat change does
		// not repeat the warning every level-up.
		if (alert != null && config.enabled() && config.warnAttackStyle())
		{
			chatMessageManager.queue(QueuedMessage.builder()
				.type(ChatMessageType.GAMEMESSAGE)
				.runeLiteFormattedMessage(alert.chat())
				.build());
			if (config.notifyOnRisk())
			{
				notifier.notify(alert.notification());
			}
		}
		dirty = true;
	}

	/** Client thread. Hides only opt-in capped style widgets and restores ones we hid when safe or turned off. */
	private void updateHiddenWidgets(int weaponType, Set<Integer> shouldHide)
	{
		if (hiddenForWeaponType != weaponType)
		{
			// Weapon changed: game CS2 sets up the new tab; never unhide widgets from an old weapon.
			hiddenStyleWidgets.clear();
			hiddenForWeaponType = weaponType;
		}
		for (Integer id : new ArrayList<>(hiddenStyleWidgets))
		{
			if (!shouldHide.contains(id))
			{
				Widget widget = client.getWidget(id);
				if (widget != null)
				{
					widget.setHidden(false);
				}
				hiddenStyleWidgets.remove(id);
			}
		}
		for (Integer id : shouldHide)
		{
			Widget widget = client.getWidget(id);
			if (widget != null && !widget.isHidden())
			{
				widget.setHidden(true);
				hiddenStyleWidgets.add(id);
			}
		}
	}

	/** Client thread. Restores any combat style widgets this plugin hid before shutting down. */
	private void restoreAllHiddenWidgets()
	{
		if (client.getGameState() == GameState.LOGGED_IN
			&& hiddenForWeaponType == client.getVarbitValue(VarbitID.COMBAT_WEAPON_CATEGORY))
		{
			for (Integer id : hiddenStyleWidgets)
			{
				Widget widget = client.getWidget(id);
				if (widget != null)
				{
					widget.setHidden(false);
				}
			}
		}
		hiddenStyleWidgets.clear();
		hiddenForWeaponType = -1;
	}

	/** The style names the game lists for this weapon type, the way {@code attackstyles} reads them. */
	private List<String> styleNames(int weaponType)
	{
		EnumComposition weaponStyles = client.getEnum(EnumID.WEAPON_STYLES);
		int enumId = weaponStyles.getIntValue(weaponType);
		if (enumId == -1)
		{
			return Collections.emptyList();
		}
		List<String> names = new ArrayList<>();
		for (int structId : client.getEnum(enumId).getIntVals())
		{
			StructComposition struct = client.getStructComposition(structId);
			names.add(struct.getStringValue(ParamID.ATTACK_STYLE_NAME));
		}
		return names;
	}

	private Map<Skill, Integer> realLevels()
	{
		Map<Skill, Integer> out = new EnumMap<>(Skill.class);
		for (BuildRule rule : rules)
		{
			Skill skill = rule.skill();
			if (skill != null)
			{
				out.put(skill, client.getRealSkillLevel(skill));
			}
		}
		return out;
	}

	private Map<Skill, Integer> realLevels(Set<Skill> trained, Map<Skill, QuestLockoutStore.Lockout> lockouts)
	{
		Map<Skill, Integer> out = realLevels();
		for (Skill skill : trained)
		{
			out.putIfAbsent(skill, client.getRealSkillLevel(skill));
		}
		for (Skill skill : lockouts.keySet())
		{
			out.putIfAbsent(skill, client.getRealSkillLevel(skill));
		}
		return out;
	}

	private SkillXp readSkillXp(Map<Skill, Integer> levels)
	{
		Map<Skill, Integer> rawXp = new EnumMap<>(Skill.class);
		for (Skill skill : levels.keySet())
		{
			rawXp.put(skill, client.getSkillExperience(skill));
		}
		return SkillXp.of(levels, rawXp);
	}

	/** Client thread. Names of worn and carried items, only read when the member shares gear. */
	private void refreshGear()
	{
		if (!config.partyShareBuild() || !config.partyShareGear())
		{
			if (!gear.isEmpty())
			{
				gear = Collections.emptyList();
				dirty = true;
			}
			return;
		}
		Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		for (int containerId : new int[]{InventoryID.WORN, InventoryID.INV})
		{
			ItemContainer container = client.getItemContainer(containerId);
			if (container == null)
			{
				continue;
			}
			for (Item item : container.getItems())
			{
				if (item.getId() <= 0)
				{
					continue;
				}
				String name = itemManager.getItemComposition(itemManager.canonicalize(item.getId())).getName();
				if (name != null && !name.isEmpty() && !"null".equalsIgnoreCase(name))
				{
					names.add(name);
				}
			}
		}
		List<String> now = new ArrayList<>(names);
		if (!now.equals(gear))
		{
			gear = now;
			dirty = true;
		}
	}

	/** Client thread. Sends this member's payload if it differs from the last one sent. */
	private void sendIfChanged()
	{
		if (!partyService.isInParty())
		{
			return;
		}
		Map<String, Integer> levels = new LinkedHashMap<>();
		for (Map.Entry<Skill, Integer> e : realLevels().entrySet())
		{
			levels.put(e.getKey().getName(), e.getValue());
		}
		List<String> riskSkills = new ArrayList<>();
		for (BuildRule rule : atRisk)
		{
			riskSkills.add(rule.skillName());
		}
		PartyOutbox.Switches switches = new PartyOutbox.Switches(
			config.partyShareBuild(), config.partyShareGear(), config.partyShareRisk());
		String payload = PartyOutbox.payload(gson, switches, rules, levels, gear, riskSkills, riskReason);
		if (payload == null || Objects.equals(payload, lastSent))
		{
			return;
		}
		partyService.send(new BuildGuardPartyMessage(payload));
		lastSent = payload;
		ticksSinceSend = 0;

		// Show ourselves in the panel straight away rather than waiting on the relay's echo.
		PartyMember local = partyService.getLocalMember();
		PartyBuild self = PartyBuildCodec.decode(gson, payload);
		if (local != null && self != null)
		{
			roster.put(local.getMemberId(), local.getDisplayName(), self);
			redraw();
		}
	}

	private void redraw()
	{
		BuildGuardPartyPanel p = panel;
		if (p == null)
		{
			return;
		}
		BuildGuardPartyPanel.View view = new BuildGuardPartyPanel.View(
			panelStatus, recentWarnings.snapshot(),
			partyService.isInParty(), roster, ruleLines,
			syncing() ? "from Quest Route" : "", config.partyShareBuild(), importStatus,
			ruleReadBack, ruleProblems);
		SwingUtilities.invokeLater(() -> p.render(view));
	}

	/**
	 * Client thread, logged in. Posts the "what's new" lines once per stamp
	 * (version, plus the commit in a dev build), and stores the stamp as seen
	 * even with the setting off, so turning it on later does not bring back notes
	 * for an update long past.
	 */
	private void postUpdateNotes()
	{
		final String commit = BuildInfo.commit();
		final String lastSeen = config.lastSeenVersion();
		if (!UpdateNotes.needsRecord(lastSeen, commit))
		{
			return;
		}
		configManager.setConfiguration(BuildGuardConfig.GROUP, BuildGuardConfig.LAST_SEEN_VERSION,
			UpdateNotes.stamp(commit));
		consoleLines(UpdateNotes.toShow(lastSeen, config.showUpdateNotes(), startedLoggedIn, commit));
		// Only the first login after the start can be a fresh install.
		startedLoggedIn = false;
	}

	/** Client thread. The "Show what's new" switch: the full list, whatever was seen. */
	private void showWhatsNew()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		consoleLines(UpdateNotes.all(BuildInfo.commit()));
	}

	/** Local only: console lines nobody else sees, nothing typed or sent. */
	private void consoleLines(List<String> lines)
	{
		for (int i = 0; i < lines.size(); i++)
		{
			String message = new ChatMessageBuilder()
				.append(i == 0 ? ChatColorType.HIGHLIGHT : ChatColorType.NORMAL)
				.append(lines.get(i))
				.build();
			chatMessageManager.queue(QueuedMessage.builder()
				.type(ChatMessageType.CONSOLE)
				.runeLiteFormattedMessage(message)
				.build());
		}
	}

	/** Client thread, logged in. Shows the "moved" note once, to players who had Group Ironman features on. */
	private void showGimNotice()
	{
		if (!gimNoticePending)
		{
			return;
		}
		gimNoticePending = false;
		config.gimMovedNoticeShown(true);
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.GAMEMESSAGE)
			.runeLiteFormattedMessage(GimMoved.MESSAGE)
			.build());
	}

	/** The bundled icon.png (48x48) scaled to the 16x16 the sidebar draws. */
	static BufferedImage icon()
	{
		return ImageUtil.resizeImage(ImageUtil.loadImageResource(BuildGuardPlugin.class, "icon.png"), 16, 16);
	}
}
