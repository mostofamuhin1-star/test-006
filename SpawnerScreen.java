package com.example.dimmobspawners.client.screen;

import com.example.dimmobspawners.blockentity.AbstractDimensionSpawnerBlockEntity;
import com.example.dimmobspawners.menu.SpawnerMenu;
import com.example.dimmobspawners.network.SaveSpawnerSettingsPayload;
import com.example.dimmobspawners.spawner.HabitatType;
import com.example.dimmobspawners.spawner.SpawnerCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/**
 * Unified multi-step GUI for Mob Spawner Normal, Custom, and All:
 * 1. ROOT: "Size" and "Mob Filter" buttons + live status readout
 * 2. SIZE: Area selector (1x1..max) + Mob Spawn Delay (default 0, +/- seconds & minutes) + Per Wave + Done
 * 3. HABITAT: Checkboxes for Land, Water, Air + Confirm
 * 4. CHECKLIST: Scrollable tick-mark list with mob icon/picture next to each name + Select All / Clear + Done
 */
public class SpawnerScreen extends AbstractContainerScreen<SpawnerMenu> {
    private enum Step {
        ROOT,
        SIZE,
        HABITAT,
        CHECKLIST
    }

    private static final int PANEL_W = 290;
    private static final int PANEL_H = 240;
    private static final int LIST_ROW_H = 18;
    private static final int VISIBLE_ROWS = 6;

    private Step currentStep = Step.ROOT;

    // Draft edits committed when clicking Done
    private boolean draftInitialized = false;
    private int draftSize = 10;
    private int draftHabitatMask = HabitatType.ALL_MASK;
    private boolean draftBlacklist = false;
    private int draftDelayTicks = 0; // Default 0 = continuous, no delay
    private int draftMobsPerWave = 2;
    private int draftWarmupTicks = 10; // Default 0.5s (10 ticks) after redstone ON
    private final Set<ResourceLocation> draftSelectedMobs = new LinkedHashSet<>();

    private final List<SpawnerMenu.ClientMobEntry> filteredList = new ArrayList<>();
    private final Map<ResourceLocation, ItemStack> iconCache = new HashMap<>();
    private int scrollOffset = 0;

    public SpawnerScreen(SpawnerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_W;
        this.imageHeight = PANEL_H;
        this.menu.setOnStateSynced(this::onMenuSynced);
    }

    private void loadDraftFromMenu() {
        this.draftSize = this.menu.getSpawnSize();
        this.draftHabitatMask = this.menu.getHabitatMask();
        this.draftBlacklist = this.menu.isUseBlacklist();
        this.draftDelayTicks = this.menu.getSpawnDelayTicks();
        this.draftMobsPerWave = this.menu.getMobsPerWave();
        this.draftWarmupTicks = this.menu.getWarmupConfigTicks();
        this.draftSelectedMobs.clear();
        this.draftSelectedMobs.addAll(this.menu.getSelectedMobs());
        this.draftInitialized = true;
    }

    private void onMenuSynced() {
        if (!this.draftInitialized || this.currentStep == Step.ROOT) {
            loadDraftFromMenu();
        }
        rebuildFilteredList();
        refreshWidgets();
    }

    @Override
    protected void init() {
        super.init();
        if (!this.draftInitialized) {
            loadDraftFromMenu();
        }
        rebuildFilteredList();
        buildCurrentStepWidgets();
    }

    private void refreshWidgets() {
        clearWidgets();
        buildCurrentStepWidgets();
    }

    private void switchStep(Step next) {
        this.currentStep = next;
        this.scrollOffset = 0;
        if (next == Step.CHECKLIST) {
            rebuildFilteredList();
        }
        refreshWidgets();
    }

    private void rebuildFilteredList() {
        filteredList.clear();
        for (SpawnerMenu.ClientMobEntry entry : menu.getAvailableMobs()) {
            if (entry.habitat().isSelected(draftHabitatMask)) {
                filteredList.add(entry);
            }
        }
        int maxScroll = Math.max(0, filteredList.size() - VISIBLE_ROWS);
        scrollOffset = Mth.clamp(scrollOffset, 0, maxScroll);
    }

    private void adjustDelay(int deltaTicks) {
        int minDelay = Math.max(0, menu.getMinDelayConfig());
        draftDelayTicks = Mth.clamp(draftDelayTicks + deltaTicks, minDelay, AbstractDimensionSpawnerBlockEntity.MAX_DELAY_TICKS);
        refreshWidgets();
    }

    private void adjustWarmup(int deltaTicks) {
        draftWarmupTicks = Mth.clamp(draftWarmupTicks + deltaTicks, 0, AbstractDimensionSpawnerBlockEntity.MAX_DELAY_TICKS);
        refreshWidgets();
    }

