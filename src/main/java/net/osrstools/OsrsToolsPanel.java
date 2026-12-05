package net.osrstools;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.osrstools.data.AccountSnapshot;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

class OsrsToolsPanel extends PluginPanel
{
	private static final Color CARD_BG = new Color(30, 30, 30);
	private static final Color ROW_BG = new Color(40, 40, 40);
	private static final Color ROW_HOVER = new Color(55, 55, 55);
	private static final Color ACCENT = ColorScheme.BRAND_ORANGE;

	private final OsrsToolsPlugin plugin;
	private final List<JButton> sendButtons = new ArrayList<>();
	private final List<JButton> loginButtons = new ArrayList<>();

	private final JLabel playerLabel = plainLabel("Log in to capture account data", true);
	private final JLabel combatLabel = plainLabel("—", false);
	private final JLabel qpLabel = plainLabel("—", false);
	private final JLabel totalLabel = plainLabel("—", false);
	private final JLabel typeLabel = plainLabel("—", false);
	private final JLabel locationLabel = plainLabel("—", false);
	private final JLabel statusLabel = plainLabel("", false);

	OsrsToolsPanel(OsrsToolsPlugin plugin)
	{
		super(false);
		this.plugin = plugin;

		setBorder(new EmptyBorder(8, 8, 8, 8));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setLayout(new BorderLayout());

		JPanel content = new JPanel();
		content.setOpaque(false);
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

		content.add(header());
		content.add(gap(8));
		content.add(accountCard());
		content.add(gap(10));
		content.add(sectionTitle("Send"));
		content.add(gap(4));
		content.add(actionButton("quest", "Send quests", null,
			plugin::sendCompletedQuests, true, true));
		content.add(gap(4));
		content.add(actionButton("clog", "Send collection log", null,
			plugin::sendCollectionLog, true, true));
		content.add(gap(4));
		content.add(actionButton("gear", "Send gear to DPS", null,
			plugin::openGearDpsWithWorn, false, true));
		content.add(gap(4));
		content.add(actionButton("copy", "Copy JSON", null,
			plugin::copySnapshot, false, true));
		content.add(gap(10));
		content.add(sectionTitle("Open"));
		content.add(gap(4));
		content.add(linkGrid());
		content.add(gap(10));
		content.add(sectionTitle("Feedback"));
		content.add(gap(4));
		content.add(actionButton("suggest", "Want something added?", null,
			() -> plugin.openTool(OsrsToolsPlugin.SUGGEST_URL), false, false));
		content.add(gap(10));
		content.add(statusCard());
		content.add(Box.createVerticalGlue());

		JScrollPane scroll = new JScrollPane(content);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.getVerticalScrollBar().setPreferredSize(new Dimension(8, 0));
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		scroll.setOpaque(false);
		scroll.getViewport().setOpaque(false);
		add(scroll, BorderLayout.CENTER);
	}

	void showSnapshot(AccountSnapshot snapshot, String status, boolean sendEnabled, boolean loggedIn, boolean sending)
	{
		SwingUtilities.invokeLater(() ->
		{
			String resolved = status == null ? "" : status;
			if (resolved.isEmpty() && !sendEnabled)
			{
				resolved = "Enable “Send snapshots to osrstools.net” in plugin settings.";
			}
			else if (resolved.isEmpty() && !loggedIn)
			{
				resolved = "Log in to send account data.";
			}
			statusLabel.setText("<html><div style='width:180px'>" + escape(resolved) + "</div></html>");

			for (JButton button : sendButtons)
			{
				button.setEnabled(loggedIn && !sending);
			}
			for (JButton button : loginButtons)
			{
				button.setEnabled(loggedIn && !sending);
			}

			if (snapshot == null || snapshot.getPlayer() == null)
			{
				playerLabel.setText("Log in to capture account data");
				combatLabel.setText("—");
				qpLabel.setText("—");
				totalLabel.setText("—");
				typeLabel.setText("—");
				locationLabel.setText("—");
				return;
			}

			AccountSnapshot.PlayerInfo player = snapshot.getPlayer();
			playerLabel.setText(player.getName() == null ? "Unknown player" : player.getName());
			combatLabel.setText(player.getCombatLevel() == null ? "—" : String.valueOf(player.getCombatLevel()));
			qpLabel.setText(String.valueOf(player.getQuestPoints()));
			totalLabel.setText(player.getTotalLevel() == null ? "—" : String.valueOf(player.getTotalLevel()));
			typeLabel.setText(pretty(player.getAccountType()));
			locationLabel.setText(formatLocation(snapshot.getLocation()));
		});
	}

