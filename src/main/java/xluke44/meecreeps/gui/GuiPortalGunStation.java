package xluke44.meecreeps.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.input.Mouse;
import xluke44.meecreeps.blocks.ContainerPortalGunStation;
import xluke44.meecreeps.blocks.PortalGunStationTileEntity;
import xluke44.meecreeps.blocks.PortalGunStationTileEntity.SavedDestination;
import xluke44.meecreeps.network.MeeCreepsMessages;
import xluke44.meecreeps.network.PacketPortalGunStationCommand;
import xluke44.meecreeps.teleport.TeleportDestination;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

public class GuiPortalGunStation extends GuiContainer {
    private static final int GUI_WIDTH = 620;
    private static final int GUI_HEIGHT = 348;
    private static final int DEST_LIST_X = 210;
    private static final int DEST_LIST_Y = 73;
    private static final int DEST_LIST_WIDTH = 190;
    private static final int DEST_ROW_HEIGHT = 18;
    private static final int DEST_VISIBLE_ROWS = 6;
    private static final int CLEAR_SEARCH_BUTTON = 1000;
    private static final Map<EntityPlayer, Map<StationSearchKey, DestinationSearchState>> DESTINATION_SEARCH_STATES =
            new WeakHashMap<>();

    private final PortalGunStationTileEntity station;
    private final BlockPos stationPos;
    private final DestinationSearchState searchState;
    private final List<DestinationRow> destinationRows = new ArrayList<>();
    private int destinationScroll;
    private int hoveredDestination = -1;

    private GuiTextField xField, yField, zField, dimensionField;
    private GuiTextField gunNameField, frequencyField;
    private GuiTextField durationField, intervalField, searchField;
    private CrispGuiButton clearSearchButton;
    private String lastSavedCoordinateInput = "";
    private String lastSentGunName = "";
    private String lastSentFrequency = "";
    private String lastSentDuration = "";
    private String lastSentInterval = "";
    private boolean draggingDestinationScrollbar;

    private float guiRenderScale = 1.0F;

    public GuiPortalGunStation(InventoryPlayer playerInventory, PortalGunStationTileEntity station) {
        super(new ContainerPortalGunStation(playerInventory, station));
        this.station = station;
        this.stationPos = station.getPos();
        this.searchState = getDestinationSearchState(playerInventory.player, station);
        this.destinationScroll = searchState.scroll;
        this.xSize = GUI_WIDTH;
        this.ySize = GUI_HEIGHT;
        rebuildDestinationRows();
    }

    @Override public void initGui() {

        guiRenderScale = calculateGuiRenderScale();
        super.initGui();
        xField = numberField(10, guiLeft + 45, guiTop + 60, 146, 17,
                station.hasCustomTargetInput() ? Integer.toString(station.getCustomX()) : "");
        yField = numberField(11, guiLeft + 45, guiTop + 81, 146, 17,
                station.hasCustomTargetInput() ? Integer.toString(station.getCustomY()) : "");
        zField = numberField(12, guiLeft + 45, guiTop + 102, 146, 17,
                station.hasCustomTargetInput() ? Integer.toString(station.getCustomZ()) : "");
        dimensionField = numberField(13, guiLeft + 45, guiTop + 123, 101, 17,
                Integer.toString(station.getCustomDimension()));
        frequencyField = numberField(17, guiLeft + 45, guiTop + 148, 146, 17,
                Integer.toString(station.getFrequency()));
        frequencyField.setMaxStringLength(11);
        gunNameField = new GuiTextField(16, fontRenderer, guiLeft + 455, guiTop + 51, 149, 17);
        gunNameField.setMaxStringLength(30);
        gunNameField.setText(station.getInstalledGunDisplayName());
        gunNameField.setEnableBackgroundDrawing(true);
        gunNameField.setCanLoseFocus(true);
        applyBlueFieldTheme(gunNameField);
        durationField = numberField(14, guiLeft + 485, guiTop + 113, 120, 18, station.getDurationText());
        intervalField = numberField(15, guiLeft + 485, guiTop + 135, 120, 18, station.getIntervalText());
        searchField = new GuiTextField(18, fontRenderer, guiLeft + 212, guiTop + 51, 166, 17);
        searchField.setMaxStringLength(64);
        searchField.setText(searchState.searchText);
        searchField.setEnableBackgroundDrawing(true);
        searchField.setCanLoseFocus(true);
        applyBlueFieldTheme(searchField);
        clearSearchButton = new CrispGuiButton(CLEAR_SEARCH_BUTTON, searchField.x + searchField.width,
                searchField.y - 1, 20, searchField.height + 2, "X", guiRenderScale);
        clearSearchButton.enabled = !searchField.getText().isEmpty();
        buttonList.add(clearSearchButton);
        lastSavedCoordinateInput = coordinateInput();
        lastSentGunName = gunNameField.getText();
        lastSentFrequency = frequencyField.getText();
        lastSentDuration = durationField.getText();
        lastSentInterval = intervalField.getText();

        buttonList.add(new CrispGuiButton(PacketPortalGunStationCommand.TOGGLE_MODE,
                guiLeft + 414, guiTop + 72, 190, 18, modeLabel(), guiRenderScale));
        buttonList.add(new CrispGuiButton(PacketPortalGunStationCommand.TOGGLE_AIR,
                guiLeft + 414, guiTop + 93, 92, 18, airLabel(), guiRenderScale));
        buttonList.add(new CrispGuiButton(PacketPortalGunStationCommand.TOGGLE_AUTO_CLOSE,
                guiLeft + 511, guiTop + 93, 93, 18, autoCloseLabel(), guiRenderScale));
        buttonList.add(new CrispGuiButton(PacketPortalGunStationCommand.CLOSE_ALL,
                guiLeft + 414, guiTop + 197, 190, 18,
                guiRenderScale < 0.92F ? "CLOSE ALL" : "CLOSE ALL PORTALS", guiRenderScale));
        buttonList.add(new CrispGuiButton(PacketPortalGunStationCommand.EJECT,
                guiLeft + 414, guiTop + 217, 190, 18,
                guiRenderScale < 0.92F ? "EJECT GUN" : "EJECT PORTAL GUN", guiRenderScale));
        buttonList.add(new CrispGuiButton(PacketPortalGunStationCommand.OPEN_PORTAL,
                guiLeft + 228, guiTop + 230, 164, 22, portalButtonLabel(), guiRenderScale));
    }

