package net.osrstools;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import javax.swing.ImageIcon;
import net.runelite.client.util.ImageUtil;

final class PanelIcons
{
	private static final Map<String, ImageIcon> CACHE = new HashMap<>();

	private PanelIcons()
	{
	}

	static ImageIcon get(String name)
	{
		return CACHE.computeIfAbsent(name, PanelIcons::load);
	}

	private static ImageIcon load(String name)
	{
		BufferedImage image = ImageUtil.loadImageResource(OsrsToolsPlugin.class, "icons/" + name + ".png");
		return new ImageIcon(image);
	}
}
