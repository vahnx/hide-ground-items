package com.hidegrounditems;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.awt.geom.Line2D;
import java.io.IOException;
import java.io.InputStream;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import javax.imageio.ImageIO;
import java.util.Collections;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemLayer;
import net.runelite.api.KeyCode;
import net.runelite.api.MenuAction;
import net.runelite.api.Renderable;
import net.runelite.api.Scene;
import net.runelite.api.TileItem;
import net.runelite.api.TileObject;
import net.runelite.api.Tile;
import net.runelite.api.Perspective;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.callback.RenderCallback;
import net.runelite.client.callback.RenderCallbackManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.grounditems.GroundItemsPlugin;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.input.KeyListener;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.input.MouseManager;
import net.runelite.client.util.HotkeyListener;
import net.runelite.client.util.Text;
import net.runelite.client.util.WildcardMatcher;

@Slf4j
@PluginDescriptor(
	name = "Hide Ground Items",
	configName = "hide-ground-items",
	enabledByDefault = true,
	tags = {"ground", "items", "hide", "visibility", "loot"}
)
public class HideGroundItemsPlugin extends Plugin
{
	private static final String HIDDEN_ITEM_IDS_CONFIG_KEY = "hiddenItemIds";
	private static final String SAVED_PROFILES_CONFIG_KEY = "savedProfiles";
	private static final String SAVED_PROFILE_REGIONS_CONFIG_KEY = "savedProfileRegions";
	private static final String SAVED_PROFILE_BOUNDARIES_CONFIG_KEY = "savedProfileBoundaries";
	private static final String ACTIVE_PROFILE_CONFIG_KEY = "activeProfile";
	@Inject
	private Client client;

	@Inject
	private RenderCallbackManager renderCallbackManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ConfigManager configManager;

	@Inject
	private Gson gson;


	@Inject
	private PluginManager pluginManager;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ItemManager itemManager;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private HideGroundItemsConfig config;

	@Inject
	private HideGroundItemsPanel panel;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private HideGroundItemsModelOverlay modelOverlay;

	@Inject
	private HideGroundItemsControlsOverlay controlsOverlay;

	private NavigationButton navigationButton;
	private volatile Set<Integer> hiddenItemIds = Collections.emptySet();
	private volatile Set<Integer> globalHiddenItemIds = Collections.emptySet();
	private volatile Set<String> activeProfileNames = Collections.emptySet();
	private volatile Set<Integer> activeProfileItemIds = Collections.emptySet();
	private volatile List<ActiveProfileData> activeProfiles = Collections.emptyList();
	private volatile Set<Integer> profileDraftItemIds;
	private volatile boolean profileDraftIsNew;
	private volatile boolean profileEditing;
	private volatile String profileEditingName;
	private volatile boolean showProfileHiddenItemsWhileEditing = true;
	private volatile Map<String, Set<Integer>> savedProfiles = Collections.emptyMap();
	private volatile Map<String, Set<Integer>> savedProfileRegions = Collections.emptyMap();
	private volatile Map<String, ProfileBoundary> savedProfileBoundaries = Collections.emptyMap();
	private volatile Set<Integer> pendingHiddenItemIds;
	private boolean hiddenItemIdsLoaded;
	private boolean savedProfilesLoaded;
	private volatile boolean hideAll;
	private volatile boolean hideListedItems;
	private volatile boolean hideGroundItemLabels;
	private volatile boolean hideGroundItemsPluginItems;
	private volatile boolean groupItemsByName;
	private volatile boolean removeHiddenItemsFromSearch;
	private volatile Set<Integer> groundItemsPluginHiddenItemIds = Collections.emptySet();
	private boolean labelsOverridden;
	private String originalItemHighlightMode;
	private CompletableFuture<Void> configWrite = CompletableFuture.completedFuture(null);
	private final Map<Integer, String> itemNames = new ConcurrentHashMap<>();
	private final Map<TileItem, ItemLayer> trackedGroundItems = new ConcurrentHashMap<>();
	private final Map<ItemLayer, Set<TileItem>> itemsByLayer = new ConcurrentHashMap<>();
	private volatile List<ItemSearchResult> searchableItems;
	private volatile ProfileBoundary profileDraftBoundary;
	private volatile Set<TileCoordinate> profileDraftBoundaryPreviewTiles = Collections.emptySet();
	private volatile boolean boundarySelectionActive;
	private volatile Set<TileCoordinate> boundarySelectionTiles = Collections.emptySet();
	private volatile List<TileCoordinate> boundarySelectionVertices = Collections.emptyList();
	private volatile List<List<TileCoordinate>> boundarySelectionPolygons = Collections.emptyList();
	private volatile Set<TileCoordinate> boundarySelectionPreviewTiles = Collections.emptySet();
	private volatile TileCoordinate boundarySelectionAnchor;
	private volatile TileCoordinate hoveredBoundaryTile;
	private volatile boolean boundaryEditingExisting;
	private volatile boolean boundarySelectionFlattened;
	private volatile boolean boundaryPolygonMode;
	private volatile Point pendingBoundaryMousePosition;
	private volatile long pendingBoundaryMouseSequence;
	private final AtomicBoolean boundaryHoverUpdateQueued = new AtomicBoolean();
	private volatile boolean revealHiddenItemsHotkeyPressed;
	private volatile List<RevealItemHitbox> revealItemHitboxes = Collections.emptyList();

	@Inject
	private MouseManager mouseManager;

	@Inject
	private KeyManager keyManager;

	private final HotkeyListener revealHiddenItemsHotkeyListener = new HotkeyListener(
		() -> config.revealHiddenItemsHotkey())
	{
		@Override
		public void hotkeyPressed()
		{
			revealHiddenItemsHotkeyPressed = true;
		}

		@Override
		public void hotkeyReleased()
		{
			revealHiddenItemsHotkeyPressed = false;
			clearRevealItemHitboxes();
		}
	};

	private final MouseAdapter revealHiddenItemsMouseListener = new MouseAdapter()
	{
		@Override
		public MouseEvent mousePressed(MouseEvent event)
		{
			if (!revealHiddenItemsHotkeyPressed || !isCanvasEvent(event)
				|| !isLeftButtonEvent(event))
			{
				return event;
			}

			RevealItemHitbox hitbox = findRevealItemHitbox(event.getPoint());
			if (hitbox == null)
			{
				return event;
			}

			event.consume();
			clientThread.invoke(() ->
			{
				if (hitbox.remove)
				{
					removeHiddenItem(hitbox.itemId);
				}
				else
				{
					addHiddenItem(hitbox.itemId);
				}
				panel.refreshSearchResults();
				clearRevealItemHitboxes();
			});
			return event;
		}
	};

	private final MouseAdapter boundaryMouseListener = new MouseAdapter()
	{
		@Override
		public MouseEvent mousePressed(MouseEvent event)
		{
			if (!boundarySelectionActive || !isCanvasEvent(event))
			{
				return event;
			}

			if (isLeftButtonEvent(event))
			{
				event.consume();
				Point point = event.getPoint();
				clientThread.invoke(() ->
				{
					if (!boundarySelectionActive)
					{
						return;
					}

					// Resolve the press against the actual canvas coordinates on the
					// client thread so scene state cannot be read concurrently with
					// the game renderer.
					updateHoveredBoundaryTile(point, true);
					handleBoundaryLeftClick(event);
				});
			}
			else
			{
				queueBoundaryHoverUpdate(event.getPoint());
			}
			return event;
		}

		@Override
		public MouseEvent mouseDragged(MouseEvent event)
		{
			if (boundarySelectionActive && isCanvasEvent(event))
			{
				queueBoundaryHoverUpdate(event.getPoint());
				if (isLeftButtonEvent(event))
				{
					// Keep a left-button drawing gesture from reaching RuneLite's
					// normal world/camera handling while the editor is active.
					event.consume();
				}
			}
			return event;
		}

		@Override
		public MouseEvent mouseReleased(MouseEvent event)
		{
			if (boundarySelectionActive && isCanvasEvent(event) && isLeftButtonEvent(event))
			{
				event.consume();
			}
			return event;
		}

		@Override
		public MouseEvent mouseClicked(MouseEvent event)
		{
			// MouseManager dispatches the completed click separately from press
			// and release. Consume it as well so the game cannot interpret a
			// polygon/tile point as Walk Here or another world action.
			if (boundarySelectionActive && isCanvasEvent(event) && isLeftButtonEvent(event))
			{
				event.consume();
			}
			return event;
		}

		@Override
		public MouseEvent mouseMoved(MouseEvent event)
		{
			if (boundarySelectionActive && isCanvasEvent(event))
			{
				queueBoundaryHoverUpdate(event.getPoint());
			}
			return event;
		}
	};

	private boolean isCanvasEvent(MouseEvent event)
	{
		return event != null && client.getCanvas() != null
			&& event.getComponent() == client.getCanvas();
	}

	private static boolean isLeftButtonEvent(MouseEvent event)
	{
		return event != null && (event.getButton() == MouseEvent.BUTTON1
			|| (event.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) != 0);
	}

	private void queueBoundaryHoverUpdate(Point mousePosition)
	{
		if (mousePosition == null)
		{
			return;
		}

		pendingBoundaryMousePosition = new Point(mousePosition);
		pendingBoundaryMouseSequence++;
		if (boundaryHoverUpdateQueued.compareAndSet(false, true))
		{
			clientThread.invokeLater(this::processBoundaryHoverUpdate);
		}
	}

	private void processBoundaryHoverUpdate()
	{
		long processedSequence = pendingBoundaryMouseSequence;
		Point mousePosition = pendingBoundaryMousePosition;
		if (boundarySelectionActive && mousePosition != null)
		{
			updateHoveredBoundaryTile(mousePosition, false);
		}

		boundaryHoverUpdateQueued.set(false);
		if (processedSequence != pendingBoundaryMouseSequence
			&& boundaryHoverUpdateQueued.compareAndSet(false, true))
		{
			clientThread.invokeLater(this::processBoundaryHoverUpdate);
		}
	}

	private final KeyListener boundaryKeyListener = new KeyListener()
	{
		@Override
		public void keyPressed(KeyEvent event)
		{
			if (!boundarySelectionActive)
			{
				return;
			}

			if (event.getKeyCode() == KeyEvent.VK_ESCAPE)
			{
				cancelBoundarySelection();
				event.consume();
			}
			else if (event.getKeyCode() == KeyEvent.VK_ENTER)
			{
				finishBoundarySelection();
				event.consume();
			}
		}

		@Override public void keyTyped(KeyEvent event) { }
		@Override public void keyReleased(KeyEvent event) { }

		@Override
		public void focusLost()
		{
			// Moving focus to the sidepanel is required to press Finish or Cancel.
			// Escape and the explicit panel controls handle selection termination.
		}
	};

	private final RenderCallback renderCallback = new RenderCallback()
	{
		@Override
		public boolean addEntity(Renderable renderable, boolean drawingUI)
		{
			return shouldDraw(renderable, drawingUI);
		}

		@Override
		public boolean drawObject(Scene scene, TileObject object)
		{
			if (!(object instanceof ItemLayer))
			{
				return true;
			}

			ItemLayer itemLayer = (ItemLayer) object;
			boolean hasHiddenItem = false;
			for (Renderable renderable : new Renderable[]{itemLayer.getBottom(), itemLayer.getMiddle(), itemLayer.getTop()})
			{
				if (renderable instanceof TileItem)
				{
					TileItem item = (TileItem) renderable;
					trackGroundItem(item, itemLayer);
					if (isHiddenForRender(item))
					{
						// The public render callback can only suppress the complete item layer.
						// Do not allow a hidden item to leak when it shares a tile with another item.
						hasHiddenItem = true;
					}
				}
			}
			return !hasHiddenItem;
		}
	};