    private String formatWarmup(int ticks) {
        if (ticks <= 0) return "0.0s (Instant)";
        float seconds = ticks / 20.0f;
        if (seconds >= 60.0f) {
            int mins = (int) (seconds / 60);
            float rem = seconds - (mins * 60);
            return rem > 0.05f ? String.format("%dm %.1fs", mins, rem) : mins + "m";
        }
        return String.format("%.1fs", seconds);
    }

    private String formatDelay(int ticks) {
        int totalSeconds = ticks / 20;
        if (totalSeconds <= 0) return "0s (No Delay)";
        int mins = totalSeconds / 60;
        int secs = totalSeconds % 60;
        if (mins > 0 && secs > 0) return mins + "m " + secs + "s";
        if (mins > 0) return mins + "m";
        return secs + "s";
    }

    private void buildCurrentStepWidgets() {
        int x = leftPos;
        int y = topPos;

        switch (currentStep) {
            case ROOT -> {
                addRenderableWidget(Button.builder(
                        Component.literal("Size (" + draftSize + "x" + draftSize + ")"),
                        b -> switchStep(Step.SIZE)
                ).bounds(x + 65, y + 86, 160, 24).build());

                addRenderableWidget(Button.builder(
                        Component.literal("Mob Filter"),
                        b -> switchStep(Step.HABITAT)
                ).bounds(x + 65, y + 118, 160, 24).build());

                addRenderableWidget(Button.builder(
                        Component.literal("Done"),
                        b -> sendSaveAndClose()
                ).bounds(x + 95, y + 180, 100, 22).build());
            }

            case SIZE -> {
                int maxSize = Math.max(1, menu.getMaxSizeConfig());
                // Area size controls
                addRenderableWidget(Button.builder(Component.literal("-"), b -> {
                    draftSize = Math.max(1, draftSize - 1);
                    refreshWidgets();
                }).bounds(x + 60, y + 54, 28, 18).build());

                addRenderableWidget(Button.builder(Component.literal("+"), b -> {
                    draftSize = Math.min(maxSize, draftSize + 1);
                    refreshWidgets();
                }).bounds(x + 202, y + 54, 28, 18).build());

                // Redstone Start Delay (Warmup): default 0.5s (10t), adjustable with -5s/-0.5s/+0.5s/+5s
                addRenderableWidget(Button.builder(Component.literal("-5s"), b -> adjustWarmup(-100))
                        .bounds(x + 14, y + 92, 34, 18).build());
                addRenderableWidget(Button.builder(Component.literal("-0.5s"), b -> adjustWarmup(-10))
                        .bounds(x + 52, y + 92, 40, 18).build());
                addRenderableWidget(Button.builder(Component.literal("+0.5s"), b -> adjustWarmup(10))
                        .bounds(x + 198, y + 92, 40, 18).build());
                addRenderableWidget(Button.builder(Component.literal("+5s"), b -> adjustWarmup(100))
                        .bounds(x + 242, y + 92, 34, 18).build());

                // Mob Spawn Delay controls: -1m, -1s, +1s, +1m (Default: 0s)
                addRenderableWidget(Button.builder(Component.literal("-1m"), b -> adjustDelay(-1200))
                        .bounds(x + 14, y + 132, 34, 18).build());
                addRenderableWidget(Button.builder(Component.literal("-1s"), b -> adjustDelay(-20))
                        .bounds(x + 52, y + 132, 34, 18).build());
                addRenderableWidget(Button.builder(Component.literal("+1s"), b -> adjustDelay(20))
                        .bounds(x + 204, y + 132, 34, 18).build());
                addRenderableWidget(Button.builder(Component.literal("+1m"), b -> adjustDelay(1200))
                        .bounds(x + 242, y + 132, 34, 18).build());

                // Mobs per wave controls
                addRenderableWidget(Button.builder(Component.literal("-"), b -> {
                    draftMobsPerWave = Math.max(1, draftMobsPerWave - 1);
                    refreshWidgets();
                }).bounds(x + 60, y + 170, 28, 18).build());

                addRenderableWidget(Button.builder(Component.literal("+"), b -> {
                    draftMobsPerWave = Math.min(menu.getMaxPerWaveConfig(), draftMobsPerWave + 1);
                    refreshWidgets();
                }).bounds(x + 202, y + 170, 28, 18).build());

                addRenderableWidget(Button.builder(Component.literal("Back"), b -> switchStep(Step.ROOT))
                        .bounds(x + 30, y + 204, 80, 22).build());
                addRenderableWidget(Button.builder(Component.literal("Done"), b -> sendSaveAndClose())
                        .bounds(x + 180, y + 204, 80, 22).build());
            }

            case HABITAT -> {
                for (int i = 0; i < HabitatType.values().length; i++) {
                    HabitatType h = HabitatType.values()[i];
                    boolean checked = h.isSelected(draftHabitatMask);
                    String label = checked
                            ? "§a[X] " + h.getDisplayName() + " (ON)"
                            : "§7[ ] " + h.getDisplayName() + " (OFF)";
                    addRenderableWidget(Button.builder(Component.literal(label), b -> {
                        draftHabitatMask = h.toggle(draftHabitatMask);
                        rebuildFilteredList();
                        refreshWidgets();
                    }).bounds(x + 65, y + 68 + i * 28, 160, 22).build());
                }

                addRenderableWidget(Button.builder(Component.literal("Back"), b -> switchStep(Step.ROOT))
                        .bounds(x + 30, y + 180, 80, 22).build());
                addRenderableWidget(Button.builder(Component.literal("Confirm"), b -> switchStep(Step.CHECKLIST))
                        .bounds(x + 180, y + 180, 80, 22).build());
            }

            case CHECKLIST -> {
                // Quick toolbar: Select All / Clear / Mode toggle
                addRenderableWidget(Button.builder(Component.literal("All"), b -> {
                    for (SpawnerMenu.ClientMobEntry e : filteredList) {
                        draftSelectedMobs.add(e.id());
                    }
                    refreshWidgets();
                }).bounds(x + 14, y + 36, 48, 18).build());

                addRenderableWidget(Button.builder(Component.literal("Clear"), b -> {
                    for (SpawnerMenu.ClientMobEntry e : filteredList) {
                        draftSelectedMobs.remove(e.id());
                    }
                    refreshWidgets();
                }).bounds(x + 66, y + 36, 52, 18).build());

                addRenderableWidget(Button.builder(
                        Component.literal(draftBlacklist ? "Mode: Blacklist" : "Mode: Whitelist"),
                        b -> {
                            draftBlacklist = !draftBlacklist;
                            refreshWidgets();
                        }
                ).bounds(x + 124, y + 36, 114, 18).build());

                // Visible scrollable checkbox rows (extra left space inside label reserved for mob icon!)
                int listTop = y + 58;
                for (int row = 0; row < VISIBLE_ROWS; row++) {
                    int idx = scrollOffset + row;
                    if (idx >= filteredList.size()) break;
                    SpawnerMenu.ClientMobEntry entry = filteredList.get(idx);
                    boolean checked = draftSelectedMobs.contains(entry.id());
                    String name = formatMobName(entry.id());
                    String label = (checked ? "§a[X] " : "§7[ ] ") + name + " (" + entry.habitat().getDisplayName() + ")";

                    addRenderableWidget(Button.builder(Component.literal(label), b -> {
                        if (!draftSelectedMobs.remove(entry.id())) {
                            draftSelectedMobs.add(entry.id());
                        }
                        refreshWidgets();
                    }).bounds(x + 34, listTop + row * LIST_ROW_H, 220, LIST_ROW_H - 1).build());
                }

                // Scroll buttons
                addRenderableWidget(Button.builder(Component.literal("^"), b -> {
                    scrollOffset = Math.max(0, scrollOffset - 1);
                    refreshWidgets();
                }).bounds(x + 258, listTop, 18, 22).build());

                addRenderableWidget(Button.builder(Component.literal("v"), b -> {
                    int maxScroll = Math.max(0, filteredList.size() - VISIBLE_ROWS);
                    scrollOffset = Math.min(maxScroll, scrollOffset + 1);
                    refreshWidgets();
                }).bounds(x + 258, listTop + VISIBLE_ROWS * LIST_ROW_H - 22, 18, 22).build());

                addRenderableWidget(Button.builder(Component.literal("Back"), b -> switchStep(Step.HABITAT))
                        .bounds(x + 30, y + 180, 80, 22).build());
                addRenderableWidget(Button.builder(Component.literal("Done"), b -> sendSaveAndClose())
                        .bounds(x + 180, y + 180, 80, 22).build());
            }
        }
    }