	private JPanel header()
	{
		JPanel panel = cardPanel();
		panel.setLayout(new BorderLayout(8, 0));
		panel.setBorder(new EmptyBorder(10, 10, 10, 10));

		JLabel icon = new JLabel(PanelIcons.get("brand"));
		icon.setVerticalAlignment(SwingConstants.CENTER);

		JPanel text = new JPanel();
		text.setOpaque(false);
		text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));

		JLabel title = new JLabel("OSRSTools");
		title.setForeground(Color.WHITE);
		title.setFont(FontManager.getRunescapeBoldFont().deriveFont(Font.BOLD, 18f));

		JLabel subtitle = new JLabel("Quests · clog · gear");
		subtitle.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		subtitle.setFont(FontManager.getRunescapeSmallFont());

		text.add(title);
		text.add(Box.createVerticalStrut(2));
		text.add(subtitle);

		panel.add(icon, BorderLayout.WEST);
		panel.add(text, BorderLayout.CENTER);
		return panel;
	}

	private JPanel accountCard()
	{
		JPanel panel = cardPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setBorder(new EmptyBorder(10, 10, 10, 10));

		JLabel heading = new JLabel("Account");
		heading.setForeground(ACCENT);
		heading.setFont(FontManager.getRunescapeBoldFont());
		heading.setAlignmentX(LEFT_ALIGNMENT);
		panel.add(heading);
		panel.add(Box.createVerticalStrut(6));

		playerLabel.setFont(FontManager.getRunescapeBoldFont());
		playerLabel.setAlignmentX(LEFT_ALIGNMENT);
		panel.add(playerLabel);
		panel.add(Box.createVerticalStrut(8));

		JPanel grid = new JPanel(new GridLayout(0, 1, 0, 4));
		grid.setOpaque(false);
		grid.setAlignmentX(LEFT_ALIGNMENT);
		grid.add(statRow("stat_combat", "Combat", combatLabel));
		grid.add(statRow("stat_qp", "Quest points", qpLabel));
		grid.add(statRow("stat_total", "Total level", totalLabel));
		grid.add(statRow("stat_account", "Account", typeLabel));
		grid.add(statRow("stat_tile", "Tile", locationLabel));
		panel.add(grid);
		return panel;
	}

	private JPanel linkGrid()
	{
		JPanel panel = new JPanel();
		panel.setOpaque(false);
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setAlignmentX(LEFT_ALIGNMENT);

		panel.add(actionButton("clog", "Collection log", null,
			() -> plugin.openTool(OsrsToolsPlugin.COLLECTION_LOG_URL), false, false));
		panel.add(gap(4));
		panel.add(actionButton("diary", "Diary tracker", null,
			() -> plugin.openTool(OsrsToolsPlugin.DIARIES_URL), false, false));
		panel.add(gap(4));
		panel.add(actionButton("player", "Player lookup", null, plugin::openPlayerLookup, false, true));
		panel.add(gap(4));
		panel.add(actionButton("map", "Map at my tile", null, plugin::openMapAtTile, false, true));
		panel.add(gap(4));
		panel.add(actionButton("site", "osrstools.net", null,
			() -> plugin.openTool(OsrsToolsPlugin.SITE_HOME), false, false));
		return panel;
	}

	private JPanel statusCard()
	{
		JPanel panel = cardPanel();
		panel.setLayout(new BorderLayout());
		panel.setBorder(new EmptyBorder(8, 10, 8, 10));
		statusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		panel.add(statusLabel, BorderLayout.CENTER);
		return panel;
	}

	private JPanel actionButton(
		String icon,
		String title,
		String subtitle,
		Runnable action,
		boolean sendAction,
		boolean requiresLogin)
	{
		JButton button = new JButton();
		button.setLayout(new BorderLayout(8, 0));
		button.setIcon(PanelIcons.get(icon));
		button.setHorizontalAlignment(SwingConstants.LEFT);
		button.setFocusPainted(false);
		button.setBorderPainted(false);
		button.setOpaque(true);
		button.setBackground(ROW_BG);
		button.setForeground(Color.WHITE);
		button.setAlignmentX(LEFT_ALIGNMENT);
		button.setMaximumSize(new Dimension(Integer.MAX_VALUE, subtitle == null ? 36 : 44));
		button.setPreferredSize(new Dimension(10, subtitle == null ? 36 : 44));

		JPanel text = new JPanel();
		text.setOpaque(false);
		text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));

		JLabel titleLabel = new JLabel(title);
		titleLabel.setForeground(Color.WHITE);
		titleLabel.setFont(FontManager.getRunescapeSmallFont());
		text.add(titleLabel);

		if (subtitle != null)
		{
			JLabel sub = new JLabel(subtitle);
			sub.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			sub.setFont(FontManager.getRunescapeSmallFont().deriveFont(11f));
			text.add(Box.createVerticalStrut(1));
			text.add(sub);
		}

		button.add(text, BorderLayout.CENTER);
		button.addActionListener(e -> action.run());
		button.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseEntered(MouseEvent e)
			{
				if (button.isEnabled())
				{
					button.setBackground(ROW_HOVER);
				}
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				button.setBackground(ROW_BG);
			}
		});

		if (sendAction)
		{
			sendButtons.add(button);
		}
		else if (requiresLogin)
		{
			loginButtons.add(button);
		}

		JPanel wrap = new JPanel(new BorderLayout());
		wrap.setOpaque(false);
		wrap.setAlignmentX(LEFT_ALIGNMENT);
		wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, subtitle == null ? 36 : 44));
		wrap.add(button, BorderLayout.CENTER);
		return wrap;
	}

	private static JPanel statRow(String icon, String label, JLabel value)
	{
		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setOpaque(false);

		JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
		left.setOpaque(false);
		JLabel iconLabel = new JLabel(PanelIcons.get(icon));
		JLabel name = plainLabel(label, false);
		name.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		left.add(iconLabel);
		left.add(name);

		value.setHorizontalAlignment(SwingConstants.RIGHT);
		row.add(left, BorderLayout.WEST);
		row.add(value, BorderLayout.EAST);
		return row;
	}

	private static JPanel sectionTitle(String text)
	{
		JLabel label = new JLabel(text.toUpperCase());
		label.setForeground(ACCENT);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setAlignmentX(LEFT_ALIGNMENT);

		JPanel panel = new JPanel(new BorderLayout());
		panel.setOpaque(false);
		panel.setAlignmentX(LEFT_ALIGNMENT);
		panel.add(label, BorderLayout.WEST);
		panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 16));
		return panel;
	}

	private static JPanel cardPanel()
	{
		JPanel panel = new JPanel();
		panel.setBackground(CARD_BG);
		panel.setBorder(BorderFactory.createLineBorder(new Color(45, 45, 45)));
		panel.setAlignmentX(LEFT_ALIGNMENT);
		panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		return panel;
	}

	private static JLabel plainLabel(String text, boolean bold)
	{
		JLabel label = new JLabel(text);
		label.setForeground(Color.WHITE);
		label.setFont(bold ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeSmallFont());
		return label;
	}

	private static JPanel gap(int height)
	{
		JPanel spacer = new JPanel();
		spacer.setOpaque(false);
		spacer.setPreferredSize(new Dimension(0, height));
		spacer.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
		spacer.setAlignmentX(Component.LEFT_ALIGNMENT);
		return spacer;
	}

	private static String formatLocation(AccountSnapshot.TileLocation location)
	{
		if (location == null)
		{
			return "—";
		}
		return location.getX() + ", " + location.getY() + " (p" + location.getPlane() + ")";
	}

	private static String pretty(String value)
	{
		if (value == null || value.isEmpty())
		{
			return "—";
		}
		return value.charAt(0) + value.substring(1).toLowerCase().replace('_', ' ');
	}

	private static String escape(String value)
	{
		return value
			.replace("&", "&amp;")
			.replace("<", "&lt;")
			.replace(">", "&gt;");
	}
}