    private GuiTextField numberField(int id, int x, int y, int width, int height, String value) {
        GuiTextField field = new GuiTextField(id, fontRenderer, x, y, width, height);
        field.setMaxStringLength(24);
        field.setText(value);
        field.setEnableBackgroundDrawing(true);
        field.setCanLoseFocus(true);
        applyBlueFieldTheme(field);
        return field;
    }

    private void applyBlueFieldTheme(GuiTextField field) {
        field.setTextColor(0xC8F4FF);
        field.setDisabledTextColour(0x63899A);
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (button.id == CLEAR_SEARCH_BUTTON) {
            clearDestinationSearch();
            return;
        }
        switch (button.id) {
            case PacketPortalGunStationCommand.TOGGLE_MODE:
            case PacketPortalGunStationCommand.TOGGLE_AIR:
            case PacketPortalGunStationCommand.TOGGLE_AUTO_CLOSE:
            case PacketPortalGunStationCommand.CLOSE_ALL:
            case PacketPortalGunStationCommand.EJECT:
            case PacketPortalGunStationCommand.OPEN_PORTAL:
                send(button.id, 0, 0, 0, 0, "");
                break;
            default:
                break;
        }
    }

    private void clearDestinationSearch() {
        if (searchField == null) return;
        searchField.setText("");
        searchField.setCursorPosition(0);
        searchState.searchText = "";
        destinationScroll = 0;
        rebuildDestinationRows();
        if (clearSearchButton != null) clearSearchButton.enabled = false;
    }

    private int parseInt(String value) {
        try { return Integer.parseInt(value.trim()); }
        catch (Exception e) { return Integer.MIN_VALUE; }
    }

    private String coordinateInput() {
        return xField.getText() + "|" + yField.getText() + "|" + zField.getText() + "|" + dimensionField.getText();
    }

    private void commitCoordinateFields() {
        if (xField == null || yField == null || zField == null || dimensionField == null) return;
        String input = coordinateInput();
        if (input.equals(lastSavedCoordinateInput)) return;
        lastSavedCoordinateInput = input;
        send(PacketPortalGunStationCommand.SAVE_CUSTOM_INPUTS, parseInt(xField.getText()), parseInt(yField.getText()),
                parseInt(zField.getText()), parseInt(dimensionField.getText()), "");
    }

    private void commitGunNameField() {
        if (gunNameField == null) return;
        String value = gunNameField.getText();
        if (value.equals(lastSentGunName)) return;
        lastSentGunName = value;
        send(PacketPortalGunStationCommand.SET_GUN_NAME, 0, 0, 0, 0, value);
    }

    private void commitFrequencyField() {
        if (frequencyField == null) return;
        String value = frequencyField.getText().trim();
        if (!isCompleteInt(value)) {
            frequencyField.setText(lastSentFrequency);
            return;
        }
        String normalized = Integer.toString(Integer.parseInt(value));
        frequencyField.setText(normalized);
        if (normalized.equals(lastSentFrequency)) return;
        lastSentFrequency = normalized;
        send(PacketPortalGunStationCommand.SET_FREQUENCY, 0, 0, 0, 0, normalized);
    }