    private ItemStack getMobIcon(ResourceLocation mobId) {
        return iconCache.computeIfAbsent(mobId, id -> {
            Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
            if (opt.isPresent()) {
                SpawnEggItem egg = SpawnEggItem.byId(opt.get());
                if (egg != null) {
                    return new ItemStack(egg);
                }
            }
            return ItemStack.EMPTY;
        });
    }

    private void sendSaveAndClose() {
        PacketDistributor.sendToServer(new SaveSpawnerSettingsPayload(
                menu.getBlockPos(),
                draftSize,
                draftHabitatMask,
                draftBlacklist,
                draftDelayTicks,
                draftMobsPerWave,
                draftWarmupTicks,
                new ArrayList<>(draftSelectedMobs)
        ));
        onClose();
    }

    private String formatMobName(ResourceLocation id) {
        Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
        String name = opt.map(t -> t.getDescription().getString()).orElse(id.getPath());
        if (name.length() > 16) {
            return name.substring(0, 15) + "..";
        }
        return name;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (currentStep == Step.CHECKLIST && !filteredList.isEmpty()) {
            int maxScroll = Math.max(0, filteredList.size() - VISIBLE_ROWS);
            scrollOffset = Mth.clamp(scrollOffset + (scrollY > 0 ? -1 : 1), 0, maxScroll);
            refreshWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        SpawnerCategory cat = menu.getCategory();
        int accent = 0xFF000000 | cat.getAccentColor();

        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, 0xF0181A22);
        graphics.renderOutline(x, y, PANEL_W, PANEL_H, accent);
        graphics.fill(x + 1, y + 1, x + PANEL_W - 1, y + 28, 0xFF232734);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        SpawnerCategory cat = menu.getCategory();
        graphics.drawString(font, title, 10, 10, cat.getAccentColor(), false);

        String statusText;
        int statusColor;
        if (!menu.isPowered()) {
            statusText = "Lever: OFF (Paused)";
            statusColor = 0xFFFF6666;
        } else if (menu.getWarmupRemainingTicks() > 0) {
            float sec = menu.getWarmupRemainingTicks() / 20.0f;
            statusText = String.format("Warmup: %.1fs", sec);
            statusColor = 0xFFFFCC44;
        } else {
            statusText = "Lever: ON (Active - Day & Night)";
            statusColor = 0xFF55FF88;
        }

        if (currentStep == Step.ROOT) {
            graphics.drawCenteredString(font, "Dimension: " + menu.getDimensionId(), PANEL_W / 2, 38, 0xFFD0D8E8);
            graphics.drawCenteredString(font, "Category: " + cat.getDisplayName() + " | Area: " + draftSize + "x" + draftSize, PANEL_W / 2, 52, 0xFFB0C0D8);
            graphics.drawCenteredString(font, statusText, PANEL_W / 2, 66, statusColor);
        } else if (currentStep == Step.SIZE) {
            graphics.drawCenteredString(font, "Area, Start Delay & Spawn Delay", PANEL_W / 2, 36, 0xFFE8EEF8);
            graphics.drawCenteredString(font, "Area: " + draftSize + "x" + draftSize, PANEL_W / 2, 59, 0xFFFFFFFF);
            graphics.drawCenteredString(font, "Redstone Start Delay (Warmup)", PANEL_W / 2, 80, 0xFFFFCC66);
            graphics.drawCenteredString(font, formatWarmup(draftWarmupTicks), PANEL_W / 2, 97, 0xFFFFFFFF);
            graphics.drawCenteredString(font, "Mob Spawn Delay", PANEL_W / 2, 120, 0xFF99CCFF);
            graphics.drawCenteredString(font, formatDelay(draftDelayTicks), PANEL_W / 2, 137, 0xFFFFFFFF);
            graphics.drawCenteredString(font, "Per Type/Wave: " + draftMobsPerWave, PANEL_W / 2, 175, 0xFFFFFFFF);
        } else if (currentStep == Step.HABITAT) {
            graphics.drawCenteredString(font, "Select Habitats to Include", PANEL_W / 2, 44, 0xFFE8EEF8);
        } else if (currentStep == Step.CHECKLIST) {
            if (filteredList.isEmpty()) {
                graphics.drawCenteredString(font, "No matching mobs in this dimension.", PANEL_W / 2, 105, 0xFFBBBBBB);
            }
            graphics.drawString(font, draftSelectedMobs.size() + " selected", 214, 10, 0xFFB8C4D8, false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        // Draw each mob's icon/picture right beside its name in the checklist rows
        if (currentStep == Step.CHECKLIST) {
            int listTop = topPos + 58;
            for (int row = 0; row < VISIBLE_ROWS; row++) {
                int idx = scrollOffset + row;
                if (idx >= filteredList.size()) break;
                SpawnerMenu.ClientMobEntry entry = filteredList.get(idx);
                int iconX = leftPos + 14;
                int iconY = listTop + row * LIST_ROW_H;
                ItemStack icon = getMobIcon(entry.id());
                if (!icon.isEmpty()) {
                    graphics.renderItem(icon, iconX, iconY);
                } else {
                    // Colored badge fallback when a mob has no registered spawn egg
                    int badgeColor = switch (entry.habitat()) {
                        case LAND -> 0xFF4CAF50;
                        case WATER -> 0xFF2196F3;
                        case AIR -> 0xFFFFC107;
                    };
                    graphics.fill(iconX + 2, iconY + 2, iconX + 14, iconY + 14, badgeColor);
                    String initial = entry.id().getPath().isEmpty() ? "?" : entry.id().getPath().substring(0, 1).toUpperCase(Locale.ROOT);
                    graphics.drawCenteredString(font, initial, iconX + 8, iconY + 4, 0xFF101010);
                }
            }
        }

        renderTooltip(graphics, mouseX, mouseY);
    }
}