	@Override
	protected void startUp() throws Exception
	{
		updateState();
		mouseManager.registerMouseListener(boundaryMouseListener);
		mouseManager.registerMouseListener(revealHiddenItemsMouseListener);
		keyManager.registerKeyListener(boundaryKeyListener);
		keyManager.registerKeyListener(revealHiddenItemsHotkeyListener);
		renderCallbackManager.register(renderCallback);
		overlayManager.add(modelOverlay);
		overlayManager.add(controlsOverlay);
		trackCurrentGroundItems();
		updateGroundItemLabels();

		navigationButton = NavigationButton.builder()
			.tooltip("Hide Ground Items")
			.icon(createIcon())
			.priority(5)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navigationButton);
	}

	@Override
	protected void shutDown() throws Exception
	{
		cancelBoundarySelection();
		mouseManager.unregisterMouseListener(boundaryMouseListener);
		mouseManager.unregisterMouseListener(revealHiddenItemsMouseListener);
		keyManager.unregisterKeyListener(boundaryKeyListener);
		keyManager.unregisterKeyListener(revealHiddenItemsHotkeyListener);
		renderCallbackManager.unregister(renderCallback);
		overlayManager.remove(modelOverlay);
		overlayManager.remove(controlsOverlay);
		revealHiddenItemsHotkeyPressed = false;
		clearRevealItemHitboxes();
		trackedGroundItems.clear();
		itemsByLayer.clear();
		restoreGroundItemLabels(false);
		if (navigationButton != null)
		{
			clientToolbar.removeNavigation(navigationButton);
			navigationButton = null;
		}
		hiddenItemIdsLoaded = false;
		globalHiddenItemIds = Collections.emptySet();
		activeProfileNames = Collections.emptySet();
		activeProfileItemIds = Collections.emptySet();
		activeProfiles = Collections.emptyList();
		profileDraftBoundaryPreviewTiles = Collections.emptySet();
		savedProfilesLoaded = false;
		savedProfiles = Collections.emptyMap();
		savedProfileRegions = Collections.emptyMap();
		savedProfileBoundaries = Collections.emptyMap();
		pendingHiddenItemIds = null;
	}

	@Override
	public void resetConfiguration()
	{
		configManager.unsetConfiguration(HideGroundItemsConfig.GROUP, "hideAll");
		configManager.unsetConfiguration(HideGroundItemsConfig.GROUP, "hideListedItems");
		configManager.unsetConfiguration(HideGroundItemsConfig.GROUP, "hideGroundItemLabels");
		configManager.unsetConfiguration(HideGroundItemsConfig.GROUP, "showLabels");
		configManager.unsetConfiguration(HideGroundItemsConfig.GROUP, "hideGroundItemsPluginItems");
		// Write the intended defaults explicitly so the Config panel immediately reflects
		// the reset, including when the reset is performed before entering the game.
		configManager.setConfiguration(HideGroundItemsConfig.GROUP, "groupItemsByName", true);
		configManager.setConfiguration(HideGroundItemsConfig.GROUP, "removeHiddenItemsFromSearch", true);

		restoreGroundItemLabels(false);
		hideAll = false;
		hideListedItems = true;
		hideGroundItemLabels = false;
		hideGroundItemsPluginItems = false;
		groupItemsByName = true;
		removeHiddenItemsFromSearch = true;
		groundItemsPluginHiddenItemIds = Collections.emptySet();
		updateGroundItemLabels();
		panel.refresh();
	}

	@Subscribe
	public void onConfigChanged(net.runelite.client.events.ConfigChanged event)
	{
		if (event.getGroup().equals(HideGroundItemsConfig.GROUP)
			&& event.getKey().equals(HIDDEN_ITEM_IDS_CONFIG_KEY))
		{
			Set<Integer> pendingIds = pendingHiddenItemIds;
			if (pendingIds != null)
			{
				if (serializeHiddenItemIds(pendingIds).equals(event.getNewValue()))
				{
					pendingHiddenItemIds = null;
				}
				return;
			}

			updateState();
			panel.refresh();
		}
		else if (event.getGroup().equals(HideGroundItemsConfig.GROUP)
			&& (event.getKey().equals(SAVED_PROFILES_CONFIG_KEY)
				|| event.getKey().equals(SAVED_PROFILE_REGIONS_CONFIG_KEY)
				|| event.getKey().equals(SAVED_PROFILE_BOUNDARIES_CONFIG_KEY)))
		{
			savedProfilesLoaded = false;
			updateState();
			panel.refresh();
		}
		else if (event.getGroup().equals(HideGroundItemsConfig.GROUP)
			&& event.getKey().equals(ACTIVE_PROFILE_CONFIG_KEY))
		{
			// Profile definitions and the active-profile list are written as separate
			// queued config updates. Reload the active list when its own update arrives;
			// otherwise an earlier profile-definition event can leave the runtime cache
			// temporarily (or permanently) without the profile being edited.
			loadActiveProfile();
			panel.refresh();
		}
		else if (event.getGroup().equals(HideGroundItemsConfig.GROUP)
			|| event.getGroup().equals("grounditems"))
		{
			updateState();
			updateGroundItemLabels();
			panel.refresh();
			panel.refreshSearchResults();
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		pendingHiddenItemIds = null;
		hiddenItemIdsLoaded = false;
		savedProfilesLoaded = false;
		savedProfiles = Collections.emptyMap();
		savedProfileRegions = Collections.emptyMap();
		savedProfileBoundaries = Collections.emptyMap();
		activeProfileNames = Collections.emptySet();
		activeProfileItemIds = Collections.emptySet();
		activeProfiles = Collections.emptyList();
		profileDraftItemIds = null;
		profileDraftIsNew = false;
		profileEditingName = null;
		showProfileHiddenItemsWhileEditing = true;
		profileEditing = false;
		profileDraftBoundary = null;
		profileDraftBoundaryPreviewTiles = Collections.emptySet();
		cancelBoundarySelection();
		updateState();
		panel.refresh();
	}

	@Subscribe
	public void onPluginChanged(PluginChanged event)
	{
		if (!(event.getPlugin() instanceof GroundItemsPlugin))
		{
			return;
		}

		if (!event.isLoaded())
		{
			restoreGroundItemLabels(false);
		}
		else
		{
			updateGroundItemLabels();
		}
		clientThread.invoke(this::refreshGroundItemsPluginHiddenItemIds);
		panel.refresh();
	}

	@Subscribe
	public void onItemSpawned(ItemSpawned event)
	{
		ItemLayer layer = event.getTile().getItemLayer();
		if (layer != null)
		{
			trackGroundItem(event.getItem(), layer);
		}
	}

	@Subscribe
	public void onItemDespawned(ItemDespawned event)
	{
		untrackGroundItem(event.getItem());
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			// The Profiles panel may have been opened before login. Refresh it after
			// the RuneScape profile becomes available so its pre-login message does
			// not remain visible while the client is in-game.
			panel.refresh();
			clientThread.invoke(this::trackCurrentGroundItems);
		}
		else
		{
			revealHiddenItemsHotkeyPressed = false;
			clearRevealItemHitboxes();
			cancelBoundarySelection();
			trackedGroundItems.clear();
			itemsByLayer.clear();
			panel.refresh();
		}
	}

	private void trackCurrentGroundItems()
	{
		if (client.getScene() == null || client.getScene().getTiles() == null)
		{
			return;
		}

		for (net.runelite.api.Tile[][] plane : client.getScene().getTiles())
		{
			if (plane == null)
			{
				continue;
			}

			for (net.runelite.api.Tile[] column : plane)
			{
				if (column == null)
				{
					continue;
				}

				for (net.runelite.api.Tile tile : column)
				{
					if (tile == null || tile.getItemLayer() == null)
					{
						continue;
					}

					if (tile.getGroundItems() == null)
					{
						continue;
					}

					for (TileItem item : tile.getGroundItems())
					{
						trackGroundItem(item, tile.getItemLayer());
					}
				}
			}
		}
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		MenuAction menuAction = MenuAction.of(event.getType());
		if (isGroundItemMenuAction(menuAction) && isHiddenAt(event.getIdentifier(), getSelectedTileLocation()))
		{
			client.getMenu().removeMenuEntry(event.getMenuEntry());
			return;
		}

		if (!client.isKeyPressed(KeyCode.KC_SHIFT) || menuAction != MenuAction.EXAMINE_ITEM_GROUND
			|| config.hideRightClickMenuOption())
		{
			return;
		}

		final int itemId = event.getIdentifier();
		rememberItemName(itemId);
		client.getMenu().createMenuEntry(-1)
			.setOption("Hide Ground Item")
			.setTarget(event.getTarget())
			.setType(MenuAction.RUNELITE)
			.onClick(entry ->
			{
				setHideListedItems(true);
				addHiddenItem(itemId);
				panel.refreshSearchResults();
			});
	}

	private boolean isGroundItemMenuAction(MenuAction action)
	{
		return action == MenuAction.GROUND_ITEM_FIRST_OPTION
			|| action == MenuAction.GROUND_ITEM_SECOND_OPTION
			|| action == MenuAction.GROUND_ITEM_THIRD_OPTION
			|| action == MenuAction.GROUND_ITEM_FOURTH_OPTION
			|| action == MenuAction.GROUND_ITEM_FIFTH_OPTION
			|| action == MenuAction.EXAMINE_ITEM_GROUND
			|| action == MenuAction.WIDGET_TARGET_ON_GROUND_ITEM;
	}

	boolean isHidden(int itemId)
	{
		return isHiddenAt(itemId, getCurrentPlayerLocation());
	}

	private boolean isHiddenAt(int itemId, WorldPoint location)
	{
		if (revealHiddenItemsHotkeyPressed)
		{
			return false;
		}

		return hideAll
			|| (hideListedItems && globalHiddenItemIds.contains(itemId))
			|| (hideGroundItemsPluginItems && groundItemsPluginHiddenItemIds.contains(itemId))
			|| isActiveProfileItemHidden(itemId, location);
	}

	boolean isHidden(TileItem item)
	{
		return item != null && !revealHiddenItemsHotkeyPressed && isHiddenIgnoringReveal(item);
	}

	boolean isHiddenIgnoringReveal(TileItem item)
	{
		if (item == null)
		{
			return false;
		}

		if (hideAll || (hideListedItems && globalHiddenItemIds.contains(item.getId()))
			|| (hideGroundItemsPluginItems && groundItemsPluginHiddenItemIds.contains(item.getId())))
		{
			return true;
		}

		ItemLayer layer = trackedGroundItems.get(item);
		WorldPoint location = layer == null ? null : getWorldLocation(layer);
		// A bounded profile must not fall back to the player's location here. The render
		// callback can see a TileItem before its ItemLayer has been tracked; using the
		// player's region in that case would hide the same ID everywhere in the scene.
		return isActiveProfileItemHidden(item.getId(), location);
	}

	boolean isHideAll()
	{
		return hideAll;
	}

	boolean isHideListedItems()
	{
		return hideListedItems;
	}

	boolean isHideGroundItemLabels()
	{
		return hideGroundItemLabels;
	}

	boolean isHideGroundItemsPluginItems()
	{
		return hideGroundItemsPluginItems;
	}

	boolean isRevealHiddenItemsHotkeyPressed()
	{
		return revealHiddenItemsHotkeyPressed;
	}

	String getGroundItemDisplayName(TileItem item)
	{
		rememberItemName(item.getId());
		String name = getItemName(item.getId());
		if (item.getQuantity() > 1)
		{
			name += " (" + item.getQuantity() + ")";
		}
		return name;
	}

	boolean isGlobalHiddenItem(int itemId)
	{
		return hideListedItems && globalHiddenItemIds.contains(itemId);
	}

	void setRevealItemHitboxes(List<RevealItemHitbox> hitboxes)
	{
		revealItemHitboxes = Collections.unmodifiableList(new ArrayList<>(hitboxes));
	}

	void clearRevealItemHitboxes()
	{
		revealItemHitboxes = Collections.emptyList();
	}

	private RevealItemHitbox findRevealItemHitbox(Point point)
	{
		for (RevealItemHitbox hitbox : revealItemHitboxes)
		{
			if (hitbox.bounds.contains(point))
			{
				return hitbox;
			}
		}
		return null;
	}

	Client getClient()
	{
		return client;
	}

	Set<TileItem> getTrackedGroundItems()
	{
		return trackedGroundItems.keySet();
	}

	ItemLayer getItemLayer(TileItem item)
	{
		return trackedGroundItems.get(item);
	}

	boolean layerHasHiddenItem(ItemLayer layer)
	{
		Set<TileItem> items = itemsByLayer.get(layer);
		if (items == null)
		{
			return false;
		}

		for (TileItem item : items)
		{
			if (isHiddenIgnoringReveal(item))
			{
				return true;
			}
		}
		return false;
	}

	private void trackGroundItem(TileItem item, ItemLayer layer)
	{
		trackedGroundItems.put(item, layer);
		itemsByLayer.computeIfAbsent(layer, ignored -> ConcurrentHashMap.newKeySet()).add(item);
	}

	private void untrackGroundItem(TileItem item)
	{
		ItemLayer layer = trackedGroundItems.remove(item);
		if (layer != null)
		{
			Set<TileItem> items = itemsByLayer.get(layer);
			if (items != null && items.remove(item) && items.isEmpty())
			{
				itemsByLayer.remove(layer, items);
			}
		}
	}

	private WorldPoint getCurrentPlayerLocation()
	{
		if (client.getLocalPlayer() == null)
		{
			return null;
		}

		LocalPoint localLocation = client.getLocalPlayer().getLocalLocation();
		if (localLocation != null)
		{
			WorldPoint instanceLocation = WorldPoint.fromLocalInstance(client, localLocation, client.getPlane());
			if (instanceLocation != null)
			{
				return instanceLocation;
			}
		}
		return client.getLocalPlayer().getWorldLocation();
	}

	Integer getCurrentRegionId()
	{
		WorldPoint location = getCurrentPlayerLocation();
		return location == null ? null : location.getRegionID();
	}

	private WorldPoint getSelectedTileLocation()
	{
		if (client.getTopLevelWorldView() == null)
		{
			return getCurrentPlayerLocation();
		}

		Tile tile = client.getTopLevelWorldView().getSelectedSceneTile();
		if (tile == null)
		{
			return getCurrentPlayerLocation();
		}
		return toTileWorldPoint(tile);
	}

	private WorldPoint getWorldLocation(ItemLayer layer)
	{
		LocalPoint localLocation = layer.getLocalLocation();
		if (localLocation != null)
		{
			WorldPoint instanceLocation = WorldPoint.fromLocalInstance(client, localLocation, layer.getPlane());
			if (instanceLocation != null)
			{
				return instanceLocation;
			}
		}
		return layer.getWorldLocation();
	}

	private boolean isActiveProfileItemHidden(int itemId, WorldPoint location)
	{
		if (!hideListedItems || !activeProfileItemIds.contains(itemId))
		{
			return false;
		}

		for (ActiveProfileData profile : activeProfiles)
		{
			boolean isCurrentProfileBeingShown = profileEditing
				&& showProfileHiddenItemsWhileEditing
				&& profileEditingName != null
				&& profile.name.equals(profileEditingName);
			if (isCurrentProfileBeingShown)
			{
				continue;
			}

			if (!profile.itemIds.contains(itemId))
			{
				continue;
			}

			if (profile.regionIds.isEmpty() && profile.boundary.isEmpty())
			{
				return true;
			}
			if (location != null && (profile.regionIds.contains(location.getRegionID())
				|| profile.boundary.matches(location)))
			{
				return true;
			}
		}
		return false;
	}

	boolean isBoundarySelectionActive()
	{
		return boundarySelectionActive;
	}

	boolean isBoundaryPolygonMode()
	{
		return boundaryPolygonMode;
	}

	boolean beginBoundarySelection(boolean polygonMode)
	{
		if (!profileEditing || client.getGameState() != GameState.LOGGED_IN)
		{
			return false;
		}

		ProfileBoundary draft = profileDraftBoundary == null ? ProfileBoundary.empty() : profileDraftBoundary;
		boundarySelectionTiles = Collections.unmodifiableSet(new java.util.LinkedHashSet<>(draft.tiles));
		boundarySelectionPolygons = copyPolygons(draft.polygons);
		boundarySelectionVertices = Collections.emptyList();
		boundarySelectionAnchor = null;
		boundaryEditingExisting = !draft.isEmpty();
		boundarySelectionFlattened = false;
		boundaryPolygonMode = polygonMode;
		boundarySelectionActive = true;
		rebuildBoundarySelectionPreview();
		clientThread.invoke(() ->
		{
			net.runelite.api.Point mousePosition = client.getMouseCanvasPosition();
			if (mousePosition != null)
			{
				updateHoveredBoundaryTile(new Point(mousePosition.getX(), mousePosition.getY()), false);
			}
		});
		panel.refresh();
		return true;
	}

	void finishBoundarySelection()
	{
		if (!boundarySelectionActive)
		{
			return;
		}

		List<List<TileCoordinate>> polygons = new ArrayList<>(boundarySelectionPolygons);
		if (boundarySelectionVertices.size() >= 3)
		{
			polygons.add(Collections.unmodifiableList(new ArrayList<>(boundarySelectionVertices)));
		}

		// A polygon is only an editing aid. Once selection is finished, persist the
		// concrete tiles so the saved profile does not retain vertex geometry or
		// need to rasterize polygons during item visibility checks.
		Set<TileCoordinate> tiles = new java.util.LinkedHashSet<>(boundarySelectionTiles);
		boolean flattened = true;
		for (List<TileCoordinate> polygon : polygons)
		{
			Set<TileCoordinate> filled = rasterizePolygon(polygon);
			if (filled.isEmpty())
			{
				flattened = false;
				break;
			}
			tiles.addAll(filled);
		}
		profileDraftBoundary = flattened
			? new ProfileBoundary(tiles, Collections.emptyList())
			: new ProfileBoundary(boundarySelectionTiles, polygons);
		rebuildProfileDraftBoundaryPreview();
		clearBoundarySelectionState();
		panel.scheduleProfileAutoSave();
		panel.refresh();
	}

	void cancelBoundarySelection()
	{
		if (!boundarySelectionActive)
		{
			return;
		}

		clearBoundarySelectionState();
		panel.refresh();
	}

	void clearProfileBoundary()
	{
		if (!profileEditing)
		{
			return;
		}

		profileDraftBoundary = ProfileBoundary.empty();
		profileDraftBoundaryPreviewTiles = Collections.emptySet();
		boundarySelectionTiles = Collections.emptySet();
		boundarySelectionVertices = Collections.emptyList();
		boundarySelectionPolygons = Collections.emptyList();
		boundarySelectionPreviewTiles = Collections.emptySet();
		boundaryEditingExisting = false;
		boundarySelectionFlattened = false;
		panel.scheduleProfileAutoSave();
		panel.refresh();
	}

	Set<TileCoordinate> getBoundarySelectionPreviewTiles()
	{
		return boundarySelectionPreviewTiles;
	}

	Set<TileCoordinate> getProfileDraftBoundaryPreviewTiles()
	{
		return profileDraftBoundaryPreviewTiles;
	}

	ProfileBoundary getProfileDraftBoundary()
	{
		return profileDraftBoundary == null ? ProfileBoundary.empty() : profileDraftBoundary;
	}

	List<TileCoordinate> getBoundarySelectionVertices()
	{
		return boundarySelectionVertices;
	}

	TileCoordinate getHoveredBoundaryTile()
	{
		return hoveredBoundaryTile;
	}

	String getBoundarySelectionSummary()
	{
		ProfileBoundary boundary = boundarySelectionActive
			? new ProfileBoundary(boundarySelectionTiles, boundarySelectionPolygons)
			: profileDraftBoundary;
		if (boundary == null || boundary.isEmpty())
		{
			return "No tile boundary selected.";
		}

		int polygonCount = boundary.polygons.size();
		return boundary.tiles.size() + " tile" + (boundary.tiles.size() == 1 ? "" : "s")
			+ (polygonCount == 0 ? "" : ", " + polygonCount + " polygon" + (polygonCount == 1 ? "" : "s"));
	}

	private void clearBoundarySelectionState()
	{
		boundarySelectionActive = false;
		boundarySelectionAnchor = null;
		boundarySelectionVertices = Collections.emptyList();
		boundarySelectionPolygons = Collections.emptyList();
		boundarySelectionPreviewTiles = Collections.emptySet();
		hoveredBoundaryTile = null;
		boundaryEditingExisting = false;
		boundarySelectionFlattened = false;
		boundaryPolygonMode = false;
	}

	private void rebuildProfileDraftBoundaryPreview()
	{
		ProfileBoundary boundary = profileDraftBoundary;
		if (boundary == null || boundary.isEmpty())
		{
			profileDraftBoundaryPreviewTiles = Collections.emptySet();
			return;
		}

		Set<TileCoordinate> previewTiles = new java.util.LinkedHashSet<>(boundary.tiles);
		for (List<TileCoordinate> polygon : boundary.polygons)
		{
			previewTiles.addAll(rasterizePolygon(polygon));
		}
		profileDraftBoundaryPreviewTiles = Collections.unmodifiableSet(previewTiles);
	}

	private boolean flattenBoundarySelection()
	{
		if (boundarySelectionFlattened || boundarySelectionPolygons.isEmpty())
		{
			boundarySelectionFlattened = true;
			return true;
		}

		Set<TileCoordinate> tiles = new java.util.LinkedHashSet<>(boundarySelectionTiles);
		for (List<TileCoordinate> polygon : boundarySelectionPolygons)
		{
			Set<TileCoordinate> filled = rasterizePolygon(polygon);
			if (filled.isEmpty())
			{
				// Do not discard a large polygon that is intentionally outside the
				// preview rasterization limit.
				return false;
			}
			tiles.addAll(filled);
		}
		boundarySelectionTiles = Collections.unmodifiableSet(tiles);
		boundarySelectionPolygons = Collections.emptyList();
		boundarySelectionFlattened = true;
		rebuildBoundarySelectionPreview();
		return true;
	}

	private void handleBoundaryLeftClick(MouseEvent event)
	{
		TileCoordinate tile = hoveredBoundaryTile;
		if (tile == null)
		{
			return;
		}

		boolean tileIsHighlighted = boundarySelectionPreviewTiles.contains(tile);
		if (!boundaryPolygonMode && !event.isShiftDown() && !event.isControlDown())
		{
			if (boundaryEditingExisting && tileIsHighlighted && !flattenBoundarySelection())
			{
				return;
			}

			Set<TileCoordinate> tiles = new java.util.LinkedHashSet<>(boundarySelectionTiles);
			if (!tiles.add(tile))
			{
				tiles.remove(tile);
			}
			boundarySelectionTiles = Collections.unmodifiableSet(tiles);
			rebuildBoundarySelectionPreview();
			return;
		}
		if (boundaryEditingExisting && tileIsHighlighted && boundarySelectionVertices.isEmpty() && !event.isShiftDown()
			&& !flattenBoundarySelection())
		{
			return;
		}

		if (!event.isShiftDown() && !event.isControlDown())
		{
			if (boundaryEditingExisting && tileIsHighlighted && boundarySelectionVertices.isEmpty())
			{
				Set<TileCoordinate> tiles = new java.util.LinkedHashSet<>(boundarySelectionTiles);
				if (!tiles.add(tile))
				{
					tiles.remove(tile);
				}
				boundarySelectionTiles = Collections.unmodifiableSet(tiles);
				rebuildBoundarySelectionPreview();
				return;
			}

			List<TileCoordinate> vertices = new ArrayList<>(boundarySelectionVertices);
			if (vertices.size() >= 3 && tile.equals(vertices.get(0)))
			{
				List<List<TileCoordinate>> polygons = new ArrayList<>(boundarySelectionPolygons);
				polygons.add(Collections.unmodifiableList(vertices));
				boundarySelectionPolygons = Collections.unmodifiableList(polygons);
				boundarySelectionVertices = Collections.emptyList();
			}
			else if (!vertices.contains(tile))
			{
				vertices.add(tile);
				boundarySelectionVertices = Collections.unmodifiableList(vertices);
			}
			rebuildBoundarySelectionPreview();
			return;
		}

		Set<TileCoordinate> tiles = new java.util.LinkedHashSet<>(boundarySelectionTiles);
		if (event.isControlDown() && boundaryEditingExisting && tileIsHighlighted
			&& !flattenBoundarySelection())
		{
			return;
		}
		if (event.isShiftDown())
		{
			if (boundarySelectionAnchor == null)
			{
				boundarySelectionAnchor = tile;
				tiles.add(tile);
			}
			else
			{
				addRectangle(tiles, boundarySelectionAnchor, tile);
				boundarySelectionAnchor = null;
			}
		}
		else
		{
			boundarySelectionAnchor = null;
			if (!tiles.add(tile))
			{
				tiles.remove(tile);
			}
		}
		boundarySelectionTiles = Collections.unmodifiableSet(tiles);
		rebuildBoundarySelectionPreview();
	}

	private void addRectangle(Set<TileCoordinate> tiles, TileCoordinate first, TileCoordinate second)
	{
		if (first.plane != second.plane)
		{
			return;
		}

		long width = Math.abs((long) second.x - first.x) + 1;
		long height = Math.abs((long) second.y - first.y) + 1;
		if (width * height > 20000)
		{
			return;
		}

		int minX = Math.min(first.x, second.x);
		int maxX = Math.max(first.x, second.x);
		int minY = Math.min(first.y, second.y);
		int maxY = Math.max(first.y, second.y);
		for (int x = minX; x <= maxX; x++)
		{
			for (int y = minY; y <= maxY; y++)
			{
				tiles.add(new TileCoordinate(x, y, first.plane));
			}
		}
	}

	private void rebuildBoundarySelectionPreview()
	{
		Set<TileCoordinate> preview = new java.util.LinkedHashSet<>(boundarySelectionTiles);
		for (List<TileCoordinate> polygon : boundarySelectionPolygons)
		{
			preview.addAll(rasterizePolygon(polygon));
		}
		if (boundarySelectionVertices.size() >= 3)
		{
			preview.addAll(rasterizePolygon(boundarySelectionVertices));
		}
		boundarySelectionPreviewTiles = Collections.unmodifiableSet(preview);
	}

	private static Set<TileCoordinate> rasterizePolygon(List<TileCoordinate> vertices)
	{
		if (vertices == null || vertices.size() < 3)
		{
			return Collections.emptySet();
		}

		int plane = vertices.get(0).plane;
		int minX = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int minY = Integer.MAX_VALUE;
		int maxY = Integer.MIN_VALUE;
		for (TileCoordinate vertex : vertices)
		{
			if (vertex.plane != plane)
			{
				return Collections.emptySet();
			}
			minX = Math.min(minX, vertex.x);
			maxX = Math.max(maxX, vertex.x);
			minY = Math.min(minY, vertex.y);
			maxY = Math.max(maxY, vertex.y);
		}
		long area = ((long) maxX - minX + 1) * ((long) maxY - minY + 1);
		if (area > 20000)
		{
			return Collections.emptySet();
		}

		Set<TileCoordinate> filled = new java.util.LinkedHashSet<>();
		for (int x = minX; x <= maxX; x++)
		{
			for (int y = minY; y <= maxY; y++)
			{
				if (polygonIntersectsTile(vertices, x, y))
				{
					filled.add(new TileCoordinate(x, y, plane));
				}
			}
		}
		return filled;
	}

	private static boolean polygonIntersectsTile(List<TileCoordinate> vertices, int tileX, int tileY)
	{
		// A center-only test leaves holes along diagonal edges and excludes narrow
		// sections of a polygon. Include any tile whose square touches the polygon.
		if (pointInPolygon(vertices, tileX + 0.5d, tileY + 0.5d))
		{
			return true;
		}

		double left = tileX;
		double right = tileX + 1d;
		double bottom = tileY;
		double top = tileY + 1d;
		for (TileCoordinate vertex : vertices)
		{
			double vertexX = vertex.x + 0.5d;
			double vertexY = vertex.y + 0.5d;
			if (vertexX >= left && vertexX <= right && vertexY >= bottom && vertexY <= top)
			{
				return true;
			}
		}

		if (pointInPolygon(vertices, left, bottom) || pointInPolygon(vertices, left, top)
			|| pointInPolygon(vertices, right, bottom) || pointInPolygon(vertices, right, top))
		{
			return true;
		}

		for (int index = 0; index < vertices.size(); index++)
		{
			TileCoordinate first = vertices.get(index);
			TileCoordinate second = vertices.get((index + 1) % vertices.size());
			double firstX = first.x + 0.5d;
			double firstY = first.y + 0.5d;
			double secondX = second.x + 0.5d;
			double secondY = second.y + 0.5d;
			if (Line2D.linesIntersect(firstX, firstY, secondX, secondY, left, bottom, right, bottom)
				|| Line2D.linesIntersect(firstX, firstY, secondX, secondY, right, bottom, right, top)
				|| Line2D.linesIntersect(firstX, firstY, secondX, secondY, right, top, left, top)
				|| Line2D.linesIntersect(firstX, firstY, secondX, secondY, left, top, left, bottom))
			{
				return true;
			}
		}
		return false;
	}

	private static boolean pointInPolygon(List<TileCoordinate> vertices, double x, double y)
	{
		boolean inside = false;
		for (int i = 0, j = vertices.size() - 1; i < vertices.size(); j = i++)
		{
			TileCoordinate current = vertices.get(i);
			TileCoordinate previous = vertices.get(j);
			double currentX = current.x + 0.5d;
			double currentY = current.y + 0.5d;
			double previousX = previous.x + 0.5d;
			double previousY = previous.y + 0.5d;
			if ((currentY > y) != (previousY > y)
				&& x < (previousX - currentX) * (y - currentY)
				/ (previousY - currentY) + currentX)
			{
				inside = !inside;
			}
		}
		return inside;
	}

	private void updateHoveredBoundaryTile(Point mousePosition, boolean exhaustive)
	{
		if (!boundarySelectionActive || mousePosition == null)
		{
			return;
		}

		Tile tile = findTileAt(mousePosition, exhaustive);
		hoveredBoundaryTile = tile == null ? null : toTileCoordinate(tile);
	}

	private Tile findTileAt(Point mousePosition, boolean exhaustive)
	{
		net.runelite.api.WorldView worldView = client.getTopLevelWorldView();
		if (worldView == null || worldView.getScene() == null || mousePosition == null)
		{
			return null;
		}

		Tile selectedTile = worldView.getSelectedSceneTile();
		Tile tile = chooseContainingTile(selectedTile, mousePosition.x, mousePosition.y);
		if (tile != null)
		{
			return tile;
		}

		// Mouse movement remains bounded and inexpensive. A press gets the
		// exhaustive fallback below so it remains accurate even if RuneLite's
		// selected tile has not caught up with the latest mouse event.
		tile = findNearbySceneTileAtMouse(worldView, selectedTile, mousePosition.x, mousePosition.y);
		if (tile != null || !exhaustive)
		{
			return tile;
		}

		return findAnySceneTileAtMouse(worldView, mousePosition.x, mousePosition.y);
	}

	private Tile findNearbySceneTileAtMouse(net.runelite.api.WorldView worldView, Tile anchor,
		int mouseX, int mouseY)
	{
		if (anchor == null || anchor.getLocalLocation() == null)
		{
			return null;
		}

		Scene scene = worldView.getScene();
		Tile[][][] tiles = scene.getTiles();
		int plane = worldView.getPlane();
		LocalPoint localLocation = anchor.getLocalLocation();
		if (tiles == null || plane < 0 || plane >= tiles.length || tiles[plane] == null)
		{
			return null;
		}

		Tile[][] planeTiles = tiles[plane];
		int anchorX = localLocation.getSceneX();
		int anchorY = localLocation.getSceneY();
		Tile bestTile = null;
		double bestDistanceSquared = Double.MAX_VALUE;
		for (int sceneX = Math.max(0, anchorX - 8); sceneX <= Math.min(planeTiles.length - 1, anchorX + 8); sceneX++)
		{
			Tile[] column = planeTiles[sceneX];
			if (column == null)
			{
				continue;
			}

			for (int sceneY = Math.max(0, anchorY - 8); sceneY <= Math.min(column.length - 1, anchorY + 8); sceneY++)
			{
				Tile candidate = column[sceneY];
				if (candidate == null || candidate.getRenderLevel() != plane)
				{
					continue;
				}

				Tile containing = chooseContainingTile(candidate, mouseX, mouseY);
				if (containing != null)
				{
					double distance = distanceSquaredToTileCenter(containing, mouseX, mouseY);
					if (distance < bestDistanceSquared)
					{
						bestTile = containing;
						bestDistanceSquared = distance;
					}
				}
			}
		}
		return bestTile;
	}

	private Tile findAnySceneTileAtMouse(net.runelite.api.WorldView worldView, int mouseX, int mouseY)
	{
		Tile[][][] tiles = worldView.getScene().getTiles();
		int plane = worldView.getPlane();
		if (tiles == null || plane < 0 || plane >= tiles.length || tiles[plane] == null)
		{
			return null;
		}

		Tile bestTile = null;
		double bestDistanceSquared = Double.MAX_VALUE;
		for (Tile[] column : tiles[plane])
		{
			if (column == null)
			{
				continue;
			}
			for (Tile candidate : column)
			{
				if (candidate == null || candidate.getRenderLevel() != plane)
				{
					continue;
				}
				Tile containing = chooseContainingTile(candidate, mouseX, mouseY);
				if (containing != null)
				{
					double distance = distanceSquaredToTileCenter(containing, mouseX, mouseY);
					if (distance < bestDistanceSquared)
					{
						bestTile = containing;
						bestDistanceSquared = distance;
					}
				}
			}
		}
		return bestTile;
	}

	private Tile chooseContainingTile(Tile candidate, int mouseX, int mouseY)
	{
		if (candidate == null || candidate.getLocalLocation() == null)
		{
			return null;
		}

		Polygon tilePolygon = Perspective.getCanvasTilePoly(client, candidate.getLocalLocation());
		return tilePolygon != null && tilePolygon.contains(mouseX, mouseY) ? candidate : null;
	}

	private double distanceSquaredToTileCenter(Tile tile, int mouseX, int mouseY)
	{
		Polygon tilePolygon = Perspective.getCanvasTilePoly(client, tile.getLocalLocation());
		if (tilePolygon == null)
		{
			return Double.MAX_VALUE;
		}

		double dx = tilePolygon.getBounds().getCenterX() - mouseX;
		double dy = tilePolygon.getBounds().getCenterY() - mouseY;
		return dx * dx + dy * dy;
	}

	private TileCoordinate toTileCoordinate(Tile tile)
	{
		WorldPoint worldLocation = toTileWorldPoint(tile);
		if (worldLocation == null)
		{
			return null;
		}
		return new TileCoordinate(worldLocation.getX(), worldLocation.getY(), worldLocation.getPlane());
	}

	private WorldPoint toTileWorldPoint(Tile tile)
	{
		LocalPoint localLocation = tile.getLocalLocation();
		return localLocation == null
			? tile.getWorldLocation()
			: WorldPoint.fromLocalInstance(client, localLocation, tile.getPlane());
	}

	private static List<List<TileCoordinate>> copyPolygons(List<List<TileCoordinate>> polygons)
	{
		List<List<TileCoordinate>> copy = new ArrayList<>();
		for (List<TileCoordinate> polygon : polygons)
		{
			copy.add(Collections.unmodifiableList(new ArrayList<>(polygon)));
		}
		return Collections.unmodifiableList(copy);
	}

	void addHiddenItem(int itemId)
	{
		addHiddenItems(Collections.singletonList(itemId));
	}

	void addHiddenItems(Collection<Integer> itemIds)
	{
		Set<Integer> ids = new HashSet<>(globalHiddenItemIds);
		if (ids.addAll(itemIds))
		{
			setHideListedItems(true);
			setHiddenItemIds(ids);
		}
	}

	void beginProfileEdit(String profileName)
	{
		Set<Integer> ids = savedProfiles.get(profileName);
		if (ids != null)
		{
			profileDraftItemIds = new HashSet<>(ids);
			profileDraftIsNew = false;
			profileEditingName = profileName;
			showProfileHiddenItemsWhileEditing = true;
			profileDraftBoundary = copyBoundary(savedProfileBoundaries.get(profileName));
			rebuildProfileDraftBoundaryPreview();
			profileEditing = true;
			resolveItemNames(profileDraftItemIds);
		}
	}

	boolean beginNewProfileEdit(String profileName)
	{
		String name = normalizeProfileName(profileName);
		if (name == null || savedProfiles.containsKey(name))
		{
			return false;
		}

		profileDraftItemIds = new HashSet<>();
		profileDraftIsNew = true;
		profileEditingName = null;
		showProfileHiddenItemsWhileEditing = true;
		profileDraftBoundary = ProfileBoundary.empty();
		rebuildProfileDraftBoundaryPreview();
		profileEditing = true;
		return true;
	}

	boolean profileNameExists(String profileName)
	{
		String name = normalizeProfileName(profileName);
		return name != null && savedProfiles.containsKey(name);
	}

	void cancelProfileEdit()
	{
		cancelBoundarySelection();
		profileDraftItemIds = null;
		profileDraftIsNew = false;
		profileEditingName = null;
		showProfileHiddenItemsWhileEditing = true;
		profileDraftBoundary = null;
		profileDraftBoundaryPreviewTiles = Collections.emptySet();
		profileEditing = false;
	}

	String saveProfileEdit(String oldProfileName, String newProfileName, Collection<Integer> regionIds)
	{
		if (boundarySelectionActive)
		{
			finishBoundarySelection();
		}

		String savedName = saveProfileEditInternal(oldProfileName, newProfileName, regionIds);
		if (savedName != null)
		{
			endProfileEdit();
		}
		return savedName;
	}

	String autoSaveProfileEdit(String oldProfileName, String newProfileName, Collection<Integer> regionIds)
	{
		return saveProfileEditInternal(oldProfileName, newProfileName, regionIds);
	}

	private String saveProfileEditInternal(String oldProfileName, String newProfileName,
		Collection<Integer> regionIds)
	{
		String oldName = normalizeProfileName(oldProfileName);
		String name = normalizeProfileName(newProfileName);
		if (name == null || (!profileDraftIsNew
			&& (oldName == null || !savedProfiles.containsKey(oldName)))
			|| (profileDraftIsNew && oldName != null)
			|| ((profileDraftIsNew || !name.equals(oldName)) && savedProfiles.containsKey(name)))
		{
			return null;
		}

		Set<Integer> draft = profileDraftItemIds;
		if (draft == null)
		{
			return null;
		}

		boolean wasActive = oldName != null && activeProfileNames.contains(oldName);
		boolean activateNewProfile = profileDraftIsNew;
		Map<String, Set<Integer>> profiles = new LinkedHashMap<>(savedProfiles);
		Map<String, Set<Integer>> regions = new LinkedHashMap<>(savedProfileRegions);
		Map<String, ProfileBoundary> boundaries = new LinkedHashMap<>(savedProfileBoundaries);
		if (oldName != null && !oldName.equals(name))
		{
			profiles.remove(oldName);
			regions.remove(oldName);
			boundaries.remove(oldName);
			if (wasActive)
			{
				Set<String> renamedActiveProfiles = new LinkedHashSet<>(activeProfileNames);
				renamedActiveProfiles.remove(oldName);
				renamedActiveProfiles.add(name);
				activeProfileNames = Collections.unmodifiableSet(renamedActiveProfiles);
			}
		}
		profiles.put(name, new HashSet<>(draft));
		regions.put(name, normalizeRegionIds(regionIds));
		boundaries.put(name, copyBoundary(profileDraftBoundary));
		if (activateNewProfile)
		{
			Set<String> updatedActiveProfiles = new LinkedHashSet<>(activeProfileNames);
			updatedActiveProfiles.add(name);
			activeProfileNames = Collections.unmodifiableSet(updatedActiveProfiles);
		}
		setSavedProfiles(profiles, regions, boundaries);
		if (wasActive || activateNewProfile)
		{
			persistActiveProfiles(activeProfileNames);
		}

		profileDraftIsNew = false;
		profileEditingName = name;
		return name;
	}

	void endProfileEdit()
	{
		cancelBoundarySelection();
		profileDraftItemIds = null;
		profileDraftIsNew = false;
		profileEditingName = null;
		showProfileHiddenItemsWhileEditing = true;
		profileDraftBoundary = null;
		profileDraftBoundaryPreviewTiles = Collections.emptySet();
		profileEditing = false;
	}

	boolean isProfileEditing()
	{
		return profileEditing;
	}

	boolean isShowProfileHiddenItemsWhileEditing()
	{
		return showProfileHiddenItemsWhileEditing;
	}

	void setShowProfileHiddenItemsWhileEditing(boolean value)
	{
		if (!profileEditing)
		{
			return;
		}

		showProfileHiddenItemsWhileEditing = value;
		panel.refresh();
	}

	Set<Integer> getProfileDraftItemIds()
	{
		Set<Integer> draft = profileDraftItemIds;
		return draft == null ? Collections.emptySet() : Collections.unmodifiableSet(new HashSet<>(draft));
	}

	boolean isSearchItemHidden(int itemId)
	{
		Set<Integer> draft = profileDraftItemIds;
		return draft == null ? globalHiddenItemIds.contains(itemId) : draft.contains(itemId);
	}

	Set<Integer> addSearchItems(Collection<Integer> itemIds)
	{
		Set<Integer> draft = profileDraftItemIds;
		if (draft == null)
		{
			addHiddenItems(itemIds);
			return Collections.emptySet();
		}

		Set<Integer> globallyHidden = new HashSet<>(itemIds);
		globallyHidden.retainAll(globalHiddenItemIds);
		Set<Integer> profileItems = new HashSet<>(itemIds);
		profileItems.removeAll(globallyHidden);
		if (profileItems.isEmpty())
		{
			return Collections.unmodifiableSet(globallyHidden);
		}

		setHideListedItems(true);
		draft.addAll(profileItems);
		panel.scheduleProfileAutoSave();
		panel.refresh();
		return Collections.unmodifiableSet(globallyHidden);
	}

	void removeSearchItems(Collection<Integer> itemIds)
	{
		Set<Integer> draft = profileDraftItemIds;
		if (draft == null)
		{
			removeHiddenItems(itemIds);
			return;
		}
		draft.removeAll(itemIds);
		panel.scheduleProfileAutoSave();
		panel.refresh();
	}

	void searchItems(String query)
	{
		String search = query.trim().toLowerCase();
		if (search.isEmpty())
		{
			panel.showSearchResults(Collections.emptyList());
			return;
		}

		clientThread.invoke(() ->
		{
			Set<Integer> searchHiddenIds = profileDraftItemIds == null
				? globalHiddenItemIds
				: profileDraftItemIds;
			if (searchableItems == null)
			{
				List<ItemSearchResult> catalog = new ArrayList<>();
				Set<Integer> catalogIds = new HashSet<>();
				for (int itemId = 0; itemId < client.getItemCount(); itemId++)
				{
					final net.runelite.api.ItemComposition composition = itemManager.getItemComposition(itemId);
					String name = composition.getName();
					if (name == null || name.equalsIgnoreCase("null") || !catalogIds.add(composition.getId()))
					{
						continue;
					}

					itemNames.put(composition.getId(), name);
					catalog.add(new ItemSearchResult(composition.getId(), name, composition.getNote() != -1));
				}
				searchableItems = Collections.unmodifiableList(catalog);
			}

			try
			{
				int requestedId = Integer.parseInt(search);
				for (ItemSearchResult result : searchableItems)
				{
					if (result.id == requestedId
						&& (!removeHiddenItemsFromSearch || !searchHiddenIds.contains(requestedId)))
					{
						if (!groupItemsByName)
						{
							panel.showSearchResults(Collections.singletonList(result));
							return;
						}

						List<Integer> matchingIds = new ArrayList<>();
						String normalizedName = normalizeSearchName(result.name);
						for (ItemSearchResult variant : searchableItems)
						{
							if (removeHiddenItemsFromSearch
								&& normalizeSearchName(variant.name).equals(normalizedName)
								&& searchHiddenIds.contains(variant.id))
							{
								panel.showSearchResults(Collections.emptyList());
								return;
							}
						}
						for (ItemSearchResult variant : searchableItems)
						{
							if (normalizeSearchName(variant.name).equals(normalizedName))
							{
								matchingIds.add(variant.id);
							}
						}
						matchingIds.sort(Integer::compareTo);
						ItemSearchResult displayResult = result;
						for (ItemSearchResult variant : searchableItems)
						{
							if (normalizeSearchName(variant.name).equals(normalizedName) && !variant.noted)
							{
								displayResult = variant;
								break;
							}
						}
						panel.showSearchResults(Collections.singletonList(new ItemSearchResult(displayResult.name, matchingIds)));
						return;
					}
				}
				panel.showSearchResults(Collections.emptyList());
				return;
			}
			catch (NumberFormatException ignored)
			{
				// Continue with a name search.
			}

			Map<String, List<ItemSearchResult>> groupedResults = new LinkedHashMap<>();
			for (ItemSearchResult result : searchableItems)
			{
				if (result.name.toLowerCase().contains(search)
					&& (!removeHiddenItemsFromSearch || groupItemsByName || !searchHiddenIds.contains(result.id)))
				{
					if (groupItemsByName)
					{
						groupedResults.computeIfAbsent(normalizeSearchName(result.name), ignored -> new ArrayList<>()).add(result);
					}
					else
					{
						groupedResults.computeIfAbsent(result.name + "\u0000" + result.id, ignored -> new ArrayList<>()).add(result);
					}
				}
			}

			List<ItemSearchResult> results = new ArrayList<>();
			for (List<ItemSearchResult> group : groupedResults.values())
			{
				if (removeHiddenItemsFromSearch
					&& groupItemsByName
					&& group.stream().anyMatch(result -> searchHiddenIds.contains(result.id)))
				{
					continue;
				}
				group.sort(Comparator
					.comparing((ItemSearchResult result) -> result.noted)
					.thenComparing(result -> result.name.toLowerCase())
					.thenComparingInt(result -> result.id));
				List<Integer> ids = new ArrayList<>();
				for (ItemSearchResult result : group)
				{
					ids.add(result.id);
				}
				results.add(new ItemSearchResult(group.get(0).name, ids));
			}

			results.sort(Comparator
				.comparingInt((ItemSearchResult result) -> searchRelevance(result.name, search))
				.thenComparing(result -> normalizeSearchName(result.name)));
			if (results.size() > 25)
			{
				results = new ArrayList<>(results.subList(0, 25));
			}
			panel.showSearchResults(results);
		});
	}

	static final class ItemSearchResult
	{
		final int id;
		final List<Integer> ids;
		final String name;
		final boolean noted;

		ItemSearchResult(int id, String name, boolean noted)
		{
			this.id = id;
			this.ids = Collections.singletonList(id);
			this.name = name;
			this.noted = noted;
		}

		ItemSearchResult(String name, List<Integer> ids)
		{
			this.id = ids.get(0);
			this.ids = Collections.unmodifiableList(new ArrayList<>(ids));
			this.name = name;
			this.noted = false;
		}
	}

	static final class TileCoordinate
	{
		int x;
		int y;
		int plane;

		TileCoordinate()
		{
		}

		TileCoordinate(int x, int y, int plane)
		{
			this.x = x;
			this.y = y;
			this.plane = plane;
		}

		@Override
		public boolean equals(Object other)
		{
			if (!(other instanceof TileCoordinate))
			{
				return false;
			}
			TileCoordinate tile = (TileCoordinate) other;
			return x == tile.x && y == tile.y && plane == tile.plane;
		}

		@Override
		public int hashCode()
		{
			return java.util.Objects.hash(x, y, plane);
		}
	}

	static final class ActiveProfileData
	{
		final String name;
		final Set<Integer> itemIds;
		final Set<Integer> regionIds;
		final ProfileBoundary boundary;

		ActiveProfileData(String name, Set<Integer> itemIds, Set<Integer> regionIds, ProfileBoundary boundary)
		{
			this.name = name;
			this.itemIds = itemIds;
			this.regionIds = regionIds;
			this.boundary = boundary;
		}
	}

	static final class ProfileBoundary
	{
		Set<TileCoordinate> tiles = Collections.emptySet();
		List<List<TileCoordinate>> polygons = Collections.emptyList();

		ProfileBoundary()
		{
		}

		ProfileBoundary(Collection<TileCoordinate> tiles, Collection<List<TileCoordinate>> polygons)
		{
			this.tiles = Collections.unmodifiableSet(new java.util.LinkedHashSet<>(tiles));
			this.polygons = copyPolygons(new ArrayList<>(polygons));
		}

		static ProfileBoundary empty()
		{
			return new ProfileBoundary(Collections.emptySet(), Collections.emptyList());
		}

		boolean isEmpty()
		{
			return (tiles == null || tiles.isEmpty()) && (polygons == null || polygons.isEmpty());
		}

		boolean matches(WorldPoint point)
		{
			if (point == null)
			{
				return false;
			}
			if (tiles != null && tiles.contains(new TileCoordinate(point.getX(), point.getY(), point.getPlane())))
			{
				return true;
			}
			if (polygons != null)
			{
				for (List<TileCoordinate> polygon : polygons)
				{
					if (polygon.stream().allMatch(vertex -> vertex.plane == point.getPlane())
						&& pointInPolygon(polygon, point.getX() + 0.5d, point.getY() + 0.5d))
					{
						return true;
					}
				}
			}
			return false;
		}
	}

	private static ProfileBoundary copyBoundary(ProfileBoundary boundary)
	{
		if (boundary == null)
		{
			return ProfileBoundary.empty();
		}
		return new ProfileBoundary(
			boundary.tiles == null ? Collections.emptySet() : boundary.tiles,
			boundary.polygons == null ? Collections.emptyList() : boundary.polygons);
	}

	private static String normalizeSearchName(String name)
	{
		String normalized = name.trim().toLowerCase();
		if (normalized.endsWith(" (noted)"))
		{
			return normalized.substring(0, normalized.length() - " (noted)".length());
		}
		return normalized;
	}

	private static int searchRelevance(String name, String search)
	{
		String normalizedName = normalizeSearchName(name);
		if (normalizedName.equals(search))
		{
			return 0;
		}
		if (normalizedName.startsWith(search))
		{
			return 1;
		}
		return 2;
	}

	void removeHiddenItem(int itemId)
	{
		removeHiddenItems(Collections.singletonList(itemId));
	}

	void removeHiddenItems(Collection<Integer> itemIds)
	{
		Set<Integer> ids = new HashSet<>(globalHiddenItemIds);
		if (ids.removeAll(itemIds))
		{
			setHiddenItemIds(ids);
		}
	}

	void replaceProfileDraftWithGlobalHiddenItems()
	{
		if (profileDraftItemIds == null)
		{
			return;
		}

		profileDraftItemIds.clear();
		profileDraftItemIds.addAll(globalHiddenItemIds);
		if (!globalHiddenItemIds.isEmpty())
		{
			setHideListedItems(true);
		}
		panel.scheduleProfileAutoSave();
		panel.refresh();
	}

	void clearGlobalHiddenItems()
	{
		if (!globalHiddenItemIds.isEmpty())
		{
			setHiddenItemIds(Collections.emptySet());
		}
	}

	boolean isHiddenItem(int itemId)
	{
		return hiddenItemIds.contains(itemId);
	}

	boolean isGroupItemsByName()
	{
		return groupItemsByName;
	}

	boolean isRemoveHiddenItemsFromSearch()
	{
		return removeHiddenItemsFromSearch;
	}

	void setHideAll(boolean value)
	{
		hideAll = value;
		if (value && hideListedItems)
		{
			hideListedItems = false;
			setConfiguration("hideListedItems", false);
		}
		panel.refresh();
		setConfiguration("hideAll", value);
	}

	void setHideListedItems(boolean value)
	{
		hideListedItems = value;
		if (value && hideAll)
		{
			hideAll = false;
			setConfiguration("hideAll", false);
		}
		panel.refresh();
		setConfiguration("hideListedItems", value);
	}

	void setHideGroundItemLabels(boolean value)
	{
		if (value)
		{
			hideGroundItemLabels = true;
			updateGroundItemLabels();
		}
		else
		{
			hideGroundItemLabels = false;
			restoreGroundItemLabelsForUser();
		}
		panel.refresh();
		setConfiguration("hideGroundItemLabels", value);
		configManager.unsetConfiguration(HideGroundItemsConfig.GROUP, "showLabels");
	}

	void setHideGroundItemsPluginItems(boolean value)
	{
		hideGroundItemsPluginItems = value;
		clientThread.invoke(this::refreshGroundItemsPluginHiddenItemIds);
		panel.refresh();
		setConfiguration("hideGroundItemsPluginItems", value);
	}

	Set<Integer> getHiddenItemIds()
	{
		return hiddenItemIds;
	}

	Set<Integer> getGlobalHiddenItemIds()
	{
		return globalHiddenItemIds;
	}

	List<String> getSavedProfileNames()
	{
		return new ArrayList<>(savedProfiles.keySet());
	}

	boolean isRuneScapeProfileAvailable()
	{
		return configManager.getRSProfileKey() != null;
	}

	boolean isGameLoggedIn()
	{
		return client.getGameState() == GameState.LOGGED_IN;
	}

	List<Integer> getSavedProfileRegions(String profileName)
	{
		Set<Integer> regions = savedProfileRegions.get(profileName);
		return regions == null ? Collections.emptyList() : new ArrayList<>(regions);
	}

	List<Integer> getSavedProfileItemIds(String profileName)
	{
		Set<Integer> ids = savedProfiles.get(profileName);
		return ids == null ? Collections.emptyList() : new ArrayList<>(ids);
	}

	String getSavedProfileBoundarySummary(String profileName)
	{
		ProfileBoundary boundary = savedProfileBoundaries.get(profileName);
		if (boundary == null || boundary.isEmpty())
		{
			return "";
		}
		return boundary.tiles.size() + " tile" + (boundary.tiles.size() == 1 ? "" : "s")
			+ (boundary.polygons.isEmpty() ? "" : ", " + boundary.polygons.size() + " polygon"
			+ (boundary.polygons.size() == 1 ? "" : "s"));
	}

	String exportProfileJson(String profileName)
	{
		Set<Integer> itemIds = savedProfiles.get(profileName);
		if (itemIds == null)
		{
			return "";
		}

		JsonObject root = new JsonObject();
		root.addProperty("format", 2);
		root.addProperty("name", profileName);
		JsonArray hiddenIds = new JsonArray();
		List<Integer> sortedItemIds = new ArrayList<>(itemIds);
		sortedItemIds.sort(Integer::compareTo);
		for (int itemId : sortedItemIds)
		{
			hiddenIds.add(itemId);
		}
		root.add("hiddenItemIds", hiddenIds);
		JsonArray regionIds = new JsonArray();
		for (int regionId : getSavedProfileRegions(profileName))
		{
			regionIds.add(regionId);
		}
		root.add("regionIds", regionIds);

		ProfileBoundary boundary = copyBoundary(savedProfileBoundaries.get(profileName));
		root.add("tiles", gson.toJsonTree(boundary.tiles));
		root.add("polygons", gson.toJsonTree(boundary.polygons));
		return gson.toJson(root);
	}

	boolean isProfileActive(String profileName)
	{
		return activeProfileNames.contains(profileName);
	}

	private void saveProfileData(String name, Collection<Integer> itemIds, Collection<Integer> regionIds,
		ProfileBoundary boundary)
	{
		Map<String, Set<Integer>> profiles = new LinkedHashMap<>(savedProfiles);
		profiles.put(name, new java.util.LinkedHashSet<>(itemIds));
		Map<String, Set<Integer>> regions = new LinkedHashMap<>(savedProfileRegions);
		regions.put(name, normalizeRegionIds(regionIds));
		Map<String, ProfileBoundary> boundaries = new LinkedHashMap<>(savedProfileBoundaries);
		boundaries.put(name, copyBoundary(boundary));
		if (!itemIds.isEmpty())
		{
			setHideListedItems(true);
		}
		Set<String> updatedActiveProfiles = new LinkedHashSet<>(activeProfileNames);
		updatedActiveProfiles.add(name);
		activeProfileNames = Collections.unmodifiableSet(updatedActiveProfiles);
		setSavedProfiles(profiles, regions, boundaries);
		persistActiveProfiles(activeProfileNames);
	}

	ProfileImportResult importProfileJson(String json)
	{
		return importProfileJson(json, false);
	}

	ProfileImportResult importProfileJson(String json, boolean overwrite)
	{
		try
		{
			JsonObject root = gson.fromJson(json, JsonObject.class);
			if (root == null || !root.has("format")
				|| (root.get("format").getAsInt() != 1 && root.get("format").getAsInt() != 2))
			{
				return ProfileImportResult.error("Unsupported or missing profile format.");
			}

			String name = normalizeProfileName(root.has("name") ? root.get("name").getAsString() : null);
			if (name == null)
			{
				return ProfileImportResult.error("The profile needs a name.");
			}

			Set<Integer> itemIds = parseProfileIdArray(root.get("hiddenItemIds"), "hiddenItemIds", 10000);
			Set<Integer> regionIds = parseProfileIdArray(root.get("regionIds"), "regionIds", 256);
			if (itemIds == null || regionIds == null)
			{
				return ProfileImportResult.error("Profile IDs must be non-negative integers in arrays.");
			}
			ProfileBoundary boundary = parseProfileBoundary(root);
			if (boundary == null)
			{
				return ProfileImportResult.error("Profile tiles and polygons are invalid.");
			}

			if (savedProfiles.containsKey(name) && !overwrite)
			{
				return ProfileImportResult.existing(name);
			}

			saveProfileData(name, itemIds, regionIds, boundary);
			return ProfileImportResult.imported(name);
		}
		catch (RuntimeException ex)
		{
			return ProfileImportResult.error("The profile JSON could not be read.");
		}
	}

	private static Set<Integer> parseProfileIdArray(JsonElement element, String key, int maximumSize)
	{
		if (element == null || !element.isJsonArray())
		{
			return key.equals("hiddenItemIds") ? null : Collections.emptySet();
		}

		JsonArray array = element.getAsJsonArray();
		if (array.size() > maximumSize)
		{
			return null;
		}

		Set<Integer> ids = new java.util.TreeSet<>();
		for (JsonElement value : array)
		{
			if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
			{
				return null;
			}

			int id = value.getAsInt();
			if (id < 0)
			{
				return null;
			}
			ids.add(id);
		}
		return ids;
	}

	private static ProfileBoundary parseProfileBoundary(JsonObject root)
	{
		Set<TileCoordinate> tiles = new java.util.LinkedHashSet<>();
		JsonElement tileElement = root.get("tiles");
		if (tileElement != null)
		{
			if (!tileElement.isJsonArray() || tileElement.getAsJsonArray().size() > 20000)
			{
				return null;
			}
			for (JsonElement value : tileElement.getAsJsonArray())
			{
				TileCoordinate tile = parseTileCoordinate(value);
				if (tile == null)
				{
					return null;
				}
				tiles.add(tile);
			}
		}

		List<List<TileCoordinate>> polygons = new ArrayList<>();
		JsonElement polygonElement = root.get("polygons");
		if (polygonElement != null)
		{
			if (!polygonElement.isJsonArray() || polygonElement.getAsJsonArray().size() > 128)
			{
				return null;
			}
			for (JsonElement polygonValue : polygonElement.getAsJsonArray())
			{
				if (!polygonValue.isJsonArray() || polygonValue.getAsJsonArray().size() < 3
					|| polygonValue.getAsJsonArray().size() > 64)
				{
					return null;
				}
				List<TileCoordinate> polygon = new ArrayList<>();
				for (JsonElement vertexValue : polygonValue.getAsJsonArray())
				{
					TileCoordinate vertex = parseTileCoordinate(vertexValue);
					if (vertex == null)
					{
						return null;
					}
					polygon.add(vertex);
				}
				polygons.add(Collections.unmodifiableList(polygon));
			}
		}
		return new ProfileBoundary(tiles, polygons);
	}

	private static TileCoordinate parseTileCoordinate(JsonElement element)
	{
		if (!element.isJsonObject())
		{
			return null;
		}
		JsonObject object = element.getAsJsonObject();
		if (!object.has("x") || !object.has("y") || !object.has("plane")
			|| !object.get("x").isJsonPrimitive() || !object.get("y").isJsonPrimitive()
			|| !object.get("plane").isJsonPrimitive()
			|| !object.getAsJsonPrimitive("x").isNumber()
			|| !object.getAsJsonPrimitive("y").isNumber()
			|| !object.getAsJsonPrimitive("plane").isNumber())
		{
			return null;
		}
		try
		{
			int x = object.get("x").getAsInt();
			int y = object.get("y").getAsInt();
			int plane = object.get("plane").getAsInt();
			if (object.get("x").getAsDouble() != x || object.get("y").getAsDouble() != y
				|| object.get("plane").getAsDouble() != plane)
			{
				return null;
			}
			return x >= 0 && x <= 16383 && y >= 0 && y <= 16383 && plane >= 0 && plane <= 3
				? new TileCoordinate(x, y, plane) : null;
		}
		catch (RuntimeException ex)
		{
			return null;
		}
	}

	static final class ProfileImportResult
	{
		final String message;
		final String profileName;
		final boolean imported;
		final boolean existing;

		private ProfileImportResult(String message, String profileName, boolean imported, boolean existing)
		{
			this.message = message;
			this.profileName = profileName;
			this.imported = imported;
			this.existing = existing;
		}

		static ProfileImportResult imported(String profileName)
		{
			return new ProfileImportResult("Imported profile: " + profileName, profileName, true, false);
		}

		static ProfileImportResult existing(String profileName)
		{
			return new ProfileImportResult("A profile with this name already exists.", profileName, false, true);
		}

		static ProfileImportResult error(String message)
		{
			return new ProfileImportResult(message, null, false, false);
		}
	}

	void setProfileActive(String profileName, boolean active)
	{
		if (!savedProfiles.containsKey(profileName))
		{
			return;
		}

		Set<String> updatedNames = new LinkedHashSet<>(activeProfileNames);
		if (active)
		{
			updatedNames.add(profileName);
		}
		else
		{
			updatedNames.remove(profileName);
		}
		activeProfileNames = Collections.unmodifiableSet(updatedNames);
		persistActiveProfiles(activeProfileNames);
		rebuildActiveProfileCache();
		rebuildEffectiveHiddenItems();
	}

	void deleteProfile(String profileName)
	{
		if (!savedProfiles.containsKey(profileName))
		{
			return;
		}

		Map<String, Set<Integer>> profiles = new LinkedHashMap<>(savedProfiles);
		Map<String, Set<Integer>> regions = new LinkedHashMap<>(savedProfileRegions);
		profiles.remove(profileName);
		regions.remove(profileName);
		if (activeProfileNames.contains(profileName))
		{
			Set<String> updatedNames = new LinkedHashSet<>(activeProfileNames);
			updatedNames.remove(profileName);
			activeProfileNames = Collections.unmodifiableSet(updatedNames);
			persistActiveProfiles(activeProfileNames);
			rebuildActiveProfileCache();
		}
		Map<String, ProfileBoundary> boundaries = new LinkedHashMap<>(savedProfileBoundaries);
		boundaries.remove(profileName);
		setSavedProfiles(profiles, regions, boundaries);
	}

	List<String> getGroundItemsOverlaps()
	{
		List<String> overlaps = new ArrayList<>();
		for (int itemId : getGroundItemsOverlapIds())
		{
			String itemName = getItemName(itemId).trim();
			overlaps.add(itemName + " (ID: " + itemId + ")");
		}
		overlaps.sort(String.CASE_INSENSITIVE_ORDER);
		return overlaps;
	}

	Set<Integer> getGroundItemsOverlapIds()
	{
		if (!isGroundItemsPluginActive())
		{
			return Collections.emptySet();
		}

		Set<String> groundItemsNames = new HashSet<>();
		String configuredItems = configManager.getConfiguration("grounditems", "highlightedItems", String.class);
		if (configuredItems == null)
		{
			return Collections.emptySet();
		}

		for (String value : Text.fromCSV(configuredItems))
		{
			String name = value.trim();
			int filterStart = Math.min(indexOrEnd(name, '<'), indexOrEnd(name, '>'));
			String pattern = name.substring(0, filterStart).trim();
			if (!pattern.isEmpty())
			{
				groundItemsNames.add(pattern);
			}
		}

		Set<Integer> overlaps = new HashSet<>();
		for (int itemId : hiddenItemIds)
		{
			String itemName = getItemName(itemId).trim();
			if (!itemName.equalsIgnoreCase("Unknown item")
				&& groundItemsNames.stream().anyMatch(pattern -> matchesGroundItemsName(pattern, itemName)))
			{
				overlaps.add(itemId);
			}
		}
		return overlaps;
	}

	private static boolean matchesGroundItemsName(String pattern, String itemName)
	{
		return pattern.contains("*")
			? WildcardMatcher.matches(pattern, itemName)
			: pattern.equalsIgnoreCase(itemName);
	}

	private void refreshGroundItemsPluginHiddenItemIds()
	{
		if (!hideGroundItemsPluginItems || !isGroundItemsPluginActive())
		{
			groundItemsPluginHiddenItemIds = Collections.emptySet();
			return;
		}

		try
		{
			String configuredItems = configManager.getConfiguration("grounditems", "hiddenItems", String.class);
			if (configuredItems == null)
			{
				groundItemsPluginHiddenItemIds = Collections.emptySet();
				return;
			}

			Set<String> patterns = new HashSet<>();
			for (String value : Text.fromCSV(configuredItems))
			{
				String name = value.trim();
				int filterStart = Math.min(indexOrEnd(name, '<'), indexOrEnd(name, '>'));
				String pattern = name.substring(0, filterStart).trim();
				if (!pattern.isEmpty())
				{
					patterns.add(pattern);
				}
			}

			Set<Integer> matchingIds = new HashSet<>();
			for (int itemId = 0; itemId < client.getItemCount(); itemId++)
			{
				String itemName = itemManager.getItemComposition(itemId).getName();
				if (itemName != null && patterns.stream().anyMatch(pattern -> matchesGroundItemsName(pattern, itemName)))
				{
					matchingIds.add(itemId);
				}
			}
			groundItemsPluginHiddenItemIds = Collections.unmodifiableSet(matchingIds);
		}
		catch (RuntimeException ex)
		{
			groundItemsPluginHiddenItemIds = Collections.emptySet();
			log.debug("Unable to read the Ground Items hidden-item list; integration disabled for this refresh", ex);
		}
		panel.refresh();
	}

	boolean isGroundItemsPluginActive()
	{
		for (Plugin plugin : pluginManager.getPlugins())
		{
			if (plugin instanceof GroundItemsPlugin)
			{
				return pluginManager.isPluginActive(plugin);
			}
		}
		return false;
	}

	private static int indexOrEnd(String value, char character)
	{
		int index = value.indexOf(character);
		return index == -1 ? value.length() : index;
	}

	String getItemName(int itemId)
	{
		return itemNames.getOrDefault(itemId, "Unknown item");
	}

	void resolveItemNames()
	{
		resolveItemNames(hiddenItemIds);
	}

	void resolveItemNames(Collection<Integer> ids)
	{
		Set<Integer> idsToResolve = new HashSet<>(ids);
		clientThread.invoke(() ->
		{
			for (int itemId : idsToResolve)
			{
				rememberItemName(itemId);
			}
			panel.refresh();
			panel.refreshPopularSearchResults();
		});
	}

	private void rememberItemName(int itemId)
	{
		itemNames.putIfAbsent(itemId, itemManager.getItemComposition(itemId).getName());
	}

	private void setHiddenItemIds(Set<Integer> ids)
	{
		globalHiddenItemIds = Collections.unmodifiableSet(new HashSet<>(ids));
		// This pending value represents only the persisted global list. The effective
		// runtime set also contains active profile IDs and must never be loaded back
		// into the global list during a state refresh.
		pendingHiddenItemIds = globalHiddenItemIds;
		persistGlobalHiddenItemIds(globalHiddenItemIds);
		rebuildEffectiveHiddenItems();
	}

	private void rebuildEffectiveHiddenItems()
	{
		Set<Integer> effectiveIds = new HashSet<>(globalHiddenItemIds);
		effectiveIds.addAll(activeProfileItemIds);
		Set<Integer> updatedIds = Collections.unmodifiableSet(effectiveIds);
		hiddenItemIds = updatedIds;
		resolveItemNames();
		panel.refresh();
	}

	private void rebuildActiveProfileCache()
	{
		Set<Integer> itemIds = new HashSet<>();
		List<ActiveProfileData> profiles = new ArrayList<>();
		Set<String> validNames = new LinkedHashSet<>();
		for (String profileName : activeProfileNames)
		{
			Set<Integer> ids = savedProfiles.get(profileName);
			if (ids == null)
			{
				continue;
			}

			validNames.add(profileName);
			Set<Integer> regionIds = savedProfileRegions.containsKey(profileName)
				? savedProfileRegions.get(profileName)
				: Collections.emptySet();
			ProfileBoundary boundary = copyBoundary(savedProfileBoundaries.get(profileName));
			profiles.add(new ActiveProfileData(profileName, ids, regionIds, boundary));
			itemIds.addAll(ids);
		}

		activeProfileNames = Collections.unmodifiableSet(validNames);
		activeProfileItemIds = Collections.unmodifiableSet(itemIds);
		activeProfiles = Collections.unmodifiableList(profiles);
	}

	private void persistGlobalHiddenItemIds(Set<Integer> ids)
	{
		String value = serializeHiddenItemIds(ids);
		setHiddenItemIdsConfiguration(value, configManager.getRSProfileKey());
	}

	private void persistActiveProfiles(Collection<String> profileNames)
	{
		String profileKey = configManager.getRSProfileKey();
		if (profileKey == null)
		{
			return;
		}

		synchronized (this)
		{
			configWrite = configWrite.handle((ignored, error) -> null)
				.thenRunAsync(() ->
				{
					if (profileNames.isEmpty())
					{
						configManager.unsetConfiguration(
							HideGroundItemsConfig.GROUP, profileKey, ACTIVE_PROFILE_CONFIG_KEY);
					}
					else
					{
						configManager.setConfiguration(
							HideGroundItemsConfig.GROUP, profileKey, ACTIVE_PROFILE_CONFIG_KEY,
							gson.toJson(profileNames));
					}
				}, executor);
		}
	}

	private static String serializeHiddenItemIds(Set<Integer> ids)
	{
		Set<String> values = new java.util.TreeSet<>();
		ids.forEach(id -> values.add(String.valueOf(id)));
		return Text.toCSV(values);
	}

	private void setConfiguration(String key, Object value)
	{
		synchronized (this)
		{
			configWrite = configWrite.handle((ignored, error) -> null)
				.thenRunAsync(() ->
				{
					configManager.setConfiguration(HideGroundItemsConfig.GROUP, key, value);
				}, executor);
		}
	}

	private void setHiddenItemIdsConfiguration(String value, String profileKey)
	{
		synchronized (this)
		{
			configWrite = configWrite.handle((ignored, error) -> null)
				.thenRunAsync(() ->
				{
					if (profileKey == null)
					{
						// Search can be used before login; retain a temporary global value
						// until a RuneScape profile becomes available.
						configManager.setConfiguration(HideGroundItemsConfig.GROUP, HIDDEN_ITEM_IDS_CONFIG_KEY, value);
					}
					else
					{
						configManager.setConfiguration(
							HideGroundItemsConfig.GROUP, profileKey, HIDDEN_ITEM_IDS_CONFIG_KEY, value);
					}
				}, executor);
		}
	}

	private void setSavedProfiles(Map<String, Set<Integer>> profiles, Map<String, Set<Integer>> regions,
		Map<String, ProfileBoundary> boundaries)
	{
		Map<String, Set<Integer>> copy = new LinkedHashMap<>();
		for (Map.Entry<String, Set<Integer>> entry : profiles.entrySet())
		{
			copy.put(entry.getKey(), Collections.unmodifiableSet(new HashSet<>(entry.getValue())));
		}
		savedProfiles = Collections.unmodifiableMap(copy);
		Map<String, Set<Integer>> regionCopy = new LinkedHashMap<>();
		for (Map.Entry<String, Set<Integer>> entry : regions.entrySet())
		{
			if (copy.containsKey(entry.getKey()))
			{
				regionCopy.put(entry.getKey(), Collections.unmodifiableSet(new HashSet<>(entry.getValue())));
			}
		}
		savedProfileRegions = Collections.unmodifiableMap(regionCopy);
		Map<String, ProfileBoundary> boundaryCopy = new LinkedHashMap<>();
		for (Map.Entry<String, ProfileBoundary> entry : boundaries.entrySet())
		{
			if (copy.containsKey(entry.getKey()))
			{
				boundaryCopy.put(entry.getKey(), copyBoundary(entry.getValue()));
			}
		}
		savedProfileBoundaries = Collections.unmodifiableMap(boundaryCopy);
		rebuildActiveProfileCache();
		rebuildEffectiveHiddenItems();
		savedProfilesLoaded = true;
		panel.refresh();

		String value = gson.toJson(copy);
		String regionValue = gson.toJson(regionCopy);
		String boundaryValue = gson.toJson(boundaryCopy);
		String profileKey = configManager.getRSProfileKey();
		if (profileKey == null)
		{
			return;
		}

		synchronized (this)
		{
			configWrite = configWrite.handle((ignored, error) -> null)
				.thenRunAsync(() ->
				{
					configManager.setConfiguration(
						HideGroundItemsConfig.GROUP, profileKey, SAVED_PROFILES_CONFIG_KEY, value);
					configManager.setConfiguration(
						HideGroundItemsConfig.GROUP, profileKey, SAVED_PROFILE_REGIONS_CONFIG_KEY, regionValue);
					configManager.setConfiguration(
						HideGroundItemsConfig.GROUP, profileKey, SAVED_PROFILE_BOUNDARIES_CONFIG_KEY, boundaryValue);
				}, executor);
		}
	}

	private void loadSavedProfiles()
	{
		String value = configManager.getRSProfileConfiguration(
			HideGroundItemsConfig.GROUP, SAVED_PROFILES_CONFIG_KEY);
		if (value == null || value.trim().isEmpty())
		{
			savedProfiles = Collections.emptyMap();
			savedProfileBoundaries = Collections.emptyMap();
			savedProfilesLoaded = true;
			return;
		}

		try
		{
			Map<String, List<Integer>> decoded = gson.fromJson(value,
				new TypeToken<Map<String, List<Integer>>>() { }.getType());
			Map<String, Set<Integer>> profiles = new LinkedHashMap<>();
			if (decoded != null)
			{
				for (Map.Entry<String, List<Integer>> entry : decoded.entrySet())
				{
					String name = normalizeProfileName(entry.getKey());
					if (name != null && entry.getValue() != null)
					{
						profiles.put(name, Collections.unmodifiableSet(new HashSet<>(entry.getValue())));
					}
				}
			}
			savedProfiles = Collections.unmodifiableMap(profiles);
			loadSavedProfileRegions();
			loadSavedProfileBoundaries();
		}
		catch (RuntimeException ex)
		{
			savedProfiles = Collections.emptyMap();
			log.warn("Unable to load saved Hide Ground Items profiles", ex);
		}
		savedProfilesLoaded = true;
	}

	private void loadSavedProfileRegions()
	{
		String value = configManager.getRSProfileConfiguration(
			HideGroundItemsConfig.GROUP, SAVED_PROFILE_REGIONS_CONFIG_KEY);
		if (value == null || value.trim().isEmpty())
		{
			savedProfileRegions = Collections.emptyMap();
			return;
		}

		try
		{
			Map<String, List<Integer>> decoded = gson.fromJson(value,
				new TypeToken<Map<String, List<Integer>>>() { }.getType());
			Map<String, Set<Integer>> regions = new LinkedHashMap<>();
			if (decoded != null)
			{
				for (Map.Entry<String, List<Integer>> entry : decoded.entrySet())
				{
					String name = normalizeProfileName(entry.getKey());
					if (name != null && savedProfiles.containsKey(name) && entry.getValue() != null)
					{
						regions.put(name, normalizeRegionIds(entry.getValue()));
					}
				}
			}
			savedProfileRegions = Collections.unmodifiableMap(regions);
		}
		catch (RuntimeException ex)
		{
			savedProfileRegions = Collections.emptyMap();
			log.warn("Unable to load saved Hide Ground Items profile regions", ex);
		}
	}

	private void loadSavedProfileBoundaries()
	{
		String value = configManager.getRSProfileConfiguration(
			HideGroundItemsConfig.GROUP, SAVED_PROFILE_BOUNDARIES_CONFIG_KEY);
		if (value == null || value.trim().isEmpty())
		{
			savedProfileBoundaries = Collections.emptyMap();
			return;
		}

		try
		{
			Map<String, ProfileBoundary> decoded = gson.fromJson(value,
				new TypeToken<Map<String, ProfileBoundary>>() { }.getType());
			Map<String, ProfileBoundary> boundaries = new LinkedHashMap<>();
			if (decoded != null)
			{
				for (Map.Entry<String, ProfileBoundary> entry : decoded.entrySet())
				{
					String name = normalizeProfileName(entry.getKey());
					if (name != null && savedProfiles.containsKey(name))
					{
						boundaries.put(name, copyBoundary(entry.getValue()));
					}
				}
			}
			savedProfileBoundaries = Collections.unmodifiableMap(boundaries);
		}
		catch (RuntimeException ex)
		{
			savedProfileBoundaries = Collections.emptyMap();
			log.warn("Unable to load saved Hide Ground Items profile boundaries", ex);
		}
	}

	private void loadActiveProfile()
	{
		String configured = configManager.getRSProfileConfiguration(
			HideGroundItemsConfig.GROUP, ACTIVE_PROFILE_CONFIG_KEY);
		Set<String> names = new LinkedHashSet<>();
		if (configured != null && !configured.trim().isEmpty())
		{
			try
			{
				if (configured.trim().startsWith("["))
				{
					List<String> decoded = gson.fromJson(configured,
						new TypeToken<List<String>>() { }.getType());
					if (decoded != null)
					{
						for (String name : decoded)
						{
							String normalized = normalizeProfileName(name);
							if (normalized != null && savedProfiles.containsKey(normalized))
							{
								names.add(normalized);
							}
						}
					}
				}
				else
				{
					String normalized = normalizeProfileName(configured);
					if (normalized != null && savedProfiles.containsKey(normalized))
					{
						names.add(normalized);
					}
				}
			}
			catch (RuntimeException ex)
			{
				log.debug("Unable to load active Hide Ground Items profiles", ex);
			}
		}
		activeProfileNames = Collections.unmodifiableSet(names);
		rebuildActiveProfileCache();
		rebuildEffectiveHiddenItems();
	}

	private static Set<Integer> normalizeRegionIds(Collection<Integer> regionIds)
	{
		Set<Integer> normalized = new java.util.TreeSet<>();
		if (regionIds != null)
		{
			for (Integer regionId : regionIds)
			{
				if (regionId != null && regionId >= 0)
				{
					normalized.add(regionId);
				}
			}
		}
		return normalized;
	}

	private static String normalizeProfileName(String profileName)
	{
		if (profileName == null)
		{
			return null;
		}

		String normalized = profileName.trim();
		return normalized.isEmpty() ? null : normalized.substring(0, Math.min(normalized.length(), 32));
	}

	private void updateState()
	{
		Boolean configuredHideAll = configManager.getConfiguration(HideGroundItemsConfig.GROUP, "hideAll", Boolean.class);
		Boolean configuredHideListedItems = configManager.getConfiguration(HideGroundItemsConfig.GROUP, "hideListedItems", Boolean.class);
		String legacyConfiguredItemIds = configManager.getConfiguration(
			HideGroundItemsConfig.GROUP, HIDDEN_ITEM_IDS_CONFIG_KEY, String.class);
		String configuredItemIds = configManager.getRSProfileConfiguration(
			HideGroundItemsConfig.GROUP, HIDDEN_ITEM_IDS_CONFIG_KEY);
		hideAll = configuredHideAll != null && configuredHideAll;
		hideListedItems = configuredHideListedItems == null || configuredHideListedItems;
		Boolean configuredHideGroundItemLabels = configManager.getConfiguration(
			HideGroundItemsConfig.GROUP, "hideGroundItemLabels", Boolean.class);
		if (configuredHideGroundItemLabels != null)
		{
			hideGroundItemLabels = configuredHideGroundItemLabels;
		}
		else
		{
			hideGroundItemLabels = false;
		}
		Boolean configuredHideGroundItemsPluginItems = configManager.getConfiguration(
			HideGroundItemsConfig.GROUP, "hideGroundItemsPluginItems", Boolean.class);
		hideGroundItemsPluginItems = configuredHideGroundItemsPluginItems != null && configuredHideGroundItemsPluginItems;
		Boolean configuredGroupItemsByName = configManager.getConfiguration(
			HideGroundItemsConfig.GROUP, "groupItemsByName", Boolean.class);
		groupItemsByName = configuredGroupItemsByName == null || configuredGroupItemsByName;
		Boolean configuredRemoveHiddenItemsFromSearch = configManager.getConfiguration(
			HideGroundItemsConfig.GROUP, "removeHiddenItemsFromSearch", Boolean.class);
		removeHiddenItemsFromSearch = configuredRemoveHiddenItemsFromSearch == null || configuredRemoveHiddenItemsFromSearch;
		if (!savedProfilesLoaded && configManager.getRSProfileKey() != null)
		{
			loadSavedProfiles();
			loadActiveProfile();
		}
		if (!hiddenItemIdsLoaded)
		{
			if (configuredItemIds == null)
			{
				configuredItemIds = legacyConfiguredItemIds;
				if (configuredItemIds != null && configManager.getRSProfileKey() != null)
				{
					configManager.setRSProfileConfiguration(
						HideGroundItemsConfig.GROUP, HIDDEN_ITEM_IDS_CONFIG_KEY, configuredItemIds);
					configManager.unsetConfiguration(HideGroundItemsConfig.GROUP, HIDDEN_ITEM_IDS_CONFIG_KEY);
				}
			}

			Set<Integer> ids = new HashSet<>();
			for (String value : Text.fromCSV(configuredItemIds == null ? "" : configuredItemIds))
			{
				try
				{
					ids.add(Integer.parseInt(value.trim()));
				}
				catch (NumberFormatException ignored)
				{
					log.debug("Ignoring invalid hidden ground item ID: {}", value);
				}
			}
			Set<Integer> pendingIds = pendingHiddenItemIds;
			if (pendingIds != null)
			{
				ids = new HashSet<>(pendingIds);
			}
			globalHiddenItemIds = Collections.unmodifiableSet(ids);
			hiddenItemIdsLoaded = true;
			rebuildEffectiveHiddenItems();
			resolveItemNames();
		}
		clientThread.invoke(this::refreshGroundItemsPluginHiddenItemIds);
	}

	private void updateGroundItemLabels()
	{
		if (!isGroundItemsPluginActive())
		{
			return;
		}

		if (!hideGroundItemLabels)
		{
			restoreGroundItemLabelsForUser();
			return;
		}

		String current = configManager.getConfiguration("grounditems", "itemHighlightMode", String.class);
		if (!labelsOverridden)
		{
			originalItemHighlightMode = current;
			labelsOverridden = true;
		}

		if (!"NONE".equals(current))
		{
			configManager.setConfiguration("grounditems", "itemHighlightMode", "NONE");
		}
	}

	private void restoreGroundItemLabelsForUser()
	{
		if (!isGroundItemsPluginActive())
		{
			return;
		}

		restoreGroundItemLabels(true);
		if ("NONE".equals(configManager.getConfiguration("grounditems", "itemHighlightMode", String.class)))
		{
			configManager.setConfiguration("grounditems", "itemHighlightMode", "BOTH");
		}
	}

	private void restoreGroundItemLabels(boolean userRequested)
	{
		if (!labelsOverridden)
		{
			return;
		}

		String current = configManager.getConfiguration("grounditems", "itemHighlightMode", String.class);
		if ("NONE".equals(current))
		{
			String restored = originalItemHighlightMode;
			if (userRequested && (restored == null || "NONE".equals(restored)))
			{
				restored = "BOTH";
			}
			if (restored == null)
			{
				configManager.unsetConfiguration("grounditems", "itemHighlightMode");
			}
			else
			{
				configManager.setConfiguration("grounditems", "itemHighlightMode", restored);
			}
		}

		labelsOverridden = false;
		originalItemHighlightMode = null;
	}

	private boolean shouldDraw(Renderable renderable, boolean drawingUI)
	{
		return !(renderable instanceof TileItem && isHiddenForRender((TileItem) renderable));
	}

	private boolean isHiddenForRender(TileItem item)
	{
		return isHidden(item)
			|| (revealHiddenItemsHotkeyPressed && isHiddenIgnoringReveal(item));
	}

	static final class RevealItemHitbox
	{
		final java.awt.Rectangle bounds;
		final int itemId;
		final boolean remove;

		RevealItemHitbox(java.awt.Rectangle bounds, int itemId, boolean remove)
		{
			this.bounds = bounds;
			this.itemId = itemId;
			this.remove = remove;
		}
	}

	private BufferedImage createIcon()
	{
		try (InputStream stream = HideGroundItemsPlugin.class.getResourceAsStream("/hide_ground_items_icon.png"))
		{
			if (stream != null)
			{
				BufferedImage icon = ImageIO.read(stream);
				if (icon != null)
				{
					return icon;
				}
			}
		}
		catch (IOException ex)
		{
			log.warn("Unable to load the Hide Ground Items icon", ex);
		}

		// Keep plugin startup resilient if a packaged resource is ever missing.
		BufferedImage icon = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = icon.createGraphics();
		graphics.setColor(new Color(60, 60, 60));
		graphics.fillRect(1, 1, 14, 14);
		graphics.setColor(new Color(220, 170, 70));
		graphics.fillRect(4, 4, 8, 8);
		graphics.setColor(Color.BLACK);
		graphics.drawRect(1, 1, 14, 14);
		graphics.dispose();
		return icon;
	}

	@Provides
	HideGroundItemsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(HideGroundItemsConfig.class);
	}
}
