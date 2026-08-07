package com.hidegrounditems;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class HideGroundItemsPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(HideGroundItemsPlugin.class);
		RuneLite.main(args);
	}
}