    private boolean isCompleteInt(String value) {
        if (value == null || value.isEmpty() || "+".equals(value) || "-".equals(value)) return false;
        try {
            Integer.parseInt(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private void commitDurationField() {
        if (durationField == null) return;
        String value = durationField.getText().trim();
        if (value.equals(lastSentDuration)) return;
        lastSentDuration = value;
        send(PacketPortalGunStationCommand.SET_DURATION, 0, 0, 0, 0, value);
    }

    private void commitIntervalField() {
        if (intervalField == null) return;
        String value = intervalField.getText().trim();
        if (value.equals(lastSentInterval)) return;
        lastSentInterval = value;
        send(PacketPortalGunStationCommand.SET_INTERVAL, 0, 0, 0, 0, value);
    }

    private void commitFieldsThatLostFocus(boolean coordsWereFocused, boolean nameWasFocused,
                                           boolean frequencyWasFocused, boolean durationWasFocused,
                                           boolean intervalWasFocused) {
        if (coordsWereFocused && !anyCoordinateFieldFocused()) commitCoordinateFields();
        if (nameWasFocused && !gunNameField.isFocused()) commitGunNameField();
        if (frequencyWasFocused && !frequencyField.isFocused()) commitFrequencyField();
        if (durationWasFocused && !durationField.isFocused()) commitDurationField();
        if (intervalWasFocused && !intervalField.isFocused()) commitIntervalField();
    }

    private boolean anyCoordinateFieldFocused() {
        return xField.isFocused() || yField.isFocused() || zField.isFocused() || dimensionField.isFocused();
    }

    private void send(int action, int a, int b, int c, int d, String text) {
        if (MeeCreepsMessages.INSTANCE != null) {
            MeeCreepsMessages.INSTANCE.sendToServer(new PacketPortalGunStationCommand(stationPos, action, a, b, c, d, text));
        }
    }

    @Override protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {

        GlStateManager.pushMatrix();
        GlStateManager.translate(guiLeft, guiTop, 0.0F);
        try {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            drawRect(0, 0, xSize, ySize, 0xEE07131D);
            drawRect(4, 4, xSize - 4, 31, 0xFF102C3B);
            panel(8, 34, 194, 156);
            panel(206, 34, 198, 156);
            panel(408, 34, 204, 156);
            panel(8, 194, 604, 60);
            panel(219, 265, 182, 77);

            drawSlotFrame(ContainerPortalGunStation.REFILL_SLOT_X, ContainerPortalGunStation.REFILL_SLOT_Y);
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 9; col++) {
                    drawSlotFrame(ContainerPortalGunStation.PLAYER_INVENTORY_X
                                    + col * ContainerPortalGunStation.SLOT_SPACING,
                            ContainerPortalGunStation.PLAYER_INVENTORY_Y
                                    + row * ContainerPortalGunStation.SLOT_SPACING);
                }
            }
            for (int col = 0; col < 9; col++) {
                drawSlotFrame(ContainerPortalGunStation.PLAYER_INVENTORY_X
                        + col * ContainerPortalGunStation.SLOT_SPACING,
                        ContainerPortalGunStation.PLAYER_HOTBAR_Y);
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void drawSlotFrame(int slotX, int slotY) {
        int x = slotX - 1;
        int y = slotY - 1;
        drawRect(x, y, x + 18, y + 18, 0xFF07131D);
        drawRect(x, y, x + 18, y + 1, 0xFF527181);
        drawRect(x, y, x + 1, y + 18, 0xFF527181);
        drawRect(x + 17, y + 1, x + 18, y + 18, 0xFF183746);
        drawRect(x + 1, y + 17, x + 17, y + 18, 0xFF183746);
    }

    private void panel(int x, int y, int width, int height) {
        drawRect(x, y, x + width, y + height, 0xFF102735);
        drawRect(x, y, x + width, y + 1, 0xFF29718A);
        drawRect(x, y, x + 1, y + height, 0xFF29718A);
        drawRect(x + width - 1, y, x + width, y + height, 0xFF174457);
        drawRect(x, y + height - 1, x + width, y + height, 0xFF174457);
    }

    @Override protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        drawCrispCenteredString("PORTAL GUN STATION", xSize / 2, 6, 0x70DFFF);
        String type = station.getTransportType().getName().toUpperCase(java.util.Locale.ROOT);
        drawCrispCenteredString(type + "  |  CHARGE " + station.getCharge() + " / " + station.getMaximumCharge(),
                xSize / 2, 19, 0xD5F5FF);

        heading(guiRenderScale < 0.70F ? "COORDINATES" : "COORDINATE TARGET", 15, 37);
        heading(guiRenderScale < 0.70F ? "SAVED DESTS" : "SAVED DESTINATIONS", 212, 37);
        heading("SETTINGS", 414, 37);

        drawCrispString("X", 17, 64, 0x9CC8D8);
        drawCrispString("Y", 17, 85, 0x9CC8D8);
        drawCrispString("Z", 17, 106, 0x9CC8D8);
        drawCrispString("DIM", 11, 127, 0x9CC8D8);
        drawCrispString("FREQ", 11, 152, 0x9CC8D8);

        drawCrispString("NAME", 414, 55, 0x9CC8D8);
        drawCrispString("DURATION", 414, 119, 0x9CC8D8);
        drawCrispString("INTERVAL", 414, 141, 0x9CC8D8);
        drawCrispString("REFILL ITEM:", 414, 174, 0x9CC8D8);

        final int refillMaterialX = 484;
        final int refillMaterialWidth = Math.max(1,
                ContainerPortalGunStation.REFILL_SLOT_X - refillMaterialX - 7);
        drawCrispString(trimWithEllipsis(station.getRefillMaterialDescription(), refillMaterialWidth),
                refillMaterialX, 174, 0xE2F8FF);

        if (searchField.getText().isEmpty() && !searchField.isFocused()) {
            drawCrispString("SEARCH DESTINATIONS", 216, 55, 0x63899A);
        }
        drawCrispString("INFORMATION / NOTIFICATIONS", 16, 197, 0x70DFFF);
        List<String> infoLines = fontRenderer.listFormattedStringToWidth(
                sharedInformation(), Math.max(1, Math.round(390 * guiRenderScale)));
        int infoY = 208;
        int lines = Math.min(2, infoLines.size());
        for (int i = 0; i < lines; i++) {
            drawCrispString(infoLines.get(i), 16, infoY + i * 9,
                    station.getVisibleWarning().isEmpty() ? 0xE6F7FF : 0xFFFF7777);
        }

        drawCrispString(guiRenderScale < 0.70F ? "INV." : "INVENTORY",
                229, 254, 0x9CC8D8);
        drawDestinationRows();
        drawDestinationScrollbar();
    }

    private void heading(String text, int x, int y) {
        drawCrispString(text, x, y, 0x70DFFF);
    }

    private void drawDestinationRows() {
        if (destinationRows.isEmpty()) {
            String message = getDestinationSearchText().trim().isEmpty()
                    ? "NO SAVED DESTINATIONS" : "NO MATCHES";
            drawCrispString(message, DEST_LIST_X + 7, DEST_LIST_Y + 4, 0x63899A);
            return;
        }
        for (int i = 0; i < DEST_VISIBLE_ROWS; i++) {
            int index = destinationScroll + i;
            if (index >= destinationRows.size()) break;
            DestinationRow row = destinationRows.get(index);
            int y = DEST_LIST_Y + i * DEST_ROW_HEIGHT;
            if (row.destination.encodedIndex == station.getSelectedSavedDestination()
                    && station.getTargetSource() == 0) {
                drawRect(DEST_LIST_X + 2, y, DEST_LIST_X + DEST_LIST_WIDTH - 12, y + DEST_ROW_HEIGHT - 1, 0xFF1E5368);
            }
            drawCrispString(trim(row.destination.destination.getName(),
                    Math.max(1, Math.round(164 * guiRenderScale))), DEST_LIST_X + 7, y + 4, 0xE3F8FF);
        }
    }

    private void drawDestinationScrollbar() {
        int trackX = DEST_LIST_X + DEST_LIST_WIDTH - 9;
        int trackY = DEST_LIST_Y;
        int trackHeight = DEST_VISIBLE_ROWS * DEST_ROW_HEIGHT;
        int trackBottom = trackY + trackHeight;
        drawRect(trackX, trackY, trackX + 7, trackBottom, 0xFF061018);
        drawRect(trackX, trackY, trackX + 1, trackBottom, 0xFF416577);
        drawRect(trackX + 6, trackY, trackX + 7, trackBottom, 0xFF416577);

        int maxScroll = getMaximumDestinationScroll();
        int thumbHeight = destinationRows.isEmpty() ? trackHeight
                : Math.max(18, trackHeight * DEST_VISIBLE_ROWS / Math.max(DEST_VISIBLE_ROWS, destinationRows.size()));
        thumbHeight = Math.min(trackHeight, thumbHeight);
        int thumbTravel = trackHeight - thumbHeight;
        int thumbY = trackY + (maxScroll == 0 ? 0 : thumbTravel * destinationScroll / maxScroll);
        drawRect(trackX + 1, thumbY, trackX + 6, thumbY + thumbHeight, 0xFF55BBD3);
        drawRect(trackX + 2, thumbY + 1, trackX + 5, thumbY + thumbHeight - 1, 0xFF9CEBFA);
    }

    private int getMaximumDestinationScroll() {
        return Math.max(0, destinationRows.size() - DEST_VISIBLE_ROWS);
    }

    private void setDestinationScrollFromMouse(int mouseY) {
        int trackY = guiTop + DEST_LIST_Y;
        int trackHeight = DEST_VISIBLE_ROWS * DEST_ROW_HEIGHT;
        int thumbHeight = destinationRows.isEmpty() ? trackHeight
                : Math.max(18, trackHeight * DEST_VISIBLE_ROWS / Math.max(DEST_VISIBLE_ROWS, destinationRows.size()));
        thumbHeight = Math.min(trackHeight, thumbHeight);
        int thumbTravel = trackHeight - thumbHeight;
        int maxScroll = getMaximumDestinationScroll();
        if (maxScroll <= 0 || thumbTravel <= 0) {
            destinationScroll = 0;
            return;
        }
        int relative = Math.max(0, Math.min(thumbTravel, mouseY - trackY - thumbHeight / 2));
        destinationScroll = relative * maxScroll / thumbTravel;
    }

    private String sharedInformation() {
        String warning = station.getVisibleWarning();
        if (!warning.isEmpty()) return warning;
        if (hoveredDestination >= 0 && hoveredDestination < destinationRows.size()) {
            DestinationRow row = destinationRows.get(hoveredDestination);
            return PortalGunStationTileEntity.describeDestination(row.destination.destination);
        }
        if (station.getTargetSource() == 0) {
            TeleportDestination selected = station.getSavedDestination(station.getSelectedSavedDestination());
            if (selected != null) return PortalGunStationTileEntity.describeDestination(selected);
        }
        if (station.getTargetSource() == 1 && station.isCustomTargetValid()) {
            return PortalGunStationTileEntity.describeDestination(station.getActiveTarget());
        }
        return "SELECT A SAVED DESTINATION OR CONFIGURE COORDINATES";
    }

    private String trim(String value, int width) {
        if (value == null) return "";
        return fontRenderer.trimStringToWidth(value, width);
    }

    private String trimWithEllipsis(String value, int width) {
        if (value == null) return "";
        if (fontRenderer.getStringWidth(value) <= width) return value;
        String ellipsis = "...";
        int textWidth = Math.max(0, width - fontRenderer.getStringWidth(ellipsis));
        return fontRenderer.trimStringToWidth(value, textWidth) + ellipsis;
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int canvasMouseX = toCanvasMouseX(mouseX);
        int canvasMouseY = toCanvasMouseY(mouseY);
        updateHover(canvasMouseX, canvasMouseY);
        updateButtonLabels();

        super.drawDefaultBackground();
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(width / 2.0F, height / 2.0F, 0.0F);
            GlStateManager.scale(guiRenderScale, guiRenderScale, 1.0F);
            GlStateManager.translate(-width / 2.0F, -height / 2.0F, 0.0F);

            super.drawScreen(canvasMouseX, canvasMouseY, partialTicks);
            drawScaledTextFieldBackground(xField);
            drawScaledTextFieldBackground(yField);
            drawScaledTextFieldBackground(zField);
            drawScaledTextFieldBackground(dimensionField);
            drawScaledTextFieldBackground(durationField);
            drawScaledTextFieldBackground(intervalField);
            drawScaledTextFieldBackground(gunNameField);
            drawScaledTextFieldBackground(frequencyField);
            drawScaledTextFieldBackground(searchField);
        } finally {
            GlStateManager.popMatrix();
        }

        drawNativeTextField(xField);
        drawNativeTextField(yField);
        drawNativeTextField(zField);
        drawNativeTextField(dimensionField);
        drawNativeTextField(durationField);
        drawNativeTextField(intervalField);
        drawNativeTextField(gunNameField);
        drawNativeTextField(frequencyField);
        drawNativeTextField(searchField);

        renderHoveredToolTip(mouseX, mouseY);
    }

    private void drawCrispString(String text, int x, int y, int color) {
        if (guiRenderScale >= 0.9999F) {
            drawString(fontRenderer, text, x, y, color);
            return;
        }
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, 0.0F);
            GlStateManager.scale(1.0F / guiRenderScale, 1.0F / guiRenderScale, 1.0F);
            GlStateManager.translate(-x, -y, 0.0F);
            drawString(fontRenderer, text, x, y, color);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void drawCrispCenteredString(String text, int x, int y, int color) {
        if (guiRenderScale >= 0.9999F) {
            drawCenteredString(fontRenderer, text, x, y, color);
            return;
        }
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, 0.0F);
            GlStateManager.scale(1.0F / guiRenderScale, 1.0F / guiRenderScale, 1.0F);
            GlStateManager.translate(-x, -y, 0.0F);
            drawCenteredString(fontRenderer, text, x, y, color);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void drawScaledTextFieldBackground(GuiTextField field) {
        if (field == null || !field.getVisible() || !field.getEnableBackgroundDrawing()) return;

        boolean focused = field.isFocused();
        int edge = focused ? 0xFF69E7FF : 0xFF286F8D;
        int surface = focused ? 0xFF09283B : 0xFF071D2B;
        int topGlow = focused ? 0xFF48BBD9 : 0xFF17465D;
        int lowerEdge = focused ? 0xFF1B7899 : 0xFF12394D;

        int rightEdge = field == searchField ? field.x + field.width : field.x + field.width + 1;
        drawRect(field.x - 1, field.y - 1, rightEdge, field.y + field.height + 1, edge);
        drawRect(field.x, field.y, field.x + field.width, field.y + field.height, surface);
        if (field.width > 4 && field.height > 4) {
            drawRect(field.x + 1, field.y + 1, field.x + field.width - 1,
                    field.y + 2, topGlow);
            drawRect(field.x + 1, field.y + field.height - 2,
                    field.x + field.width - 1, field.y + field.height - 1, lowerEdge);
            drawRect(field.x + 1, field.y + 2, field.x + 2,
                    field.y + field.height - 2, topGlow);
        }
    }

    private void drawNativeTextField(GuiTextField field) {
        if (field == null || !field.getVisible()) return;
        int oldX = field.x;
        int oldY = field.y;
        int oldWidth = field.width;
        int oldHeight = field.height;
        boolean oldBackground = field.getEnableBackgroundDrawing();
        int displayHeight = Math.max(8, Math.round(oldHeight * guiRenderScale));
        try {

            field.setEnableBackgroundDrawing(false);
            field.x = toScreenX(oldX + 4);
            field.y = toScreenY(oldY) + Math.max(0, (displayHeight - 8) / 2);
            field.width = Math.max(1, Math.round((oldWidth - 8) * guiRenderScale));
            field.height = displayHeight;
            field.drawTextBox();
        } finally {
            field.x = oldX;
            field.y = oldY;
            field.width = oldWidth;
            field.height = oldHeight;
            field.setEnableBackgroundDrawing(oldBackground);
        }
    }

    private int toScreenX(int canvasX) {
        return Math.round(width / 2.0F + (canvasX - width / 2.0F) * guiRenderScale);
    }

    private int toScreenY(int canvasY) {
        return Math.round(height / 2.0F + (canvasY - height / 2.0F) * guiRenderScale);
    }

    private static final class CrispGuiButton extends GuiButton {
        private final float renderScale;
        private boolean searchFieldFocused;

        private CrispGuiButton(int buttonId, int x, int y, int width, int height,
                               String text, float renderScale) {
            super(buttonId, x, y, width, height, text);
            this.renderScale = renderScale;
        }

        @Override public void drawButton(Minecraft minecraft, int mouseX, int mouseY, float partialTicks) {
            if (!visible) return;
            FontRenderer renderer = minecraft.fontRenderer;
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            hovered = mouseX >= x && mouseY >= y
                    && mouseX < x + width && mouseY < y + height;
            mouseDragged(minecraft, mouseX, mouseY);
            if (id == CLEAR_SEARCH_BUTTON) {
                drawIntegratedSearchClearButton(renderer);
                return;
            }

            int border = !enabled ? 0xFF294A5B
                    : (hovered ? 0xFF75E9FF : 0xFF2386A8);
            int face = !enabled ? 0xFF102431
                    : (hovered ? 0xFF124B68 : 0xFF0A2B40);
            int top = !enabled ? 0xFF35586A
                    : (hovered ? 0xFFB0F6FF : 0xFF43B8D7);
            int bottom = !enabled ? 0xFF0A1922
                    : (hovered ? 0xFF0A344A : 0xFF061A28);

            drawRect(x, y, x + width, y + height, border);
            drawRect(x + 1, y + 1, x + width - 1, y + height - 1, face);
            if (width > 8 && height > 6) {
                drawRect(x + 2, y + 2, x + width - 2, y + 3, top);
                drawRect(x + 2, y + height - 3, x + width - 2,
                        y + height - 2, bottom);
                drawRect(x + 2, y + 3, x + 3, y + height - 3, top);
                drawRect(x + width - 3, y + 3, x + width - 2,
                        y + height - 3, bottom);
            }

            int color = !enabled ? 0xFF7893A0
                    : (hovered ? 0xFFE5FCFF : 0xFFBDEEFF);
            if (packedFGColour != 0) color = packedFGColour;
            int textX = x + width / 2;
            int textY = y + (height - 8) / 2;
            if (renderScale < 0.9999F) {
                GlStateManager.pushMatrix();
                try {
                    GlStateManager.translate(textX, textY, 0.0F);
                    GlStateManager.scale(1.0F / renderScale, 1.0F / renderScale, 1.0F);
                    GlStateManager.translate(-textX, -textY, 0.0F);
                    drawCenteredString(renderer, displayString, textX, textY, color);
                } finally {
                    GlStateManager.popMatrix();
                }
            } else {
                drawCenteredString(renderer, displayString, textX, textY, color);
            }
        }

        private void drawIntegratedSearchClearButton(FontRenderer renderer) {
            boolean highlighted = enabled && hovered;
            int border = highlighted ? 0xFF75E9FF
                    : (searchFieldFocused ? 0xFF69E7FF : 0xFF286F8D);
            int face = highlighted ? 0xFF124B68
                    : (searchFieldFocused ? 0xFF09283B : 0xFF071D2B);
            int topGlow = highlighted ? 0xFFB0F6FF
                    : (searchFieldFocused ? 0xFF48BBD9 : 0xFF17465D);
            int lowerEdge = highlighted ? 0xFF0A344A
                    : (searchFieldFocused ? 0xFF1B7899 : 0xFF12394D);

            drawRect(x + 1, y + 1, x + width - 1, y + height - 1, face);
            drawRect(x + 1, y, x + width, y + 1, border);
            drawRect(x + 1, y + 2, x + width - 1, y + 3, topGlow);
            drawRect(x + 1, y + height - 1, x + width, y + height, border);
            drawRect(x + 1, y + height - 2, x + width - 1, y + height - 1, lowerEdge);
            drawRect(x, y + 1, x + 1, y + height - 1, border);
            drawRect(x + width - 1, y + 1, x + width, y + height - 1, border);

            int color = !enabled ? 0xFF63899A
                    : (highlighted ? 0xFFE5FCFF : 0xFFC8F4FF);
            if (packedFGColour != 0) color = packedFGColour;
            int textX = x + width / 2;
            int textY = y + (height - 8) / 2;
            if (renderScale < 0.9999F) {
                GlStateManager.pushMatrix();
                try {
                    GlStateManager.translate(textX, textY, 0.0F);
                    GlStateManager.scale(1.0F / renderScale, 1.0F / renderScale, 1.0F);
                    GlStateManager.translate(-textX, -textY, 0.0F);
                    drawCenteredString(renderer, displayString, textX, textY, color);
                } finally {
                    GlStateManager.popMatrix();
                }
            } else {
                drawCenteredString(renderer, displayString, textX, textY, color);
            }
        }
    }

    @Override public void drawDefaultBackground() {

    }

    private float calculateGuiRenderScale() {
        float availableWidth = Math.max(1.0F, width - 8.0F);
        float availableHeight = Math.max(1.0F, height - 8.0F);
        return Math.min(1.0F, Math.min(availableWidth / GUI_WIDTH, availableHeight / GUI_HEIGHT));
    }

    private int toCanvasMouseX(int mouseX) {
        return Math.round((mouseX - width / 2.0F) / guiRenderScale + width / 2.0F);
    }

    private int toCanvasMouseY(int mouseY) {
        return Math.round((mouseY - height / 2.0F) / guiRenderScale + height / 2.0F);
    }

    private void updateButtonLabels() {
        if (clearSearchButton != null) {
            clearSearchButton.enabled = searchField != null && !searchField.getText().isEmpty();
            clearSearchButton.searchFieldFocused = searchField != null && searchField.isFocused();
        }
        for (GuiButton button : buttonList) {
            if (button.id == PacketPortalGunStationCommand.TOGGLE_MODE) button.displayString = modeLabel();
            else if (button.id == PacketPortalGunStationCommand.TOGGLE_AIR) button.displayString = airLabel();
            else if (button.id == PacketPortalGunStationCommand.TOGGLE_AUTO_CLOSE) button.displayString = autoCloseLabel();
            else if (button.id == PacketPortalGunStationCommand.OPEN_PORTAL) button.displayString = portalButtonLabel();
        }
    }

    private String modeLabel() {
        if (guiRenderScale < 0.92F) return station.isDualLinkedMode() ? "DUAL MODE" : "NORMAL MODE";
        return station.isDualLinkedMode() ? "MODE: DUAL LINKED" : "MODE: NORMAL";
    }
    private String airLabel() {
        return guiRenderScale < 0.92F ? "AIR " + (station.isAirPlacementEnabled() ? "ON" : "OFF")
                : "AIR: " + (station.isAirPlacementEnabled() ? "ON" : "OFF");
    }
    private String autoCloseLabel() {
        return guiRenderScale < 0.92F ? "AUTO " + (station.isPortalAutoCloseEnabled() ? "ON" : "OFF")
                : "AUTO CLOSE: " + (station.isPortalAutoCloseEnabled() ? "ON" : "OFF");
    }
    private String portalButtonLabel() { return station.isPortalSessionOpen() ? "CLOSE PORTAL" : "OPEN PORTAL"; }

    private static DestinationSearchState getDestinationSearchState(EntityPlayer player,
                                                                          PortalGunStationTileEntity station) {
        if (player == null) return new DestinationSearchState();
        int dimension = station.getWorld() == null || station.getWorld().provider == null
                ? 0 : station.getWorld().provider.getDimension();
        StationSearchKey key = new StationSearchKey(dimension, station.getPos());
        Map<StationSearchKey, DestinationSearchState> playerStates = DESTINATION_SEARCH_STATES.get(player);
        if (playerStates == null) {
            playerStates = new HashMap<>();
            DESTINATION_SEARCH_STATES.put(player, playerStates);
        }
        DestinationSearchState state = playerStates.get(key);
        if (state == null) {
            state = new DestinationSearchState();
            playerStates.put(key, state);
        }
        return state;
    }

    private String getDestinationSearchText() {
        return searchField == null ? searchState.searchText : searchField.getText();
    }

    private void rebuildDestinationRows() {
        destinationRows.clear();
        List<SavedDestination> destinations = station.getSavedDestinationsInDisplayOrder();
        String search = getDestinationSearchText();
        if (search == null || search.trim().isEmpty()) {
            for (SavedDestination destination : destinations) {
                destinationRows.add(new DestinationRow(destination));
            }
        } else {
            String normalizedSearch = search.trim().toLowerCase(Locale.ROOT);
            for (SavedDestination destination : destinations) {
                String name = destination.destination.getName();
                if (name != null && name.toLowerCase(Locale.ROOT).contains(normalizedSearch)) {
                    destinationRows.add(new DestinationRow(destination));
                }
            }
        }
        destinationScroll = Math.max(0, Math.min(destinationScroll, getMaximumDestinationScroll()));
        searchState.scroll = destinationScroll;
    }

    private void updateHover(int mouseX, int mouseY) {
        hoveredDestination = -1;
        if (mouseX < guiLeft + DEST_LIST_X || mouseX >= guiLeft + DEST_LIST_X + DEST_LIST_WIDTH - 10
                || mouseY < guiTop + DEST_LIST_Y
                || mouseY >= guiTop + DEST_LIST_Y + DEST_VISIBLE_ROWS * DEST_ROW_HEIGHT) return;
        int row = (mouseY - guiTop - DEST_LIST_Y) / DEST_ROW_HEIGHT;
        int index = destinationScroll + row;
        if (index >= 0 && index < destinationRows.size()) hoveredDestination = index;
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        mouseX = toCanvasMouseX(mouseX);
        mouseY = toCanvasMouseY(mouseY);
        boolean coordsWereFocused = anyCoordinateFieldFocused();
        boolean nameWasFocused = gunNameField.isFocused();
        boolean frequencyWasFocused = frequencyField.isFocused();
        boolean durationWasFocused = durationField.isFocused();
        boolean intervalWasFocused = intervalField.isFocused();

        xField.mouseClicked(mouseX, mouseY, mouseButton);
        yField.mouseClicked(mouseX, mouseY, mouseButton);
        zField.mouseClicked(mouseX, mouseY, mouseButton);
        dimensionField.mouseClicked(mouseX, mouseY, mouseButton);
        gunNameField.mouseClicked(mouseX, mouseY, mouseButton);
        frequencyField.mouseClicked(mouseX, mouseY, mouseButton);
        durationField.mouseClicked(mouseX, mouseY, mouseButton);
        intervalField.mouseClicked(mouseX, mouseY, mouseButton);
        searchField.mouseClicked(mouseX, mouseY, mouseButton);
        commitFieldsThatLostFocus(coordsWereFocused, nameWasFocused, frequencyWasFocused,
                durationWasFocused, intervalWasFocused);

        boolean overScrollbar = mouseX >= guiLeft + DEST_LIST_X + DEST_LIST_WIDTH - 10
                && mouseX < guiLeft + DEST_LIST_X + DEST_LIST_WIDTH
                && mouseY >= guiTop + DEST_LIST_Y
                && mouseY < guiTop + DEST_LIST_Y + DEST_VISIBLE_ROWS * DEST_ROW_HEIGHT;
        if (mouseButton == 0 && overScrollbar) {
            draggingDestinationScrollbar = true;
            setDestinationScrollFromMouse(mouseY);
            return;
        }

        updateHover(mouseX, mouseY);
        if (mouseButton == 0 && hoveredDestination >= 0) {
            DestinationRow row = destinationRows.get(hoveredDestination);
            send(PacketPortalGunStationCommand.SELECT_SAVED, row.destination.encodedIndex, 0, 0, 0, "");
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton,
                                             long timeSinceLastClick) {
        mouseX = toCanvasMouseX(mouseX);
        mouseY = toCanvasMouseY(mouseY);
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        if (draggingDestinationScrollbar && clickedMouseButton == 0) {
            setDestinationScrollFromMouse(mouseY);
        }
    }

    @Override protected void mouseReleased(int mouseX, int mouseY, int state) {
        mouseX = toCanvasMouseX(mouseX);
        mouseY = toCanvasMouseY(mouseY);
        super.mouseReleased(mouseX, mouseY, state);
        draggingDestinationScrollbar = false;
    }

    @Override protected void keyTyped(char typedChar, int keyCode) throws IOException {
        GuiTextField focused = focusedField();
        if (focused != null) {
            boolean coordsWereFocused = anyCoordinateFieldFocused();
            boolean nameWasFocused = gunNameField.isFocused();
            boolean frequencyWasFocused = frequencyField.isFocused();
            boolean durationWasFocused = durationField.isFocused();
            boolean intervalWasFocused = intervalField.isFocused();
            if (keyCode == 28) {
                focused.setFocused(false);
                commitFieldsThatLostFocus(coordsWereFocused, nameWasFocused, frequencyWasFocused,
                        durationWasFocused, intervalWasFocused);
                return;
            }

            if (keyCode == 1) {
                super.keyTyped(typedChar, keyCode);
                return;
            }

            String previousText = focused.getText();
            int previousCursor = focused.getCursorPosition();
            if (isAllowedInput(typedChar, focused) || isEditingKey(keyCode) || isClipboardShortcut(keyCode)) {
                focused.textboxKeyTyped(typedChar, keyCode);
            }
            if (!isValidFieldText(focused, focused.getText())) {
                focused.setText(previousText);
                focused.setCursorPosition(Math.min(previousCursor, previousText.length()));
            }

            if (focused == searchField) {
                String searchText = searchField.getText();
                if (!searchText.equals(searchState.searchText)) {
                    searchState.searchText = searchText;
                    destinationScroll = 0;
                    rebuildDestinationRows();
                }
            } else if (isCoordinateField(focused)) {
                commitCoordinateFields();
            }
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private boolean isEditingKey(int keyCode) {
        return keyCode == 14 || keyCode == 211 || keyCode == 203 || keyCode == 205
                || keyCode == 199 || keyCode == 207;
    }

    private boolean isClipboardShortcut(int keyCode) {
        return GuiScreen.isCtrlKeyDown()
                && (keyCode == 30 || keyCode == 45 || keyCode == 46 || keyCode == 47);
    }

    private boolean isCoordinateField(GuiTextField field) {
        return field == xField || field == yField || field == zField || field == dimensionField;
    }

    private boolean isAllowedInput(char value, GuiTextField field) {
        if (field == searchField) return value >= 32 && value != 127;
        if (field == gunNameField) {
            return (value >= 'A' && value <= 'Z') || (value >= 'a' && value <= 'z')
                    || (value >= '0' && value <= '9') || value == ' ' || value == '\'';
        }
        if (field == frequencyField) return (value >= '0' && value <= '9') || value == '-' || value == '+';
        if (isCoordinateField(field)) return (value >= '0' && value <= '9') || value == '-';
        if (value >= '0' && value <= '9') return true;
        if (value == '-' && field == intervalField) return true;
        return (value == 's' || value == 'S' || value == 'm' || value == 'M' || value == 'h' || value == 'H')
                && (field == durationField || field == intervalField);
    }

    private boolean isValidFieldText(GuiTextField field, String value) {
        if (field == searchField) return value.length() <= 64;
        if (field == gunNameField) return value.matches("[A-Za-z0-9' ]{0,30}");
        if (field == frequencyField) {
            if (value.isEmpty() || "+".equals(value) || "-".equals(value)) return true;
            return isCompleteInt(value);
        }
        if (isCoordinateField(field)) return value.matches("-?[0-9]*");
        if (field == durationField) return value.matches("[0-9sSmMhH]*");
        if (field == intervalField) return value.matches("-?[0-9sSmMhH]*");
        return true;
    }

    private GuiTextField focusedField() {
        GuiTextField[] fields = { xField, yField, zField, dimensionField, gunNameField,
                frequencyField, durationField, intervalField, searchField };
        for (GuiTextField field : fields) if (field != null && field.isFocused()) return field;
        return null;
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            int mouseX = toCanvasMouseX(Mouse.getEventX() * this.width / this.mc.displayWidth);
            int mouseY = toCanvasMouseY(this.height
                    - Mouse.getEventY() * this.height / this.mc.displayHeight - 1);
            boolean overList = mouseX >= guiLeft + DEST_LIST_X && mouseX < guiLeft + DEST_LIST_X + DEST_LIST_WIDTH
                    && mouseY >= guiTop + DEST_LIST_Y
                    && mouseY < guiTop + DEST_LIST_Y + DEST_VISIBLE_ROWS * DEST_ROW_HEIGHT;
            if (overList) {
                destinationScroll = Math.max(0, Math.min(getMaximumDestinationScroll(),
                        destinationScroll + (wheel < 0 ? 1 : -1)));
                searchState.scroll = destinationScroll;
            }
        }
    }

    @Override public void updateScreen() {
        super.updateScreen();
        rebuildDestinationRows();
        destinationScroll = Math.max(0, Math.min(destinationScroll, getMaximumDestinationScroll()));
        searchState.searchText = getDestinationSearchText();
        searchState.scroll = destinationScroll;
    }

    @Override public void onGuiClosed() {

        commitCoordinateFields();
        commitGunNameField();
        commitFrequencyField();
        commitDurationField();
        commitIntervalField();
        searchState.searchText = getDestinationSearchText();
        searchState.scroll = destinationScroll;
        super.onGuiClosed();
    }

    private static final class DestinationRow {
        private final SavedDestination destination;
        private DestinationRow(SavedDestination destination) { this.destination = destination; }
    }

    private static final class DestinationSearchState {
        private String searchText = "";
        private int scroll;
    }

    private static final class StationSearchKey {
        private final int dimension;
        private final long position;

        private StationSearchKey(int dimension, BlockPos position) {
            this.dimension = dimension;
            this.position = position.toLong();
        }

        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof StationSearchKey)) return false;
            StationSearchKey key = (StationSearchKey) other;
            return dimension == key.dimension && position == key.position;
        }

        @Override public int hashCode() {
            int result = dimension;
            result = 31 * result + (int) (position ^ (position >>> 32));
            return result;
        }
    }
}
