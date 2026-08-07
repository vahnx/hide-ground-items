package com.hidegrounditems;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Font;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.swing.BorderFactory;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.ScrollPaneConstants;
import javax.swing.JSeparator;
import javax.swing.SwingConstants;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;

class HideGroundItemsPanel extends PluginPanel
{
	private static final Color PANEL_BACKGROUND = ColorScheme.DARK_GRAY_COLOR;

	private final HideGroundItemsPlugin plugin;
	private final ItemManager itemManager;

	private final JToggleButton hideAll = new RuneLiteToggle();
	private final JToggleButton hideListed = new RuneLiteToggle();
	private final JToggleButton hideGroundItemLabels = new RuneLiteToggle();
	private final JToggleButton hideGroundItemsPluginItems = new RuneLiteToggle();
	private final HintTextField itemField = new HintTextField("Type items here");
	private final JLabel message = new JLabel();
	private final JTextArea labelWarning = new JTextArea();
	private final JLabel hiddenHeader = sectionHeader("Hidden items");
	private final JPanel searchResults = new JPanel();
	private final JPanel itemList = new JPanel();
	private final JPanel hiddenBody = new JPanel();
	private final HintTextField profileNameField = new HintTextField("Profile name");
	private final HintTextField regionIdsField = new HintTextField("Region IDs (optional)");
	private final JLabel profileMessage = new JLabel();
	private final JPanel profileList = new JPanel();
	private final JPanel profileSearchResults = new JPanel();
	private final JPanel profileItemList = new JPanel();
	private final JPanel profileEditor = new JPanel();
	private final JPanel profileTop = new JPanel(new BorderLayout());
	private final JPanel profileCreateForm = new JPanel(new BorderLayout(0, 3));
	private final JButton profileCreateToggle = new JButton("+");
	private final HintTextField profileSearchField = new HintTextField("Search items to add");
	private final HintTextField profileEditRegionField = new HintTextField("Region IDs (optional)");
	private final HintTextField profileEditNameField = new HintTextField("Profile name");
	private final JButton selectBoundary = new JButton("Select tiles");
	private final JButton clearBoundary = new JButton("Clear");
	private final JLabel boundaryMessage = new JLabel();
	private final JPanel profileViews = new JPanel(new java.awt.CardLayout());
	private final JTabbedPane tabs = new JTabbedPane();
	private final Timer searchTimer;
	private final Timer profileSearchTimer;
	private boolean updating;
	private String editingProfileName;
	private Boolean renderedGroupItemsByName;

