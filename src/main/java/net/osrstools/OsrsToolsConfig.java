package net.osrstools;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;

@ConfigGroup(OsrsToolsConfig.GROUP)
public interface OsrsToolsConfig extends Config
{
	String GROUP = "osrstools";
	String SEND_TO_SITE_KEY = "sendToSite";
	/** Must match {@code warning} on {@link #sendToSite()} — shown by settings and the panel Enable button. */
	String SEND_TO_SITE_WARNING =
		"This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers";

	@ConfigSection(
		name = "Export",
		description = "How account data is copied or sent out of RuneLite",
		position = 0
	)
	String exportSection = "export";

	@ConfigItem(
		keyName = SEND_TO_SITE_KEY,
		name = "Send snapshots to osrstools.net",
		description = "Allow sidebar Send buttons to POST your character name, skills, quests, collection log, diaries, and GE offers to osrstools.net.",
		warning = SEND_TO_SITE_WARNING,
		position = 0,
		section = exportSection
	)
	default boolean sendToSite()
	{
		return false;
	}

	@ConfigItem(
		keyName = "copyHotkey",
		name = "Copy snapshot hotkey",
		description = "Copies the live account snapshot JSON to the clipboard",
		position = 1,
		section = exportSection
	)
	default Keybind copyHotkey()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "includeQuests",
		name = "Include quests",
		description = "Add quest completion state and quest points to the clipboard snapshot",
		position = 2,
		section = exportSection
	)
	default boolean includeQuests()
	{
		return true;
	}

	@ConfigItem(
		keyName = "includeEquipment",
		name = "Include worn gear",
		description = "Add equipped item IDs to the clipboard snapshot",
		position = 3,
		section = exportSection
	)
	default boolean includeEquipment()
	{
		return true;
	}

	@ConfigItem(
		keyName = "chatOnCopy",
		name = "Game message on copy",
		description = "Print a game message when a snapshot is copied",
		position = 4,
		section = exportSection
	)
	default boolean chatOnCopy()
	{
		return true;
	}
}
