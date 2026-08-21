package com.hidegrounditems;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Font;
import java.awt.HeadlessException;
import java.awt.Insets;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.BorderFactory;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JSplitPane;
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
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;
import net.runelite.api.gameval.ItemID;

class HideGroundItemsPanel extends PluginPanel
{
	private static final Color PANEL_BACKGROUND = ColorScheme.DARK_GRAY_COLOR;
	private static final Color ACTION_BLUE = new Color(90, 165, 255);
	private static final Color GLOBAL_PROFILE_SCOPE = new Color(55, 85, 135);
	private static final Color SCOPED_PROFILE_SCOPE = new Color(85, 175, 105);
	private static final List<Integer> POPULAR_ITEM_IDS = Arrays.asList(
		ItemID.BONES,
		ItemID.BODYRUNE,
		ItemID.BRONZE_AXE,
		ItemID.LOGS,
		ItemID.COAL,
		ItemID.FEATHER,
		ItemID.RAW_SHRIMP,
		ItemID.ASHES);

	private final HideGroundItemsPlugin plugin;
	private final ItemManager itemManager;

	private final JToggleButton hideAll = new RuneLiteToggle();
	private final JToggleButton hideListed = new RuneLiteToggle();
	private final JToggleButton hideGroundItemLabels = new RuneLiteToggle();
	private final JToggleButton hideGroundItemsPluginItems = new RuneLiteToggle();
	private final JToggleButton showProfileHiddenItems = new RuneLiteToggle();
	private final HintTextField itemField = new HintTextField("Type items here");
	private final JLabel message = new JLabel();
	private final JTextArea labelWarning = new JTextArea();
	private final JLabel hiddenHeader = sectionHeader("Hidden items");
	private final JPanel searchResults = new JPanel();
	private final JPanel itemList = new JPanel();
	private final JPanel hiddenBody = new JPanel();
	private final HintTextField profileNameField = new HintTextField("Profile name");
	private final JLabel profileMessage = new JLabel()
	{
		@Override
		public void setText(String text)
		{
			super.setText(text);
			setVisible(text != null && !text.isEmpty());
		}
	};
	private final JLabel profileEditMessage = new JLabel()
	{
		@Override
		public void setText(String text)
		{
			super.setText(text);
			setVisible(text != null && !text.isEmpty());
		}
	};
	private final JPanel profileList = new JPanel();
	private final JPanel profileSearchResults = new JPanel();
	private final JScrollPane profileSearchScroll = new JScrollPane(profileSearchResults);
	private final JPanel profileItemList = new JPanel();
	private final JScrollPane profileItemScroll = new JScrollPane(profileItemList);
	private final JPanel profileEditor = new JPanel();
	private final JPanel profileTop = new JPanel(new BorderLayout());
	private final JPanel profileCreateForm = new JPanel(new BorderLayout(0, 3));
	private final JButton profileCreateToggle = new JButton("+");
	private final HintTextField profileSearchField = new HintTextField("Search items to add");
	private final HintTextField profileEditRegionField = new HintTextField("Region IDs (optional)");
	private final HintTextField profileEditNameField = new HintTextField("Profile name");
	private final JButton drawTiles = new JButton("Tiles");
	private final JButton drawPolygon = new JButton("Polygons");
	private final JButton clearBoundary = new JButton("Clear");
	private final JPanel profileViews = new JPanel(new java.awt.CardLayout());
	private final JTabbedPane tabs = new JTabbedPane();
	private final Timer searchTimer;
	private final Timer profileSearchTimer;
	private final Timer profileAutoSaveTimer;
	private boolean updating;
	private String editingProfileName;
	private boolean moveGlobalItemsOnSave;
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
		profileAutoSaveTimer = new Timer(900, e -> autoSaveEditedProfile());
		profileAutoSaveTimer.setRepeats(false);
		DocumentListener profileAutoSaveListener = new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent event)
			{
				scheduleProfileAutoSave();
			}

			@Override
			public void removeUpdate(DocumentEvent event)
			{
				scheduleProfileAutoSave();
			}

			@Override
			public void changedUpdate(DocumentEvent event)
			{
				scheduleProfileAutoSave();
			}
		};
		profileEditNameField.getDocument().addDocumentListener(profileAutoSaveListener);
		profileEditRegionField.getDocument().addDocumentListener(profileAutoSaveListener);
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

		showProfileHiddenItems.addActionListener(e ->
		{
			if (!updating)
			{
				plugin.setShowProfileHiddenItemsWhileEditing(showProfileHiddenItems.isSelected());
			}
		});

		hideListed.setToolTipText("Hides items from the global Hidden list and active profiles");
		controls.add(toggleRow("Hide all ground items", hideAll), controlConstraints);
		controlConstraints.gridy++;
		controls.add(toggleRow("Hide listed items", hideListed), controlConstraints);
		controlConstraints.gridy++;
		controls.add(toggleRow("Hide ground item labels", hideGroundItemLabels), controlConstraints);
		controlConstraints.gridy++;
		controls.add(toggleRow("<html>Hide objects from the <b>Ground<br>Items</b> plugin's hidden list</html>", hideGroundItemsPluginItems), controlConstraints);
		controlConstraints.gridy++;
		labelWarning.setLineWrap(true);
		labelWarning.setWrapStyleWord(true);
		labelWarning.setEditable(false);
		labelWarning.setFocusable(false);
		labelWarning.setOpaque(false);
		labelWarning.setRows(2);
		labelWarning.setColumns(0);
		labelWarning.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
		labelWarning.setFont(labelWarning.getFont().deriveFont(Font.PLAIN, 12f));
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
		message.setFont(message.getFont().deriveFont(Font.PLAIN, 12f));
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
		profileNameField.setToolTipText("Create a new profile with this name");
		profileNameField.addActionListener(e -> createProfileDraft());
		profileControls.add(profileNameField, BorderLayout.CENTER);
		JButton saveProfile = new JButton("Create");
		setSearchButtonSize(saveProfile, 58);
		setBoldButtonFont(saveProfile);
		saveProfile.setToolTipText("Create a new profile and open its editor");
		saveProfile.addActionListener(e -> createProfileDraft());
		JPanel profileActions = new JPanel(new BorderLayout(3, 0));
		profileActions.setBackground(PANEL_BACKGROUND);
		profileActions.add(saveProfile, BorderLayout.WEST);
		JButton importProfile = new JButton("Import");
		setSearchButtonSize(importProfile, 54);
		setBoldButtonFont(importProfile);
		importProfile.setForeground(ACTION_BLUE);
		importProfile.setToolTipText("Import profile JSON from the clipboard");
		importProfile.addActionListener(e -> importProfile());
		profileActions.add(importProfile, BorderLayout.EAST);
		profileControls.add(profileActions, BorderLayout.EAST);
		profileMessage.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		profileMessage.setFont(profileMessage.getFont().deriveFont(Font.PLAIN, 12f));
		profileMessage.setBorder(new EmptyBorder(4, 2, 6, 2));
		profileMessage.setVisible(false);
		profileCreateForm.setBackground(PANEL_BACKGROUND);
		profileCreateForm.setBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR));
		profileCreateForm.add(profileControls, BorderLayout.NORTH);
		profileCreateForm.setAlignmentX(LEFT_ALIGNMENT);
		profileCreateForm.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		profileCreateForm.setVisible(false);
		profileTop.setBackground(PANEL_BACKGROUND);
		JPanel profileCreateHeader = new JPanel(new BorderLayout(4, 0));
		profileCreateHeader.setBackground(PANEL_BACKGROUND);
		profileCreateHeader.setBorder(new EmptyBorder(0, 0, 0, 5));
			JLabel createProfileLabel = new JLabel("Create new profile");
		createProfileLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		createProfileLabel.setFont(createProfileLabel.getFont().deriveFont(Font.PLAIN, 13f));
		profileCreateHeader.add(createProfileLabel, BorderLayout.CENTER);
		setActionButtonSize(profileCreateToggle);
		profileCreateToggle.setForeground(ColorScheme.PROGRESS_COMPLETE_COLOR);
		profileCreateToggle.setToolTipText("Create a new profile");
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
		profileEditMessage.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
		profileEditMessage.setFont(profileEditMessage.getFont().deriveFont(Font.PLAIN, 11f));
		profileEditMessage.setBorder(new EmptyBorder(0, 2, 0, 2));
		JButton editorDone = new JButton("Done");
		setSearchButtonSize(editorDone, 54);
		setBoldButtonFont(editorDone);
		editorDone.setToolTipText("Finish editing; changes are saved automatically");
		editorDone.addActionListener(e -> finishEditedProfile());
		editorHeader.add(editorDone, BorderLayout.EAST);
		profileEditor.add(editorHeader, BorderLayout.NORTH);

		JPanel editorContent = new JPanel(new BorderLayout(0, 4));
		editorContent.setBackground(PANEL_BACKGROUND);
		JPanel editorTop = new JPanel();
		editorTop.setLayout(new javax.swing.BoxLayout(editorTop, javax.swing.BoxLayout.Y_AXIS));
		editorTop.setBackground(PANEL_BACKGROUND);
		profileEditRegionField.setToolTipText("Optional whole-region IDs where this profile is active");
		profileEditRegionField.setMinimumSize(new Dimension(0, 24));
		profileEditRegionField.setPreferredSize(new Dimension(0, 24));
		JPanel boundariesPanel = new JPanel(new java.awt.GridBagLayout());
		boundariesPanel.setBackground(PANEL_BACKGROUND);
		javax.swing.border.TitledBorder boundariesBorder = BorderFactory.createTitledBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR), "Draw Boundaries");
		boundariesBorder.setTitleColor(ColorScheme.LIGHT_GRAY_COLOR);
		boundariesBorder.setTitleFont(getFont().deriveFont(Font.PLAIN, 12f));
		boundariesPanel.setBorder(BorderFactory.createCompoundBorder(
			boundariesBorder, new EmptyBorder(1, 2, 2, 2)));
		boundariesPanel.setAlignmentX(LEFT_ALIGNMENT);
		java.awt.GridBagConstraints boundaryConstraints = new java.awt.GridBagConstraints();
		boundaryConstraints.gridx = 0;
		boundaryConstraints.weightx = 1;
		boundaryConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
		boundaryConstraints.anchor = java.awt.GridBagConstraints.WEST;
		boundaryConstraints.insets = new Insets(0, 0, 0, 0);
		JButton moveHiddenItems = new JButton("Move Hidden tab items to this profile");
		setFullWidthProfileButtonSize(moveHiddenItems);
		moveHiddenItems.setToolTipText("Move the entire global Hidden items list into this profile");
		moveHiddenItems.addActionListener(e -> confirmMoveGlobalHiddenItems());
		JPanel moveHiddenRow = new JPanel(new BorderLayout());
		moveHiddenRow.setBackground(PANEL_BACKGROUND);
		moveHiddenRow.setBorder(new EmptyBorder(4, 0, 0, 4));
		moveHiddenRow.setAlignmentX(LEFT_ALIGNMENT);
		moveHiddenRow.setMinimumSize(new Dimension(0, 28));
		moveHiddenRow.setPreferredSize(new Dimension(0, 28));
		moveHiddenRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		moveHiddenRow.add(moveHiddenItems, BorderLayout.CENTER);
		JPanel boundaryControls = new JPanel(new BorderLayout(4, 0));
		boundaryControls.setBackground(PANEL_BACKGROUND);
		setStretchableBoundaryButtonSize(drawTiles, 58);
		setBoldButtonFont(drawTiles);
		drawTiles.setToolTipText("Draw or toggle individual tiles and rectangles");
		drawTiles.addActionListener(e -> toggleBoundarySelection(false));
		setStretchableBoundaryButtonSize(drawPolygon, 70);
		setBoldButtonFont(drawPolygon);
		drawPolygon.setToolTipText("Draw a boundary by clicking polygon vertices");
		drawPolygon.addActionListener(e -> toggleBoundarySelection(true));
		JPanel drawControls = new JPanel(new GridLayout(1, 2, 4, 0));
		drawControls.setBackground(PANEL_BACKGROUND);
		drawControls.add(drawTiles);
		drawControls.add(drawPolygon);
		boundaryControls.add(drawControls, BorderLayout.CENTER);
		setSearchButtonSize(clearBoundary, 54);
		setBoldButtonFont(clearBoundary);
		clearBoundary.setToolTipText("Clear this profile's selected tile boundaries");
		clearBoundary.addActionListener(e -> confirmClearProfileBoundary());
		boundaryControls.add(clearBoundary, BorderLayout.EAST);
		boundaryControls.setAlignmentX(LEFT_ALIGNMENT);
		boundaryControls.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		boundaryConstraints.gridy = 0;
		boundariesPanel.add(boundaryControls, boundaryConstraints);
		boundaryConstraints.gridy++;
		boundariesPanel.add(createRegionInput(profileEditRegionField), boundaryConstraints);
		showProfileHiddenItems.setToolTipText("Show items hidden by the current profile while editing");
		boundaryConstraints.gridy++;
		boundariesPanel.add(toggleRow("Show profile hidden items", showProfileHiddenItems), boundaryConstraints);
		editorTop.add(boundariesPanel);
		editorTop.add(moveHiddenRow);
		editorTop.add(javax.swing.Box.createVerticalStrut(4));
		JPanel profileSearchControls = new JPanel(new BorderLayout(4, 0));
		profileSearchControls.setBackground(PANEL_BACKGROUND);
		profileSearchField.setMinimumSize(new Dimension(0, 24));
		profileSearchField.setPreferredSize(new Dimension(0, 24));
		profileSearchControls.add(profileSearchField, BorderLayout.CENTER);
		JButton clearProfileSearch = new JButton("Clear");
		setSearchButtonSize(clearProfileSearch, 54);
		setBoldButtonFont(clearProfileSearch);
		clearProfileSearch.addActionListener(e ->
		{
			profileSearchField.setText("");
			showPopularItems();
		});
		profileSearchControls.add(clearProfileSearch, BorderLayout.EAST);
		profileSearchControls.setAlignmentX(LEFT_ALIGNMENT);
		profileSearchControls.setMinimumSize(new Dimension(0, 28));
		profileSearchControls.setPreferredSize(new Dimension(0, 28));
		profileSearchControls.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		editorTop.add(profileSearchControls);
		JLabel searchHeader = sectionHeader("Search results");
		searchHeader.setVisible(true);
		searchHeader.setAlignmentX(LEFT_ALIGNMENT);
		searchHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		profileSearchResults.setLayout(new javax.swing.BoxLayout(profileSearchResults, javax.swing.BoxLayout.Y_AXIS));
		profileSearchResults.setBackground(PANEL_BACKGROUND);
		profileSearchResults.setAlignmentX(LEFT_ALIGNMENT);
		profileSearchResults.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		profileSearchScroll.setBorder(null);
		profileSearchScroll.setBackground(PANEL_BACKGROUND);
		profileSearchScroll.setOpaque(false);
		profileSearchScroll.getViewport().setBackground(PANEL_BACKGROUND);
		profileSearchScroll.getViewport().setBorder(null);
		profileSearchScroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
		profileSearchScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		profileSearchScroll.setMinimumSize(new Dimension(0, 0));
		profileSearchScroll.setPreferredSize(new Dimension(0, 150));
		profileSearchScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));
		profileEditMessage.setAlignmentX(LEFT_ALIGNMENT);
		editorTop.add(profileEditMessage);
		editorTop.add(searchHeader);
		editorContent.add(editorTop, BorderLayout.NORTH);

		JLabel itemsHeader = sectionHeader("Profile items");
		itemsHeader.setVisible(true);
		itemsHeader.setAlignmentX(LEFT_ALIGNMENT);
		itemsHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		profileItemList.setLayout(new javax.swing.BoxLayout(profileItemList, javax.swing.BoxLayout.Y_AXIS));
		profileItemList.setBackground(PANEL_BACKGROUND);
		profileItemList.setAlignmentX(LEFT_ALIGNMENT);
		profileItemList.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		configureProfileItemScroll();
		JPanel profileItemsSection = new JPanel(new BorderLayout(0, 2));
		profileItemsSection.setBackground(PANEL_BACKGROUND);
		profileItemsSection.add(itemsHeader, BorderLayout.NORTH);
		profileItemsSection.add(profileItemScroll, BorderLayout.CENTER);

		JSplitPane profileLists = new JSplitPane(
			JSplitPane.VERTICAL_SPLIT, profileSearchScroll, profileItemsSection);
		profileLists.setResizeWeight(0.5);
		profileLists.setDividerSize(4);
		profileLists.setBorder(null);
		profileLists.setBackground(PANEL_BACKGROUND);
		editorContent.add(profileLists, BorderLayout.CENTER);
		profileEditor.add(editorContent, BorderLayout.CENTER);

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
		tabs.setFont(tabs.getFont().deriveFont(Font.PLAIN, 12f));
		tabs.setBorder(BorderFactory.createEmptyBorder());
		tabs.setUI(new BasicTabbedPaneUI()
		{
			@Override
			protected Insets getTabInsets(int tabPlacement, int tabIndex)
			{
				return new Insets(5, 16, 5, 16);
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
		tabs.setToolTipTextAt(2, "Hides items from specific areas only");
		add(tabs, BorderLayout.CENTER);
		updateTabAvailability();
		refresh();
		showPopularItems();
	}

	private void createProfileDraft()
	{
		if (!plugin.isRuneScapeProfileAvailable())
		{
			profileMessage.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
			profileMessage.setText("Log in to create profiles.");
			return;
		}

		String profileName = profileNameField.getText().trim();
		if (profileName.isEmpty())
		{
			profileMessage.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
			profileMessage.setText("Enter a profile name first.");
			return;
		}

		if (!plugin.beginNewProfileEdit(profileName))
		{
			profileMessage.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
			profileMessage.setText(plugin.profileNameExists(profileName)
				? "A profile with this name already exists."
				: "Profile name is invalid");
			return;
		}

		profileMessage.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		profileNameField.setText("");
		profileCreateForm.setVisible(false);
		setActionButtonSymbol(profileCreateToggle, "+");
		profileTop.revalidate();
		profileTop.repaint();
		editingProfileName = null;
		moveGlobalItemsOnSave = false;
		profileTop.setVisible(false);
		profileEditNameField.setText(profileName);
		profileEditRegionField.setText("");
		profileSearchField.setText("");
		showPopularItems();
		refreshProfileItems();
		((java.awt.CardLayout) profileViews.getLayout()).show(profileViews, "editor");
		profileEditor.setVisible(true);
		profileList.setVisible(false);
		updateTabAvailability();
		refreshBoundaryControls();
		profileEditNameField.requestFocusInWindow();
		profileEditNameField.selectAll();
	}

	private void importProfile()
	{
		if (!plugin.isRuneScapeProfileAvailable())
		{
			profileMessage.setText("Log in to import profiles.");
			return;
		}

		String json = readClipboardText();
		if (json == null || json.trim().isEmpty())
		{
			profileMessage.setText("The clipboard does not contain profile JSON.");
			return;
		}

		HideGroundItemsPlugin.ProfileImportResult result = plugin.importProfileJson(json);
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
				result = plugin.importProfileJson(json, true);
			}
		}

		profileMessage.setText(result.message);
		if (!result.imported && !result.existing)
		{
			JOptionPane.showMessageDialog(this, result.message, "Import profile", JOptionPane.ERROR_MESSAGE);
		}
		refreshProfiles();
	}

	private String readClipboardText()
	{
		try
		{
			Transferable contents = Toolkit.getDefaultToolkit().getSystemClipboard().getContents(null);
			if (contents == null || !contents.isDataFlavorSupported(DataFlavor.stringFlavor))
			{
				return null;
			}
			return (String) contents.getTransferData(DataFlavor.stringFlavor);
		}
		catch (HeadlessException | IllegalStateException | java.awt.datatransfer.UnsupportedFlavorException | java.io.IOException ex)
		{
			profileMessage.setText("Unable to read profile JSON from the clipboard.");
			return null;
		}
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
			name.setFont(name.getFont().deriveFont(Font.BOLD, 13f));
			List<Integer> regionIds = plugin.getSavedProfileRegions(profileName);
			String boundarySummary = plugin.getSavedProfileBoundarySummary(profileName);
			boolean hasRegions = !regionIds.isEmpty();
			boolean hasBoundaries = !boundarySummary.isEmpty();
			Color scopeColor = hasRegions || hasBoundaries
				? SCOPED_PROFILE_SCOPE : GLOBAL_PROFILE_SCOPE;
			String scopeTooltip = hasBoundaries
				? "Boundary profile: " + boundarySummary
				: hasRegions ? "Region profile: Region IDs " + regionIds
				: "Global profile: applies everywhere";
			name.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, scopeColor));
			if (!regionIds.isEmpty() || !boundarySummary.isEmpty())
			{
				name.setToolTipText((regionIds.isEmpty() ? "" : "Region IDs: " + regionIds)
					+ (boundarySummary.isEmpty() ? "" : (regionIds.isEmpty() ? "" : "; ") + boundarySummary));
			}
			else
			{
				name.setToolTipText(scopeTooltip);
			}
			row.add(name, BorderLayout.CENTER);

			JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 3, 0));
			actions.setBackground(PANEL_BACKGROUND);
			JToggleButton active = new RuneLiteToggle();
			active.setSelected(plugin.isProfileActive(profileName));
			active.setToolTipText("Activate this profile");
			active.addActionListener(e ->
			{
				plugin.setProfileActive(profileName, active.isSelected());
				profileMessage.setText("");
				refreshProfiles();
			});
			actions.add(active);
			JButton edit = new JButton("Edit");
			setSearchButtonSize(edit, 42);
			setBoldButtonFont(edit);
			edit.setToolTipText("Edit this profile");
			edit.addActionListener(e -> beginEditedProfile(profileName));
			actions.add(edit);
			JButton export = new JButton("Copy");
			setSearchButtonSize(export, 44);
			setBoldButtonFont(export);
			export.setToolTipText("Copy this profile as portable JSON");
			export.addActionListener(e -> copyProfileJson(profileName));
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
				profileMessage.setText("");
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
				? ""
				: "Log in to load your profiles.");
		}
		else if ("Log in to load your profiles.".equals(profileMessage.getText()))
		{
			// The panel can be opened before login. Clear the pre-login message once
			// the saved profiles for the logged-in RuneScape account are available.
			profileMessage.setText("");
		}
		profileList.revalidate();
		profileList.repaint();
	}

	private void copyProfileJson(String profileName)
	{
		try
		{
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
				new StringSelection(plugin.exportProfileJson(profileName)), null);
			profileMessage.setText("Copied JSON for " + profileName);
		}
		catch (HeadlessException | IllegalStateException ex)
		{
			profileMessage.setText("Unable to copy profile JSON to the clipboard.");
		}
	}

	private void beginEditedProfile(String profileName)
	{
		if (!plugin.isRuneScapeProfileAvailable())
		{
			profileMessage.setText("Log in to edit profiles.");
			return;
		}

		editingProfileName = profileName;
		moveGlobalItemsOnSave = false;
		plugin.beginProfileEdit(profileName);
		profileCreateForm.setVisible(false);
		setActionButtonSymbol(profileCreateToggle, "+");
		profileTop.setVisible(false);
		profileEditNameField.setText(profileName);
		profileEditRegionField.setText(joinIds(plugin.getSavedProfileRegions(profileName)));
		profileSearchField.setText("");
		showPopularItems();
		refreshProfileItems();
		((java.awt.CardLayout) profileViews.getLayout()).show(profileViews, "editor");
		profileEditor.setVisible(true);
		profileList.setVisible(false);
		updateTabAvailability();
		refreshBoundaryControls();
		profileEditNameField.requestFocusInWindow();
		profileEditNameField.selectAll();
	}

	void scheduleProfileAutoSave()
	{
		if (!SwingUtilities.isEventDispatchThread())
		{
			SwingUtilities.invokeLater(this::scheduleProfileAutoSave);
			return;
		}

		if (plugin.isProfileEditing())
		{
			profileAutoSaveTimer.restart();
		}
	}

	private boolean autoSaveEditedProfile()
	{
		if (!plugin.isProfileEditing() || plugin.isBoundarySelectionActive())
		{
			return false;
		}

		String newProfileName = profileEditNameField.getText().trim();
		if (newProfileName.isEmpty())
		{
			profileEditMessage.setText("Enter a profile name.");
			return false;
		}

		String savedProfileName = plugin.autoSaveProfileEdit(
			editingProfileName, newProfileName, parseRegionIds(profileEditRegionField.getText()));
		if (savedProfileName == null)
		{
			profileEditMessage.setText("A profile with this name already exists or is invalid.");
			return false;
		}

		editingProfileName = savedProfileName;
		profileEditMessage.setText("");
		if (moveGlobalItemsOnSave)
		{
			plugin.clearGlobalHiddenItems();
			moveGlobalItemsOnSave = false;
		}
		return true;
	}

	private void finishEditedProfile()
	{
		if (!plugin.isProfileEditing())
		{
			return;
		}

		if (plugin.isBoundarySelectionActive())
		{
			plugin.finishBoundarySelection();
		}
		profileAutoSaveTimer.stop();
		if (!autoSaveEditedProfile())
		{
			return;
		}

		plugin.endProfileEdit();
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

	private void confirmMoveGlobalHiddenItems()
	{
		if (!plugin.isProfileEditing())
		{
			return;
		}

		String profileName = profileEditNameField.getText().trim();

		Set<Integer> globalItemIds = plugin.getGlobalHiddenItemIds();
		if (globalItemIds.isEmpty())
		{
			profileMessage.setText("The global Hidden items list is empty.");
			return;
		}

		JPanel iconGrid = createHiddenItemIconGrid(globalItemIds);
		int itemCount = iconGrid.getComponentCount();
		JPanel confirmation = new JPanel(new BorderLayout(0, 8));
		confirmation.setBackground(PANEL_BACKGROUND);
		JLabel confirmationText = new JLabel("<html>Move all " + itemCount
			+ " global Hidden item" + (itemCount == 1 ? "" : "s") + " into \"" + escape(profileName)
			+ "\"?<br><br>The profile will be saved automatically and the global Hidden items list will be cleared.</html>");
		confirmationText.setFont(confirmationText.getFont().deriveFont(Font.PLAIN, 14f));
		confirmationText.setBorder(new EmptyBorder(2, 2, 2, 2));
		confirmation.add(confirmationText, BorderLayout.NORTH);
		int iconRows = Math.max(1, (iconGrid.getComponentCount() + 5) / 6);
		JScrollPane iconScroll = new JScrollPane(iconGrid,
			ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
			ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		iconScroll.setPreferredSize(new Dimension(300, Math.min(240,
			Math.max(48, iconRows * 42 + 8))));
		confirmation.add(iconScroll, BorderLayout.CENTER);
		int choice = JOptionPane.showConfirmDialog(
			this,
			confirmation,
			"Move Hidden items to profile",
			JOptionPane.YES_NO_OPTION,
			JOptionPane.WARNING_MESSAGE);
		if (choice != JOptionPane.YES_OPTION)
		{
			return;
		}

		plugin.replaceProfileDraftWithGlobalHiddenItems();
		moveGlobalItemsOnSave = true;
		autoSaveEditedProfile();
	}

	private JPanel createHiddenItemIconGrid(java.util.Set<Integer> itemIds)
	{
		List<Integer> sortedIds = new ArrayList<>(itemIds);
		sortedIds.sort(Integer::compareTo);
		Map<String, List<Integer>> groupedIds = new LinkedHashMap<>();
		for (int itemId : sortedIds)
		{
			String key = plugin.isGroupItemsByName()
				? normalizeItemName(plugin.getItemName(itemId))
				: String.valueOf(itemId);
			groupedIds.computeIfAbsent(key, ignored -> new ArrayList<>()).add(itemId);
		}

		JPanel iconGrid = new JPanel(new java.awt.GridLayout(0, 6, 4, 4));
		iconGrid.setBackground(PANEL_BACKGROUND);
		for (List<Integer> groupIds : groupedIds.values())
		{
			int itemId = groupIds.get(0);
			JPanel cell = new JPanel(new BorderLayout());
			cell.setBackground(PANEL_BACKGROUND);
			cell.setPreferredSize(new Dimension(40, 36));
			JLabel icon = new JLabel();
			icon.setHorizontalAlignment(SwingConstants.CENTER);
			icon.setPreferredSize(new Dimension(36, 36));
			String itemName = plugin.getItemName(itemId);
			icon.setToolTipText(itemName + " (IDs: " + formatIds(groupIds) + ")");
			net.runelite.client.util.AsyncBufferedImage image = itemManager.getImage(itemId);
			if (image != null)
			{
				image.addTo(icon);
			}
			cell.add(icon, BorderLayout.CENTER);
			iconGrid.add(cell);
		}
		return iconGrid;
	}

	private void refreshBoundaryControls()
	{
		boolean editing = plugin.isProfileEditing();
		boolean loggedIn = plugin.isGameLoggedIn();
		boolean selecting = plugin.isBoundarySelectionActive();
		boolean polygon = plugin.isBoundaryPolygonMode();
		drawTiles.setText(selecting && !polygon ? "Finish" : "Tiles");
		drawPolygon.setText(selecting && polygon ? "Finish" : "Polygons");
		drawTiles.setToolTipText(selecting && !polygon
			? "Finish tile selection (Enter also finishes)"
			: "Draw or toggle individual tiles and rectangles");
		drawPolygon.setToolTipText(selecting && polygon
			? "Finish polygon selection (Enter also finishes)"
			: "Draw a boundary by clicking polygon vertices");
		drawTiles.setEnabled(editing && loggedIn && (!selecting || !polygon));
		drawPolygon.setEnabled(editing && loggedIn && (!selecting || polygon));
		clearBoundary.setEnabled(editing && loggedIn && !plugin.isBoundarySelectionActive());
		if (!loggedIn && editing)
		{
			drawTiles.setToolTipText("Log in to draw tile boundaries");
			drawPolygon.setToolTipText("Log in to draw polygon boundaries");
			clearBoundary.setToolTipText("Log in to clear tile boundaries");
		}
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
			showPopularItems();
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
		current.setForeground(ACTION_BLUE);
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

	private void toggleBoundarySelection(boolean polygon)
	{
		if (plugin.isBoundarySelectionActive())
		{
			if (plugin.isBoundaryPolygonMode() == polygon)
			{
				plugin.finishBoundarySelection();
			}
			return;
		}

		if (!plugin.beginBoundarySelection(polygon))
		{
			profileMessage.setText("Log in and open a profile editor before selecting tiles.");
		}
		refreshBoundaryControls();
	}

	private void confirmClearProfileBoundary()
	{
		int choice = JOptionPane.showConfirmDialog(
			this,
			"Clear all tile boundaries from this profile?",
			"Clear tile boundaries",
			JOptionPane.YES_NO_OPTION,
			JOptionPane.WARNING_MESSAGE);
		if (choice == JOptionPane.YES_OPTION)
		{
			plugin.clearProfileBoundary();
		}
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

	private void configureProfileItemScroll()
	{
		profileItemScroll.setBorder(null);
		profileItemScroll.setBackground(PANEL_BACKGROUND);
		profileItemScroll.setOpaque(false);
		profileItemScroll.getViewport().setBackground(PANEL_BACKGROUND);
		profileItemScroll.getViewport().setBorder(null);
		profileItemScroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
		profileItemScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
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
		showProfileHiddenItems.setSelected(plugin.isShowProfileHiddenItemsWhileEditing());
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
					Set<Integer> globallyHidden = plugin.addSearchItems(visibleResult.ids);
					if (!globallyHidden.isEmpty())
					{
						profileEditMessage.setText(globallyHidden.size() == visibleResult.ids.size()
							? "This item is already in the global Hidden items list."
							: "Some items are already in the global Hidden items list and were skipped.");
					}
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
		if (value.isEmpty())
		{
			showPopularItems();
		}
		else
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
			showPopularItems();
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
		showPopularItems();
		itemField.requestFocusInWindow();
	}

	private void showPopularItems()
	{
		List<HideGroundItemsPlugin.ItemSearchResult> results = new ArrayList<>();
		boolean namesMissing = false;
		for (int itemId : POPULAR_ITEM_IDS)
		{
			String name = plugin.getItemName(itemId);
			if ("Unknown item".equals(name))
			{
				namesMissing = true;
			}
			results.add(new HideGroundItemsPlugin.ItemSearchResult(name, Collections.singletonList(itemId)));
		}
		if (namesMissing)
		{
			plugin.resolveItemNames(POPULAR_ITEM_IDS);
		}
		showSearchResults(results);
	}

	void refreshPopularSearchResults()
	{
		if (!SwingUtilities.isEventDispatchThread())
		{
			SwingUtilities.invokeLater(this::refreshPopularSearchResults);
			return;
		}

		if ((plugin.isProfileEditing() && profileSearchField.getText().trim().isEmpty())
			|| (!plugin.isProfileEditing() && itemField.getText().trim().isEmpty()))
		{
			showPopularItems();
		}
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
		if ("+".equals(symbol) || "-".equals(symbol))
		{
			setActionButtonSymbol(button, symbol);
		}
		setModernButtonStyle(button);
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
			else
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
		button.setFont(button.getFont().deriveFont(Font.PLAIN, 12f));
		button.setMargin(new java.awt.Insets(0, 2, 0, 2));
		button.setMinimumSize(size);
		button.setPreferredSize(size);
		button.setMaximumSize(size);
		setModernButtonStyle(button);
	}

	private static void setStretchableBoundaryButtonSize(JButton button, int minimumWidth)
	{
		button.setFont(button.getFont().deriveFont(Font.PLAIN, 12f));
		button.setMargin(new java.awt.Insets(0, 2, 0, 2));
		button.setMinimumSize(new Dimension(minimumWidth, 24));
		button.setPreferredSize(new Dimension(minimumWidth, 24));
		button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		setModernButtonStyle(button);
	}

	private static void setBoldButtonFont(JButton button)
	{
		button.setFont(button.getFont().deriveFont(Font.BOLD, 12f));
	}

	private static void setModernButtonStyle(JButton button)
	{
		button.setFocusPainted(false);
		button.setOpaque(true);
		button.setContentAreaFilled(true);
		button.setRolloverEnabled(true);
		button.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		button.setForeground(Color.WHITE);
		button.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(0, 4, 0, 4)));
		button.setMargin(new Insets(0, 4, 0, 4));
		button.getModel().addChangeListener(event ->
		{
			javax.swing.ButtonModel model = (javax.swing.ButtonModel) event.getSource();
			Color background = model.isPressed()
				? ColorScheme.DARK_GRAY_COLOR
				: model.isEnabled() && model.isRollover()
					? ColorScheme.DARKER_GRAY_HOVER_COLOR
					: ColorScheme.DARKER_GRAY_COLOR;
			button.setBackground(background);
		});
	}

	private static void setFullWidthProfileButtonSize(JButton button)
	{
		button.setFont(button.getFont().deriveFont(Font.BOLD, 11f));
		button.setMargin(new java.awt.Insets(0, 2, 0, 2));
		button.setMinimumSize(new Dimension(0, 24));
		button.setPreferredSize(new Dimension(0, 24));
		button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		setModernButtonStyle(button);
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
		label.setFont(label.getFont().deriveFont(Font.BOLD, 13f));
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
		label.setFont(label.getFont().deriveFont(Font.PLAIN, 13f));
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
		header.setFont(header.getFont().deriveFont(Font.PLAIN, 12f));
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
				g.setFont(getFont().deriveFont(Font.ITALIC, 12f));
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