	@Inject
	HideGroundItemsPanel(HideGroundItemsPlugin plugin, ItemManager itemManager)
	{
		super(false);
		this.plugin = plugin;
		this.itemManager = itemManager;
		searchTimer = new Timer(250, e -> searchAsYouType());
		searchTimer.setRepeats(false);
		profileSearchTimer = new Timer(250, e -> searchProfileAsYouType());
		profileSearchTimer.setRepeats(false);
		setLayout(new BorderLayout(0, 6));
		setBackground(PANEL_BACKGROUND);
		setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

		JPanel controls = new JPanel();
		controls.setLayout(new java.awt.GridBagLayout());
		controls.setBackground(PANEL_BACKGROUND);
		java.awt.GridBagConstraints controlConstraints = new java.awt.GridBagConstraints();
		controlConstraints.gridx = 0;
		controlConstraints.weightx = 1;
		controlConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
		controlConstraints.anchor = java.awt.GridBagConstraints.WEST;
		controlConstraints.gridy = 0;

		hideAll.addActionListener(e ->
		{
			if (!updating)
			{
				plugin.setHideAll(hideAll.isSelected());
			}
		});

		hideListed.addActionListener(e ->
		{
			if (!updating)
			{
				plugin.setHideListedItems(hideListed.isSelected());
			}
		});

		hideGroundItemLabels.addActionListener(e ->
		{
			if (!updating)
			{
				plugin.setHideGroundItemLabels(hideGroundItemLabels.isSelected());
			}
		});

		hideGroundItemsPluginItems.addActionListener(e ->
		{
			if (!updating)
			{
				plugin.setHideGroundItemsPluginItems(hideGroundItemsPluginItems.isSelected());
			}
		});

		controls.add(toggleRow("Hide all ground items", hideAll), controlConstraints);
		controlConstraints.gridy++;
		controls.add(toggleRow("Hide listed items", hideListed), controlConstraints);
		controlConstraints.gridy++;
		controls.add(toggleRow("Hide ground item labels", hideGroundItemLabels), controlConstraints);
		controlConstraints.gridy++;
		controls.add(toggleRow("<html>Hide Objects From Ground<br>Items Plugin's Hidden List</html>", hideGroundItemsPluginItems), controlConstraints);
		controlConstraints.gridy++;
		labelWarning.setLineWrap(true);
		labelWarning.setWrapStyleWord(true);
		labelWarning.setEditable(false);
		labelWarning.setFocusable(false);
		labelWarning.setOpaque(false);
		labelWarning.setRows(2);
		labelWarning.setColumns(0);
		labelWarning.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
		labelWarning.setFont(new JLabel().getFont());
		labelWarning.setMargin(new java.awt.Insets(2, 0, 2, 0));
		labelWarning.setBorder(new EmptyBorder(2, 0, 4, 0));
		labelWarning.setAlignmentX(LEFT_ALIGNMENT);
		labelWarning.setPreferredSize(new Dimension(PANEL_WIDTH, 34));
		labelWarning.setMinimumSize(new Dimension(0, 34));
		labelWarning.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
		labelWarning.setVisible(false);
		JPanel warningRow = new JPanel(new BorderLayout());
		warningRow.setBackground(PANEL_BACKGROUND);
		warningRow.setAlignmentX(LEFT_ALIGNMENT);
		warningRow.add(labelWarning, BorderLayout.CENTER);
		controls.add(warningRow, controlConstraints);
		controlConstraints.gridy++;

		JPanel addPanel = new JPanel(new BorderLayout(4, 0));
		addPanel.setBackground(PANEL_BACKGROUND);
		itemField.setToolTipText("Enter an item ID or search for an item name");
		itemField.addActionListener(e -> searchOrAddItem());
		itemField.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				onSearchTextChanged();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				onSearchTextChanged();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				onSearchTextChanged();
			}
		});
		addPanel.add(itemField, BorderLayout.CENTER);
		JButton clearButton = new JButton("Clear");
		setSearchButtonSize(clearButton, 64);
		clearButton.setToolTipText("Clear the search field and results");
		clearButton.addActionListener(e -> clearSearch());
		addPanel.add(clearButton, BorderLayout.EAST);
		addPanel.setMinimumSize(new Dimension(0, 28));
		addPanel.setPreferredSize(new Dimension(0, 28));
		addPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		addPanel.setAlignmentX(LEFT_ALIGNMENT);
		message.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		message.setBorder(new EmptyBorder(4, 4, 4, 4));
		message.setAlignmentX(LEFT_ALIGNMENT);
		JPanel controlSection = new JPanel(new BorderLayout(0, 4));
		controlSection.setBackground(PANEL_BACKGROUND);
		controlSection.add(controls, BorderLayout.NORTH);
		JSeparator separator = new JSeparator();
		separator.setForeground(ColorScheme.MEDIUM_GRAY_COLOR);
		separator.setBackground(PANEL_BACKGROUND);
		controlSection.add(separator, BorderLayout.SOUTH);
		add(controlSection, BorderLayout.NORTH);

		searchResults.setLayout(new javax.swing.BoxLayout(searchResults, javax.swing.BoxLayout.Y_AXIS));
		searchResults.setBackground(PANEL_BACKGROUND);
		searchResults.setAlignmentX(LEFT_ALIGNMENT);
		searchResults.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		searchResults.setVisible(false);

		itemList.setLayout(new javax.swing.BoxLayout(itemList, javax.swing.BoxLayout.Y_AXIS));
		itemList.setBackground(PANEL_BACKGROUND);
		itemList.setAlignmentX(LEFT_ALIGNMENT);
		itemList.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		itemList.setVisible(false);
		hiddenHeader.setAlignmentX(LEFT_ALIGNMENT);
		JPanel searchControls = new JPanel();
		searchControls.setLayout(new javax.swing.BoxLayout(searchControls, javax.swing.BoxLayout.Y_AXIS));
		searchControls.setBackground(PANEL_BACKGROUND);
		searchControls.setAlignmentX(LEFT_ALIGNMENT);
		searchControls.add(addPanel);
		searchControls.add(message);

		JPanel searchBody = new JPanel(new BorderLayout());
		searchBody.setBackground(PANEL_BACKGROUND);
		searchBody.add(searchControls, BorderLayout.NORTH);
		searchBody.add(createScrollPane(searchResults), BorderLayout.CENTER);

		hiddenBody.setLayout(new javax.swing.BoxLayout(hiddenBody, javax.swing.BoxLayout.Y_AXIS));
		hiddenBody.setBackground(PANEL_BACKGROUND);
		hiddenBody.setAlignmentX(LEFT_ALIGNMENT);
		hiddenBody.add(hiddenHeader);
		hiddenBody.add(itemList);

		profileList.setLayout(new javax.swing.BoxLayout(profileList, javax.swing.BoxLayout.Y_AXIS));
		profileList.setBackground(PANEL_BACKGROUND);
		profileList.setAlignmentX(LEFT_ALIGNMENT);
		JPanel profileControls = new JPanel(new BorderLayout(4, 0));
		profileControls.setBackground(PANEL_BACKGROUND);
		profileNameField.setToolTipText("Create a new blank profile with this name");
		regionIdsField.setToolTipText("Optional whole-region IDs where this profile is active; separate multiple IDs with commas");
		profileNameField.addActionListener(e -> saveProfile());
		profileControls.add(profileNameField, BorderLayout.CENTER);
		JButton saveProfile = new JButton("Save");
		setSearchButtonSize(saveProfile, 54);
		saveProfile.setToolTipText("Save the current hidden-item list");
		saveProfile.addActionListener(e -> saveProfile());
		JPanel profileActions = new JPanel(new BorderLayout(3, 0));
		profileActions.setBackground(PANEL_BACKGROUND);
		profileActions.add(saveProfile, BorderLayout.WEST);
		JButton importProfile = new JButton("+");
		setActionButtonSize(importProfile);
		importProfile.setForeground(Color.WHITE);
		importProfile.setToolTipText("Import a profile from JSON");
		importProfile.addActionListener(e -> importProfile());
		profileActions.add(importProfile, BorderLayout.EAST);
		if (plugin.isDeveloperMode())
		{
			JButton demoProfile = new JButton("Araxytes");
			setSearchButtonSize(demoProfile, 62);
			demoProfile.setToolTipText("Install the Araxytes demo profile");
			demoProfile.addActionListener(e -> installAraxyteDemoProfile());
			profileActions.add(demoProfile, BorderLayout.CENTER);
		}
		profileControls.add(profileActions, BorderLayout.EAST);
		regionIdsField.setPreferredSize(new Dimension(0, 24));
		profileMessage.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		profileMessage.setBorder(new EmptyBorder(4, 2, 6, 2));
		profileCreateForm.setBackground(PANEL_BACKGROUND);
		profileCreateForm.setBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR));
		profileCreateForm.add(profileControls, BorderLayout.NORTH);
		profileCreateForm.add(createRegionInput(regionIdsField), BorderLayout.CENTER);
		profileCreateForm.setAlignmentX(LEFT_ALIGNMENT);
		profileCreateForm.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
		profileCreateForm.setVisible(false);
		profileTop.setBackground(PANEL_BACKGROUND);
		JPanel profileCreateHeader = new JPanel(new BorderLayout(4, 0));
		profileCreateHeader.setBackground(PANEL_BACKGROUND);
		JLabel createProfileLabel = new JLabel("New blank profile");
		createProfileLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		profileCreateHeader.add(createProfileLabel, BorderLayout.CENTER);
		setActionButtonSize(profileCreateToggle);
		profileCreateToggle.setForeground(ColorScheme.PROGRESS_COMPLETE_COLOR);
		profileCreateToggle.setToolTipText("Create a new blank profile");
		profileCreateToggle.addActionListener(e ->
		{
			boolean visible = !profileCreateForm.isVisible();
			profileCreateForm.setVisible(visible);
			setActionButtonSymbol(profileCreateToggle, visible ? "-" : "+");
			if (visible)
			{
				profileNameField.requestFocusInWindow();
			}
			profileTop.revalidate();
			profileTop.repaint();
		});
		profileCreateHeader.add(profileCreateToggle, BorderLayout.EAST);
		profileTop.add(profileCreateHeader, BorderLayout.NORTH);
		profileTop.add(profileCreateForm, BorderLayout.CENTER);
		profileTop.add(profileMessage, BorderLayout.SOUTH);
		JPanel profileBody = new JPanel(new BorderLayout(0, 4));
		profileBody.setBackground(PANEL_BACKGROUND);
		profileBody.add(profileTop, BorderLayout.NORTH);
		profileEditor.setBackground(PANEL_BACKGROUND);
		profileEditor.setLayout(new BorderLayout(0, 4));
		JPanel editorHeader = new JPanel(new BorderLayout(4, 0));
		editorHeader.setBackground(PANEL_BACKGROUND);
		profileEditNameField.setToolTipText("Edit this profile's name");
		profileEditNameField.setMinimumSize(new Dimension(0, 24));
		profileEditNameField.setPreferredSize(new Dimension(0, 24));
		editorHeader.add(profileEditNameField, BorderLayout.CENTER);
		JButton editorSave = new JButton("Save");
		setSearchButtonSize(editorSave, 54);
		editorSave.addActionListener(e -> saveEditedProfile());
		JButton editorCancel = new JButton("Cancel");
		setSearchButtonSize(editorCancel, 58);
		editorCancel.addActionListener(e -> cancelEditedProfile());
		JPanel editorActions = new JPanel(new BorderLayout(3, 0));
		editorActions.setBackground(PANEL_BACKGROUND);
		editorActions.add(editorSave, BorderLayout.WEST);
		editorActions.add(editorCancel, BorderLayout.EAST);
		editorHeader.add(editorActions, BorderLayout.EAST);
		profileEditor.add(editorHeader, BorderLayout.NORTH);

		JPanel editorContent = new JPanel();
		editorContent.setLayout(new javax.swing.BoxLayout(editorContent, javax.swing.BoxLayout.Y_AXIS));
		editorContent.setBackground(PANEL_BACKGROUND);
		profileEditRegionField.setToolTipText("Optional whole-region IDs where this profile is active");
		profileEditRegionField.setMinimumSize(new Dimension(0, 24));
		profileEditRegionField.setPreferredSize(new Dimension(0, 24));
		editorContent.add(createRegionInput(profileEditRegionField));
		JPanel boundaryControls = new JPanel(new BorderLayout(4, 0));
		boundaryControls.setBackground(PANEL_BACKGROUND);
		selectBoundary.setToolTipText("Enter tile selection mode in the game scene");
		setSearchButtonSize(selectBoundary, 78);
		selectBoundary.addActionListener(e ->
		{
			if (plugin.isBoundarySelectionActive())
			{
				plugin.finishBoundarySelection();
			}
			else if (!plugin.beginBoundarySelection())
			{
				profileMessage.setText("Log in and open a profile editor before selecting tiles.");
			}
			refreshBoundaryControls();
		});
		boundaryControls.add(selectBoundary, BorderLayout.WEST);
		setSearchButtonSize(clearBoundary, 54);
		clearBoundary.setToolTipText("Clear this profile's regions, tiles, and polygons");
		clearBoundary.addActionListener(e -> plugin.clearProfileBoundary());
		boundaryControls.add(clearBoundary, BorderLayout.EAST);
		boundaryMessage.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		boundaryMessage.setBorder(new EmptyBorder(2, 2, 2, 2));
		boundaryControls.add(boundaryMessage, BorderLayout.CENTER);
		boundaryControls.setAlignmentX(LEFT_ALIGNMENT);
		boundaryControls.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		editorContent.add(boundaryControls);
		JPanel profileSearchControls = new JPanel(new BorderLayout(4, 0));
		profileSearchControls.setBackground(PANEL_BACKGROUND);
		profileSearchField.setMinimumSize(new Dimension(0, 24));
		profileSearchField.setPreferredSize(new Dimension(0, 24));
		profileSearchControls.add(profileSearchField, BorderLayout.CENTER);
		JButton clearProfileSearch = new JButton("Clear");
		setSearchButtonSize(clearProfileSearch, 54);
		clearProfileSearch.addActionListener(e ->
		{
			profileSearchField.setText("");
			profileSearchResults.removeAll();
			profileSearchResults.revalidate();
			profileSearchResults.repaint();
		});
		profileSearchControls.add(clearProfileSearch, BorderLayout.EAST);
		profileSearchControls.setAlignmentX(LEFT_ALIGNMENT);
		profileSearchControls.setMinimumSize(new Dimension(0, 28));
		profileSearchControls.setPreferredSize(new Dimension(0, 28));
		profileSearchControls.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		editorContent.add(profileSearchControls);
		JLabel searchHeader = sectionHeader("Search results");
		searchHeader.setVisible(true);
		searchHeader.setAlignmentX(LEFT_ALIGNMENT);
		searchHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		editorContent.add(searchHeader);
		profileSearchResults.setLayout(new javax.swing.BoxLayout(profileSearchResults, javax.swing.BoxLayout.Y_AXIS));
		profileSearchResults.setBackground(PANEL_BACKGROUND);
		profileSearchResults.setAlignmentX(LEFT_ALIGNMENT);
		profileSearchResults.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		editorContent.add(profileSearchResults);
		JLabel itemsHeader = sectionHeader("Profile items");
		itemsHeader.setVisible(true);
		itemsHeader.setAlignmentX(LEFT_ALIGNMENT);
		itemsHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		editorContent.add(itemsHeader);
		profileItemList.setLayout(new javax.swing.BoxLayout(profileItemList, javax.swing.BoxLayout.Y_AXIS));
		profileItemList.setBackground(PANEL_BACKGROUND);
		profileItemList.setAlignmentX(LEFT_ALIGNMENT);
		profileItemList.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		editorContent.add(profileItemList);
		editorContent.setAlignmentX(LEFT_ALIGNMENT);
		editorContent.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		profileEditor.add(createScrollPane(editorContent), BorderLayout.CENTER);

		profileViews.setBackground(PANEL_BACKGROUND);
		profileViews.add(createScrollPane(profileList), "list");
		profileViews.add(profileEditor, "editor");
		profileBody.add(profileViews, BorderLayout.CENTER);
		profileEditor.setVisible(false);
		profileSearchField.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override public void insertUpdate(DocumentEvent e) { profileSearchTimer.restart(); }
			@Override public void removeUpdate(DocumentEvent e) { profileSearchTimer.restart(); }
			@Override public void changedUpdate(DocumentEvent e) { profileSearchTimer.restart(); }
		});

		tabs.setOpaque(true);
		tabs.setBackground(PANEL_BACKGROUND);
		tabs.setForeground(ColorScheme.TEXT_COLOR);
		tabs.setFont(tabs.getFont().deriveFont(Font.BOLD, 12f));
		tabs.setBorder(BorderFactory.createEmptyBorder());
		tabs.setUI(new BasicTabbedPaneUI()
		{
			@Override
			protected Insets getTabInsets(int tabPlacement, int tabIndex)
			{
				return new Insets(5, 14, 5, 14);
			}

			@Override
			protected int calculateTabHeight(int tabPlacement, int tabIndex, int fontHeight)
			{
				return Math.max(30, super.calculateTabHeight(tabPlacement, tabIndex, fontHeight));
			}

			@Override
			protected void paintTabBackground(Graphics graphics, int tabPlacement, int tabIndex,
				int x, int y, int width, int height, boolean isSelected)
			{
				graphics.setColor(isSelected ? ColorScheme.DARKER_GRAY_HOVER_COLOR : PANEL_BACKGROUND);
				graphics.fillRect(x, y, width, height);
				if (isSelected)
				{
					graphics.setColor(ColorScheme.BRAND_ORANGE);
					graphics.fillRect(x, y + height - 2, width, 2);
				}
			}

			@Override
			protected void paintTabBorder(Graphics graphics, int tabPlacement, int tabIndex,
				int x, int y, int width, int height, boolean isSelected)
			{
				graphics.setColor(ColorScheme.DARKER_GRAY_HOVER_COLOR);
				graphics.drawRect(x, y, width - 1, height - 1);
			}

			@Override
			protected void paintContentBorder(Graphics graphics, int tabPlacement,
				int selectedIndex)
			{
				// Keep the tab content flush with the sidepanel.
			}
		});
		tabs.addTab("Search", searchBody);
		tabs.addTab("Hidden", createScrollPane(hiddenBody));
		 tabs.addTab("Profiles", profileBody);
		add(tabs, BorderLayout.CENTER);
		updateTabAvailability();
		refresh();
	}

	private void saveProfile()
	{
		if (!plugin.isRuneScapeProfileAvailable())
		{
			profileMessage.setText("Log in to save profiles.");
			return;
		}

		if (profileNameField.getText().trim().isEmpty())
		{
			profileMessage.setText("Enter a profile name first.");
			return;
		}

		plugin.saveProfile(profileNameField.getText(), parseRegionIds(regionIdsField.getText()));
		profileNameField.setText("");
		regionIdsField.setText("");
		profileCreateForm.setVisible(false);
		setActionButtonSymbol(profileCreateToggle, "+");
		profileTop.revalidate();
		profileTop.repaint();
		profileMessage.setText("Profile saved.");
		refreshProfiles();
	}

	private void importProfile()
	{
		if (!plugin.isRuneScapeProfileAvailable())
		{
			profileMessage.setText("Log in to import profiles.");
			return;
		}

		JTextArea jsonArea = new JTextArea(12, 38);
		jsonArea.setLineWrap(false);
		jsonArea.setWrapStyleWord(false);
		jsonArea.setText("{\n  \"format\": 2,\n  \"name\": \"\",\n  \"hiddenItemIds\": [],\n  \"regionIds\": [],\n  \"tiles\": [],\n  \"polygons\": []\n}");
		int choice = JOptionPane.showConfirmDialog(
			this,
			new JScrollPane(jsonArea),
			"Import profile JSON",
			JOptionPane.OK_CANCEL_OPTION,
			JOptionPane.PLAIN_MESSAGE);
		if (choice != JOptionPane.OK_OPTION)
		{
			return;
		}

		HideGroundItemsPlugin.ProfileImportResult result = plugin.importProfileJson(jsonArea.getText());
		if (result.existing)
		{
			int overwrite = JOptionPane.showConfirmDialog(
				this,
				"A profile named \"" + result.profileName + "\" already exists. Overwrite it?",
				"Overwrite profile",
				JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE);
			if (overwrite == JOptionPane.YES_OPTION)
			{
				result = plugin.importProfileJson(jsonArea.getText(), true);
			}
		}

		profileMessage.setText(result.message);
		if (!result.imported && !result.existing)
		{
			JOptionPane.showMessageDialog(this, result.message, "Import profile", JOptionPane.ERROR_MESSAGE);
		}
		refreshProfiles();
	}

	private void installAraxyteDemoProfile()
	{
		HideGroundItemsPlugin.ProfileImportResult result = plugin.installAraxyteDemoProfile();
		if (result.existing)
		{
			int overwrite = JOptionPane.showConfirmDialog(
				this,
				"A profile named \"Araxytes\" already exists. Overwrite it?",
				"Install Araxytes profile",
				JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE);
			if (overwrite == JOptionPane.YES_OPTION)
			{
				result = plugin.overwriteAraxyteDemoProfile();
			}
		}

		profileMessage.setText(result.message);
		refreshProfiles();
	}

	private void refreshProfiles()
	{
		if (!SwingUtilities.isEventDispatchThread())
		{
			SwingUtilities.invokeLater(this::refreshProfiles);
			return;
		}

		profileList.removeAll();
		List<String> profileNames = plugin.getSavedProfileNames();
		for (String profileName : profileNames)
		{
			JPanel row = new JPanel(new BorderLayout(4, 0));
			row.setBackground(PANEL_BACKGROUND);
			row.setBorder(new EmptyBorder(2, 2, 2, 2));
			JLabel name = new JLabel(profileName);
			name.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			List<Integer> regionIds = plugin.getSavedProfileRegions(profileName);
			String boundarySummary = plugin.getSavedProfileBoundarySummary(profileName);
			if (!regionIds.isEmpty() || !boundarySummary.isEmpty())
			{
				name.setToolTipText((regionIds.isEmpty() ? "" : "Region IDs: " + regionIds)
					+ (boundarySummary.isEmpty() ? "" : (regionIds.isEmpty() ? "" : "; ") + boundarySummary));
			}
			row.add(name, BorderLayout.CENTER);

			JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 3, 0));
			actions.setBackground(PANEL_BACKGROUND);
			JToggleButton active = new RuneLiteToggle();
			active.setSelected(profileName.equals(plugin.getActiveProfileName()));
			active.setToolTipText("Activate this profile");
			active.addActionListener(e ->
			{
				if (active.isSelected())
				{
					plugin.loadProfile(profileName);
					profileMessage.setText("Active profile: " + profileName);
				}
				else
				{
					plugin.unloadProfile();
					profileMessage.setText("No profile active.");
				}
				refreshProfiles();
			});
			actions.add(active);
			JButton edit = new JButton("Edit");
			setSearchButtonSize(edit, 42);
			edit.setToolTipText("Edit this profile");
			edit.addActionListener(e -> beginEditedProfile(profileName));
			actions.add(edit);
			JButton export = new JButton("JSON");
			setSearchButtonSize(export, 44);
			export.setToolTipText("Show this profile as portable JSON");
			export.addActionListener(e -> showExportedProfile(profileName));
			actions.add(export);
			JButton delete = new JButton("-");
			setActionButtonSize(delete);
			delete.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
			delete.setToolTipText("Delete this profile");
			delete.addActionListener(e ->
			{
				int choice = JOptionPane.showConfirmDialog(
					this,
					"Delete the saved profile \"" + profileName + "\"?",
					"Delete profile",
					JOptionPane.YES_NO_OPTION,
					JOptionPane.WARNING_MESSAGE);
				if (choice != JOptionPane.YES_OPTION)
				{
					return;
				}

				plugin.deleteProfile(profileName);
				profileMessage.setText("Deleted: " + profileName);
				refreshProfiles();
			});
			actions.add(delete);
			row.add(actions, BorderLayout.EAST);
			setFixedRowSize(row);
			profileList.add(row);
		}

		if (profileNames.isEmpty())
		{
			profileMessage.setText(plugin.isRuneScapeProfileAvailable()
				? "Save the current hidden-item list as a profile."
				: "Log in to save profiles.");
		}
		else if ("Log in to save profiles.".equals(profileMessage.getText()))
		{
			// The panel can be opened before login. Clear the pre-login message once
			// the saved profiles for the logged-in RuneScape account are available.
			profileMessage.setText("");
		}
		profileList.revalidate();
		profileList.repaint();
	}

	private void showExportedProfile(String profileName)
	{
		JTextArea jsonArea = new JTextArea(16, 42);
		jsonArea.setLineWrap(false);
		jsonArea.setWrapStyleWord(false);
		jsonArea.setEditable(false);
		jsonArea.setText(plugin.exportProfileJson(profileName));
		jsonArea.selectAll();
		JOptionPane.showMessageDialog(this, new JScrollPane(jsonArea),
			"Export profile JSON (Ctrl+C to copy)", JOptionPane.PLAIN_MESSAGE);
	}

	private void beginEditedProfile(String profileName)
	{
		if (!plugin.isRuneScapeProfileAvailable())
		{
			profileMessage.setText("Log in to edit profiles.");
			return;
		}

		editingProfileName = profileName;
		plugin.beginProfileEdit(profileName);
		profileCreateForm.setVisible(false);
		setActionButtonSymbol(profileCreateToggle, "+");
		profileTop.setVisible(false);
		profileEditNameField.setText(profileName);
		profileEditRegionField.setText(joinIds(plugin.getSavedProfileRegions(profileName)));
		profileSearchField.setText("");
		profileSearchResults.removeAll();
		refreshProfileItems();
		((java.awt.CardLayout) profileViews.getLayout()).show(profileViews, "editor");
		profileEditor.setVisible(true);
		profileList.setVisible(false);
		updateTabAvailability();
		refreshBoundaryControls();
		profileEditNameField.requestFocusInWindow();
		profileEditNameField.selectAll();
	}

	private void saveEditedProfile()
	{
		if (editingProfileName == null)
		{
			return;
		}

		String newProfileName = profileEditNameField.getText().trim();
		if (newProfileName.isEmpty())
		{
			profileMessage.setText("Enter a profile name before saving.");
			profileEditNameField.requestFocusInWindow();
			return;
		}

		String savedProfileName = plugin.saveProfileEdit(
			editingProfileName, newProfileName, parseRegionIds(profileEditRegionField.getText()));
		if (savedProfileName == null)
		{
			profileMessage.setText("That profile name is already in use or invalid.");
			profileEditNameField.requestFocusInWindow();
			return;
		}

		profileMessage.setText("Saved: " + savedProfileName);
		editingProfileName = null;
		profileCreateForm.setVisible(false);
		setActionButtonSymbol(profileCreateToggle, "+");
		profileTop.setVisible(true);
		profileEditor.setVisible(false);
		profileList.setVisible(true);
		((java.awt.CardLayout) profileViews.getLayout()).show(profileViews, "list");
		updateTabAvailability();
		refreshBoundaryControls();
		refreshProfiles();
	}

	private void cancelEditedProfile()
	{
		plugin.cancelProfileEdit();
		editingProfileName = null;
		profileCreateForm.setVisible(false);
		setActionButtonSymbol(profileCreateToggle, "+");
		profileTop.setVisible(true);
		profileEditor.setVisible(false);
		profileList.setVisible(true);
		((java.awt.CardLayout) profileViews.getLayout()).show(profileViews, "list");
		updateTabAvailability();
		refreshBoundaryControls();
		refreshProfiles();
	}

	private void refreshBoundaryControls()
	{
		boolean editing = plugin.isProfileEditing();
		selectBoundary.setText(plugin.isBoundarySelectionActive() ? "Finish" : "Select tiles");
		selectBoundary.setToolTipText(plugin.isBoundarySelectionActive()
			? "Finish tile selection (Enter also finishes)"
			: "Enter tile selection mode in the game scene");
		selectBoundary.setEnabled(editing);
		clearBoundary.setEnabled(editing && !plugin.isBoundarySelectionActive());
		boundaryMessage.setText(editing ? plugin.getBoundarySelectionSummary() : "");
	}

	private void updateTabAvailability()
	{
		if (tabs.getTabCount() < 3)
		{
			return;
		}

		boolean editing = plugin.isProfileEditing();
		tabs.setEnabledAt(0, !editing);
		tabs.setEnabledAt(1, !editing);
		tabs.setEnabledAt(2, true);
		String tooltip = editing ? "Finish or cancel profile editing first" : null;
		tabs.setToolTipTextAt(0, tooltip);
		tabs.setToolTipTextAt(1, tooltip);
	}

	private void searchProfileAsYouType()
	{
		String query = profileSearchField.getText().trim();
		if (query.isEmpty())
		{
			profileSearchResults.removeAll();
			profileSearchResults.revalidate();
			profileSearchResults.repaint();
			return;
		}
		plugin.searchItems(query);
	}

	private void refreshProfileItems()
	{
		profileItemList.removeAll();
		List<Integer> ids = new ArrayList<>(plugin.getProfileDraftItemIds());
		ids.sort(Integer::compareTo);
		Map<String, List<Integer>> groupedIds = new LinkedHashMap<>();
		for (int itemId : ids)
		{
			String key = plugin.isGroupItemsByName()
				? normalizeItemName(plugin.getItemName(itemId))
				: String.valueOf(itemId);
			groupedIds.computeIfAbsent(key, ignored -> new ArrayList<>()).add(itemId);
		}

		for (List<Integer> itemIds : groupedIds.values())
		{
			JPanel row = new JPanel(new BorderLayout(4, 0));
			row.setBackground(PANEL_BACKGROUND);
			row.setBorder(new EmptyBorder(2, 2, 2, 2));
			int representativeId = itemIds.get(0);
			JLabel icon = new JLabel();
			icon.setPreferredSize(new Dimension(36, 36));
			net.runelite.client.util.AsyncBufferedImage image = itemManager.getImage(representativeId);
			if (image != null)
			{
				image.addTo(icon);
			}
			row.add(createItemLabel(plugin.getItemName(representativeId), itemIds, 76), BorderLayout.CENTER);
			JButton remove = new JButton("-");
			setActionButtonSize(remove);
			remove.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
			remove.setToolTipText("Remove from profile");
			remove.addActionListener(e ->
			{
				plugin.removeSearchItems(itemIds);
				refreshProfileItems();
			});
			row.add(icon, BorderLayout.WEST);
			row.add(remove, BorderLayout.EAST);
			setFixedRowSize(row);
			profileItemList.add(row);
		}
		profileItemList.revalidate();
		profileItemList.repaint();
	}

	private static String joinIds(List<Integer> ids)
	{
		StringBuilder value = new StringBuilder();
		for (Integer id : ids)
		{
			if (value.length() > 0)
			{
				value.append(", ");
			}
			value.append(id);
		}
		return value.toString();
	}

	private JPanel createRegionInput(HintTextField field)
	{
		JPanel input = new JPanel(new BorderLayout(4, 0));
		input.setBackground(PANEL_BACKGROUND);
		JButton current = new JButton("+");
		setActionButtonSize(current);
		current.setForeground(ColorScheme.PROGRESS_COMPLETE_COLOR);
		setActionButtonSymbol(current, "↓");
		current.setToolTipText("Add the current packed Region ID");
		current.addActionListener(e -> addCurrentRegionId(field));
		input.add(field, BorderLayout.CENTER);
		input.add(current, BorderLayout.EAST);
		input.setAlignmentX(LEFT_ALIGNMENT);
		input.setMinimumSize(new Dimension(0, 24));
		input.setPreferredSize(new Dimension(0, 24));
		input.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		return input;
	}

	private void addCurrentRegionId(HintTextField field)
	{
		Integer regionId = plugin.getCurrentRegionId();
		if (regionId == null)
		{
			profileMessage.setText("Log in before adding the current Region ID.");
			return;
		}

		List<Integer> regionIds = parseRegionIds(field.getText());
		if (!regionIds.contains(regionId))
		{
			regionIds.add(regionId);
		}
		field.setText(joinIds(regionIds));
	}

	private static List<Integer> parseRegionIds(String value)
	{
		List<Integer> regionIds = new ArrayList<>();
		for (String part : value.split(","))
		{
			try
			{
				int regionId = Integer.parseInt(part.trim());
				if (regionId >= 0)
				{
					regionIds.add(regionId);
				}
			}
			catch (NumberFormatException ignored)
			{
				// Ignore incomplete or invalid region IDs while typing.
			}
		}
		return regionIds;
	}

	private static JScrollPane createScrollPane(JPanel content)
	{
		JScrollPane scrollPane = new JScrollPane(new ScrollablePanel(content));
		scrollPane.setBorder(null);
		scrollPane.setViewportBorder(null);
		scrollPane.setBackground(PANEL_BACKGROUND);
		scrollPane.setOpaque(false);
		scrollPane.getViewport().setBackground(PANEL_BACKGROUND);
		scrollPane.getViewport().setBorder(null);
		scrollPane.getVerticalScrollBar().setBorder(null);
		scrollPane.getHorizontalScrollBar().setBorder(null);
		scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
		scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		return scrollPane;
	}

	private static final class ScrollablePanel extends JPanel implements Scrollable
	{
		ScrollablePanel(JPanel content)
		{
			super(new BorderLayout());
			setBackground(PANEL_BACKGROUND);
			add(content, BorderLayout.CENTER);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return orientation == javax.swing.SwingConstants.VERTICAL ? visibleRect.height : visibleRect.width;
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}

	void refresh()
	{
		if (!SwingUtilities.isEventDispatchThread())
		{
			SwingUtilities.invokeLater(this::refresh);
			return;
		}

		updating = true;
		updateTabAvailability();
		refreshProfiles();
		refreshBoundaryControls();
		if (plugin.isProfileEditing())
		{
			refreshProfileItems();
		}
		hideAll.setSelected(plugin.isHideAll());
		hideListed.setSelected(plugin.isHideListedItems());
		hideGroundItemLabels.setSelected(plugin.isHideGroundItemLabels());
		hideGroundItemsPluginItems.setSelected(plugin.isHideGroundItemsPluginItems());
		List<String> overlaps = plugin.getGroundItemsOverlaps();
		if (plugin.isHideGroundItemLabels() && plugin.isGroundItemsPluginActive())
		{
			labelWarning.setText("Item labels from the Ground Items plugin are forcefully disabled.");
		}
		else if (!overlaps.isEmpty())
		{
			labelWarning.setText("Text from hidden items are still being displayed by the Ground Items plugin.");
		}
		labelWarning.setVisible((plugin.isHideGroundItemLabels() && plugin.isGroundItemsPluginActive())
			|| !overlaps.isEmpty());
		if (labelWarning.getParent() != null)
		{
			labelWarning.getParent().revalidate();
			labelWarning.getParent().repaint();
		}
		itemList.removeAll();

		// Profile items are controlled by the active profile toggle and its boundary;
		// only the user's global list belongs in this tab.
		List<Integer> ids = new ArrayList<>(plugin.getGlobalHiddenItemIds());
		java.util.Set<Integer> overlapIds = plugin.getGroundItemsOverlapIds();
		ids.sort(Integer::compareTo);
		Map<String, List<Integer>> groupedIds = new LinkedHashMap<>();
		for (int itemId : ids)
		{
			String key = plugin.isGroupItemsByName()
				? normalizeItemName(plugin.getItemName(itemId))
				: String.valueOf(itemId);
			groupedIds.computeIfAbsent(key, ignored -> new ArrayList<>()).add(itemId);
		}
		for (List<Integer> itemIds : groupedIds.values())
		{
			boolean groundItemsOverlap = itemIds.stream().anyMatch(overlapIds::contains);
			itemList.add(createItemRow(itemIds, groundItemsOverlap));
		}
		hiddenHeader.setVisible(!ids.isEmpty());
		itemList.setVisible(!ids.isEmpty());

		itemList.revalidate();
		itemList.repaint();
		hiddenBody.revalidate();
		hiddenBody.repaint();
		if (hiddenBody.getParent() != null)
		{
			hiddenBody.getParent().revalidate();
			hiddenBody.getParent().repaint();
		}
		if (itemList.getParent() != null)
		{
			itemList.getParent().revalidate();
			itemList.getParent().repaint();
			SwingUtilities.invokeLater(() ->
			{
				itemList.getParent().revalidate();
				itemList.getParent().repaint();
			});
		}
		updating = false;
		boolean groupingChanged = renderedGroupItemsByName == null
			|| renderedGroupItemsByName != plugin.isGroupItemsByName();
		renderedGroupItemsByName = plugin.isGroupItemsByName();
		if (groupingChanged && !itemField.getText().trim().isEmpty())
		{
			plugin.searchItems(itemField.getText());
		}
	}

	void showSearchResults(List<HideGroundItemsPlugin.ItemSearchResult> results)
	{
		if (!SwingUtilities.isEventDispatchThread())
		{
			SwingUtilities.invokeLater(() -> showSearchResults(results));
			return;
		}

		JPanel targetResults = plugin.isProfileEditing() ? profileSearchResults : searchResults;
		targetResults.removeAll();
		for (HideGroundItemsPlugin.ItemSearchResult result : results)
		{
			if (plugin.isRemoveHiddenItemsFromSearch()
				&& plugin.isGroupItemsByName()
				&& result.ids.stream().anyMatch(plugin::isSearchItemHidden))
			{
				continue;
			}

			List<Integer> visibleIds = new ArrayList<>();
			for (int itemId : result.ids)
			{
				if (!plugin.isRemoveHiddenItemsFromSearch() || !plugin.isSearchItemHidden(itemId))
				{
					visibleIds.add(itemId);
				}
			}
			if (visibleIds.isEmpty())
			{
				continue;
			}
			HideGroundItemsPlugin.ItemSearchResult visibleResult = visibleIds.size() == result.ids.size()
				? result
				: new HideGroundItemsPlugin.ItemSearchResult(result.name, visibleIds);

			JPanel row = new JPanel(new BorderLayout(4, 0));
			row.setBackground(PANEL_BACKGROUND);
			row.setBorder(new EmptyBorder(2, 2, 2, 2));

			JLabel icon = new JLabel();
			icon.setPreferredSize(new Dimension(36, 36));
			itemManager.getImage(visibleResult.id).addTo(icon);

			JLabel label = createItemLabel(visibleResult.name, visibleResult.ids,
				plugin.isProfileEditing() ? 76 : 92);
			row.add(label, BorderLayout.CENTER);

			boolean hidden = result.ids.stream().anyMatch(plugin::isSearchItemHidden);
			JButton action = new JButton(hidden ? "-" : "+");
			setActionButtonSize(action);
			action.setForeground(hidden ? ColorScheme.PROGRESS_ERROR_COLOR : ColorScheme.PROGRESS_COMPLETE_COLOR);
			action.setToolTipText(hidden ? "Remove hidden item" : "Add hidden item");
			action.addActionListener(e ->
			{
				if (hidden)
				{
					plugin.removeSearchItems(result.ids);
				}
				else
				{
					plugin.addSearchItems(visibleResult.ids);
				}
				showSearchResults(results);
			});
			row.add(icon, BorderLayout.WEST);
			row.add(action, BorderLayout.EAST);
			setFixedRowSize(row);
			targetResults.add(row);
		}
		boolean hasResults = targetResults.getComponentCount() > 0;
		targetResults.setVisible(hasResults);
		targetResults.revalidate();
		targetResults.repaint();
		if (targetResults.getParent() != null)
		{
			targetResults.getParent().revalidate();
			targetResults.getParent().repaint();
		}
	}

	void showMessage(String text)
	{
		SwingUtilities.invokeLater(() -> message.setText(text));
	}

	private JPanel createItemRow(List<Integer> itemIds, boolean groundItemsOverlap)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setBackground(PANEL_BACKGROUND);
		row.setBorder(new EmptyBorder(2, 2, 2, 2));
		if (groundItemsOverlap)
		{
			row.setToolTipText("Also highlighted by the Ground Items plugin");
		}

		int representativeId = itemIds.get(0);
		JLabel label = createItemLabel(plugin.getItemName(representativeId), itemIds);
		JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 36));
		if (groundItemsOverlap)
		{
			icon.setBorder(BorderFactory.createLineBorder(ColorScheme.PROGRESS_ERROR_COLOR, 2));
		}
		net.runelite.client.util.AsyncBufferedImage image = itemManager.getImage(representativeId);
		if (image != null)
		{
			image.addTo(icon);
		}
		row.add(icon, BorderLayout.WEST);
		row.add(label, BorderLayout.CENTER);

		JButton remove = new JButton("-");
		setActionButtonSize(remove);
		remove.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
		remove.setToolTipText("Remove hidden item group");
		remove.addActionListener(e ->
		{
			plugin.removeHiddenItems(itemIds);
			refreshSearchResults();
		});
		row.add(remove, BorderLayout.EAST);
		setFixedRowSize(row);
		return row;
	}

	private void searchOrAddItem()
	{
		String value = itemField.getText().trim();
		if (value.isEmpty())
		{
			return;
		}

		plugin.searchItems(value);
	}

	private void searchAsYouType()
	{
		String value = itemField.getText().trim();
		if (!value.isEmpty())
		{
			try
			{
				Integer.parseInt(value);
				showSearchResults(Collections.emptyList());
				return;
			}
			catch (NumberFormatException ignored)
			{
				plugin.searchItems(value);
			}
		}
	}

	void refreshSearchResults()
	{
		if (!SwingUtilities.isEventDispatchThread())
		{
			SwingUtilities.invokeLater(this::refreshSearchResults);
			return;
		}

		String query = itemField.getText().trim();
		if (!query.isEmpty())
		{
			plugin.searchItems(query);
		}
	}

	private void onSearchTextChanged()
	{
		searchTimer.restart();
		if (itemField.getText().trim().isEmpty())
		{
			searchTimer.stop();
			showSearchResults(java.util.Collections.emptyList());
		}
	}

	void clearSearch()
	{
		if (!SwingUtilities.isEventDispatchThread())
		{
			SwingUtilities.invokeLater(this::clearSearch);
			return;
		}

		searchTimer.stop();
		itemField.setText("");
		showSearchResults(java.util.Collections.emptyList());
		itemField.requestFocusInWindow();
	}

	private static void setFixedRowSize(JPanel row)
	{
		Dimension size = new Dimension(0, 40);
		row.setMinimumSize(new Dimension(0, 40));
		row.setPreferredSize(size);
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
		row.setAlignmentX(LEFT_ALIGNMENT);
	}

	private static void setActionButtonSize(JButton button)
	{
		Dimension size = new Dimension(26, 24);
		button.setMinimumSize(size);
		button.setPreferredSize(size);
		button.setMaximumSize(size);
		String symbol = button.getText();
		if ("+".equals(symbol) || "-".equals(symbol) || "↓".equals(symbol))
		{
			setActionButtonSymbol(button, symbol);
		}
	}

	private static void setActionButtonSymbol(JButton button, String symbol)
	{
		button.setText(null);
		button.setIcon(new SymbolIcon(symbol));
	}

	private static final class SymbolIcon implements javax.swing.Icon
	{
		private final String symbol;

		private SymbolIcon(String symbol)
		{
			this.symbol = symbol;
		}

		@Override
		public void paintIcon(java.awt.Component component, Graphics graphics, int x, int y)
		{
			Graphics2D graphics2D = (Graphics2D) graphics.create();
			graphics2D.setColor(component.getForeground());
			graphics2D.setStroke(new java.awt.BasicStroke(2f, java.awt.BasicStroke.CAP_ROUND,
				java.awt.BasicStroke.JOIN_ROUND));
			int centerX = x + getIconWidth() / 2;
			int centerY = y + getIconHeight() / 2;
			if ("+".equals(symbol))
			{
				graphics2D.drawLine(centerX - 5, centerY, centerX + 5, centerY);
				graphics2D.drawLine(centerX, centerY - 5, centerX, centerY + 5);
			}
			else if ("-".equals(symbol))
			{
				graphics2D.drawLine(centerX - 5, centerY, centerX + 5, centerY);
			}
			else if ("↓".equals(symbol))
			{
				graphics2D.drawLine(centerX, y + 2, centerX, y + 9);
				graphics2D.drawLine(centerX, y + 9, centerX - 4, y + 5);
				graphics2D.drawLine(centerX, y + 9, centerX + 4, y + 5);
			}
			graphics2D.dispose();
		}

		@Override
		public int getIconWidth()
		{
			return 12;
		}

		@Override
		public int getIconHeight()
		{
			return 12;
		}
	}

	private static void setSearchButtonSize(JButton button, int width)
	{
		Dimension size = new Dimension(width, 24);
		button.setFont(button.getFont().deriveFont(11f));
		button.setMargin(new java.awt.Insets(0, 2, 0, 2));
		button.setMinimumSize(size);
		button.setPreferredSize(size);
		button.setMaximumSize(size);
	}

	private static String escape(String value)
	{
		return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	private static JLabel createItemLabel(String name, List<Integer> itemIds)
	{
		return createItemLabel(name, itemIds, 92);
	}

	private static JLabel createItemLabel(String name, List<Integer> itemIds, int width)
	{
		JLabel label = new JLabel("<html><div style='width: " + width + "px'>" + escape(name) + "</div></html>");
		label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		label.setToolTipText(name + " (IDs: " + formatIds(itemIds) + ")");
		label.setPreferredSize(new Dimension(width, 24));
		return label;
	}

	private static String normalizeItemName(String name)
	{
		String normalized = name == null ? "" : name.trim().toLowerCase();
		return normalized.endsWith(" (noted)")
			? normalized.substring(0, normalized.length() - " (noted)".length())
			: normalized;
	}

	private static String formatIds(List<Integer> itemIds)
	{
		List<Integer> sortedIds = new ArrayList<>(itemIds);
		Collections.sort(sortedIds);
		StringBuilder formatted = new StringBuilder();
		int start = 0;
		while (start < sortedIds.size())
		{
			int end = start;
			while (end + 1 < sortedIds.size() && sortedIds.get(end + 1) == sortedIds.get(end) + 1)
			{
				end++;
			}

			if (formatted.length() > 0)
			{
				formatted.append(", ");
			}
			formatted.append(sortedIds.get(start));
			if (end > start)
			{
				formatted.append('-').append(sortedIds.get(end));
			}
			start = end + 1;
		}
		return formatted.toString();
	}

	private static JPanel toggleRow(String text, JToggleButton toggle)
	{
		JPanel row = new JPanel(new BorderLayout(3, 0));
		row.setBackground(PANEL_BACKGROUND);
		JLabel label = new JLabel(text);
		label.setForeground(ColorScheme.TEXT_COLOR);
		label.setHorizontalAlignment(SwingConstants.LEFT);
		row.add(label, BorderLayout.CENTER);
		row.add(toggle, BorderLayout.EAST);
		int height = text.contains("<br>") ? 38 : 24;
		row.setPreferredSize(new Dimension(0, height));
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
		return row;
	}

	private static JLabel sectionHeader(String text)
	{
		JLabel header = new JLabel(text);
		header.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		header.setBorder(new EmptyBorder(6, 2, 2, 2));
		header.setVisible(false);
		return header;
	}

	private static final class HintTextField extends JTextField
	{
		private final String hint;

		HintTextField(String hint)
		{
			this.hint = hint;
		}

		@Override
		protected void paintComponent(Graphics graphics)
		{
			super.paintComponent(graphics);
			if (getText().isEmpty())
			{
				Graphics2D g = (Graphics2D) graphics.create();
				g.setColor(ColorScheme.LIGHT_GRAY_COLOR);
				g.setFont(getFont().deriveFont(Font.ITALIC, 11f));
				g.drawString(hint, getInsets().left, getBaseline(getWidth(), getHeight()));
				g.dispose();
			}
		}
	}

	private static final class RuneLiteToggle extends JToggleButton
	{
		private static final int WIDTH = 40;
		private static final int HEIGHT = 20;

		RuneLiteToggle()
		{
			setPreferredSize(new Dimension(WIDTH, HEIGHT));
			setMinimumSize(new Dimension(WIDTH, HEIGHT));
			setMaximumSize(new Dimension(WIDTH, HEIGHT));
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setFocusable(false);
			setToolTipText("Toggle setting");
		}

		@Override
		protected void paintComponent(Graphics graphics)
		{
			Graphics2D g = (Graphics2D) graphics.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			int trackWidth = WIDTH - 2;
			int trackHeight = HEIGHT - 6;
			int trackY = (HEIGHT - trackHeight) / 2;
			g.setColor(isSelected() ? ColorScheme.BRAND_ORANGE : ColorScheme.MEDIUM_GRAY_COLOR);
			g.fillRoundRect(1, trackY, trackWidth, trackHeight, trackHeight, trackHeight);

			int knobSize = HEIGHT - 4;
			int knobX = isSelected() ? WIDTH - knobSize - 2 : 2;
			g.setColor(isSelected() ? Color.WHITE : ColorScheme.LIGHT_GRAY_COLOR);
			g.fillOval(knobX, 2, knobSize, knobSize);
			g.dispose();
		}
	}
}
