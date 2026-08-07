package com.hidegrounditems;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("hide-ground-items")
public interface HideGroundItemsConfig extends Config
{
	String GROUP = "hide-ground-items";

	@ConfigItem(
		keyName = "hideRightClickMenuOption",
		name = "Hide Right-Click Menu Option",
		description = "Hide the plugin's Hide Ground Item option from ground-item menus"
	)
	default boolean hideRightClickMenuOption()
	{
		return false;
	}

	@ConfigItem(
		keyName = "groupItemsByName",
		name = "Group items with the same name",
		description = "Combine item variants with the same name in the Search and Hidden tabs"
	)
	default boolean groupItemsByName()
	{
		return true;
	}

	@ConfigItem(
		keyName = "removeHiddenItemsFromSearch",
		name = "Remove hidden items from search",
		description = "Hide already-hidden items from Search instead of showing an inline remove button"
	)
	default boolean removeHiddenItemsFromSearch()
	{
		return true;
	}

}
