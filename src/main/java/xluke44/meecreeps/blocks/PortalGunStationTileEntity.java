package xluke44.meecreeps.blocks;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.block.state.IBlockState;
import net.minecraft.potion.PotionUtils;
import net.minecraft.init.PotionTypes;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.inventory.ItemStackHelper;
import xluke44.meecreeps.MeeCreeps;
import xluke44.meecreeps.config.ConfigSetup;
import xluke44.meecreeps.config.DimensionGroups;
import xluke44.meecreeps.items.CartridgeItem;
import xluke44.meecreeps.items.PortalGunItem;
import xluke44.meecreeps.entities.EntityStationProjectile;
import xluke44.meecreeps.items.TransportSolutionType;
import xluke44.meecreeps.teleport.TeleportDestination;
import xluke44.meecreeps.teleport.TeleportationTools;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PortalGunStationTileEntity extends TileEntity implements ITickable, ISidedInventory {
    private static final String TAG_STATION_ID = "stationIdentity";

    private static final String TAG_GUN = "installedPortalGun";
    private static final String TAG_REFILL = "refillMaterial";
    private static final String TAG_INVENTORY = "stationInventory";
    private static final String TAG_SELECTED = "selectedSavedDestination";
    private static final String TAG_TARGET_SOURCE = "targetSource";
    private static final String TAG_CUSTOM_VALID = "customTargetValid";
    private static final String TAG_CUSTOM_EDITED = "customTargetEdited";
    private static final String TAG_CUSTOM_X = "customX";
    private static final String TAG_CUSTOM_Y = "customY";
    private static final String TAG_CUSTOM_Z = "customZ";
    private static final String TAG_CUSTOM_DIM = "customDimension";
    private static final String TAG_FREQUENCY = "stationFrequency";
    private static final String TAG_DURATION = "durationTicks";
    private static final String TAG_INTERVAL = "intervalSeconds";
    private static final String TAG_NEXT_INTERVAL = "nextIntervalTick";
    private static final String TAG_INTERVAL_START = "intervalStartTick";
    private static final String TAG_REDSTONE_KNOWN = "redstoneStateKnown";
    private static final String TAG_REDSTONE = "lastRedstonePowered";
    private static final String TAG_FIRING = "firing";
    private static final String TAG_PHASE = "firingPhase";
    private static final String TAG_PROJECTILE_LAUNCHED = "firingProjectileLaunched";
    private static final String TAG_FIRING_START = "firingStartTick";
    private static final String TAG_FIRING_CONTROLLER = "firingCaller";
    private static final String TAG_FIRING_CONTROLLER_AIR = "firingCallerAir";
    private static final String TAG_FIRING_CONTROLLER_TARGET = "firingCallerTarget";
    private static final String TAG_DUAL_PENDING = "dualPending";
    private static final String TAG_DUAL_TARGET = "dualPendingTarget";
    private static final String TAG_ACTIVE = "activeSession";
    private static final String TAG_ACTIVE_CLOSING = "activeSessionClosing";
    private static final String TAG_ACTIVE_DIM = "activeSessionDimension";
    private static final String TAG_ACTIVE_POS = "activeSessionPosition";
    private static final String TAG_WARNING = "warning";
    private static final String TAG_WARNING_UNTIL = "warningUntil";

    private static final int TARGET_NONE = -1;
    private static final int TARGET_SAVED = 0;
    private static final int TARGET_CUSTOM = 1;

    private static final long FIRING_DURATION_TICKS = 120L;

    private UUID stationIdentity = UUID.randomUUID();
    private NonNullList<ItemStack> inventory = NonNullList.withSize(2, ItemStack.EMPTY);
    private boolean interfaceOpen;

    private int selectedSavedDestination = -1;
    private int targetSource = TARGET_NONE;
    private boolean customTargetValid;
    private boolean customTargetEdited;
    private int customX;
    private int customY;
    private int customZ;
    private int customDimension;
    private int frequency;

    private int durationTicks;
    private int intervalSeconds = -1;

    private long intervalStartTick = -1L;
    private long nextIntervalTick = -1L;
    private boolean redstoneStateKnown;
    private boolean lastRedstonePowered;

    private boolean firing;
    private int firingPhase;
    private long firingStartTick;
    private boolean firingProjectileLaunched;
    private boolean firingController;
    private boolean firingControllerAir;
    @Nullable private TeleportDestination firingControllerTarget;

    private boolean dualPending;
    @Nullable private TeleportDestination dualPendingTarget;
    private boolean activeSession;
    private boolean activeSessionClosing;
    private int activeSessionDimension;
    @Nullable private BlockPos activeSessionPosition;

    private String warning = "";
    private long warningUntil;
    private ForgeChunkManager.Ticket stationTicket;

    public PortalGunStationTileEntity() {
        resetStationConfiguration();
    }

    public UUID getStationIdentity() {
        if (stationIdentity == null) stationIdentity = UUID.randomUUID();
        return stationIdentity;
    }

    public boolean hasPortalGun() {
        return isAssembledPortalGun(inventory.get(0));
    }

    private static boolean isAssembledPortalGun(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof PortalGunItem;
    }

    public ItemStack getInstalledGun() {
        return inventory.get(0).isEmpty() ? ItemStack.EMPTY : inventory.get(0).copy();
    }

    public boolean insertPortalGun(ItemStack stack) {
        if (world == null || world.isRemote || !inventory.get(0).isEmpty() || !isAssembledPortalGun(stack)) return false;
        ItemStack stored = stack.copy();
        stored.setCount(1);
        inventory.set(0, stored);

        PortalGunItem.getGunId(inventory.get(0));
        resetStationConfiguration();
        int selected = PortalGunItem.getCurrentDestination(inventory.get(0));
        if (selected >= 0 && selected < 24 && getSavedDestination(selected) != null) {
            selectedSavedDestination = selected;
            targetSource = TARGET_SAVED;
        }
        ensureStationChunkTicket();
        updateRenderState();
        markStationChanged();
        return hasPortalGun() && inventory.get(0).getCount() == 1 && world.getTileEntity(pos) == this;
    }

    @Override public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    public ItemStack ejectPortalGun() {
        if (world == null || world.isRemote || !hasPortalGun()) return ItemStack.EMPTY;
        ItemStack ejected = inventory.get(0).copy();

        closeActiveSession();
        clearPendingDualEndpoint();
        inventory.set(0, ItemStack.EMPTY);
        interfaceOpen = false;
        firing = false;
        firingControllerTarget = null;
        resetStationConfiguration();
        releaseStationChunkTicket();
        updateRenderState();
        markStationChanged();
        return ejected;
    }

    public void dropEjectedGun() {
        ItemStack stack = ejectPortalGun();
        if (!stack.isEmpty() && world != null && !world.isRemote) dropStack(stack);
    }

    public void dropStoredItemsAndRelease() {
        if (world == null || world.isRemote) return;
        closeActiveSession();
        clearPendingDualEndpoint();

        for (ItemStack stack : inventory) if (!stack.isEmpty()) dropStack(stack.copy());
        inventory = NonNullList.withSize(2, ItemStack.EMPTY);
        releaseStationChunkTicket();
    }

    private void dropStack(ItemStack stack) {
        if (stack == null || stack.isEmpty() || world == null || world.isRemote) return;
        EntityItem entity = new EntityItem(world, pos.getX() + 0.5D, pos.getY() + 0.65D, pos.getZ() + 0.5D, stack);
        entity.setDefaultPickupDelay();
        world.spawnEntity(entity);
    }

    public void setInterfaceOpen(boolean open) {
        if (world != null && world.isRemote) return;
        interfaceOpen = open;
        updateRenderState();
        markStationChanged();
    }

    public boolean isInterfaceOpen() { return interfaceOpen; }
    public int getSelectedSavedDestination() { return selectedSavedDestination; }
    public int getTargetSource() { return targetSource; }
    public boolean isCustomTargetValid() { return customTargetValid; }
    public boolean hasCustomTargetInput() { return customTargetEdited; }
    public int getCustomX() { return customX; }
    public int getCustomY() { return customY; }
    public int getCustomZ() { return customZ; }
    public int getCustomDimension() { return customDimension; }
    public int getFrequency() { return frequency; }
    public String getInstalledGunDisplayName() {
        return hasPortalGun() ? inventory.get(0).getDisplayName() : "";
    }
    public int getDurationTicks() { ensureDurationInitialized(); return durationTicks; }
    public int getIntervalSeconds() { return intervalSeconds; }
    public boolean isFiring() { return firing; }
    public boolean isDualPending() { return dualPending; }
    public boolean hasActiveSession() { return activeSession && isActiveSessionStillPresent(); }

    public boolean isPortalSessionOpen() { return activeSession; }

    public boolean isDualLinkedMode() { return hasPortalGun() && PortalGunItem.isDualLinkedMode(inventory.get(0)); }
    public boolean isAirPlacementEnabled() { return hasPortalGun() && PortalGunItem.isAirPlacementEnabled(inventory.get(0)); }
    public boolean isPortalAutoCloseEnabled() { return hasPortalGun() && PortalGunItem.isAutoCloseEnabled(inventory.get(0)); }
    public TransportSolutionType getTransportType() {
        return hasPortalGun() ? PortalGunItem.getTransportSolutionType(inventory.get(0)) : TransportSolutionType.INTERDIMENSIONAL;
    }
    public int getCharge() { return hasPortalGun() ? PortalGunItem.getCharge(inventory.get(0)) : 0; }
    public int getMaximumCharge() { return CartridgeItem.getMaxCharge(getTransportType()); }

    public List<SavedDestination> getSavedDestinationsInDisplayOrder() {
        List<SavedDestination> result = new ArrayList<>();
        if (!hasPortalGun()) return result;
        int[] rings = new int[] { PortalGunItem.RING_CENTER, PortalGunItem.RING_LEFT, PortalGunItem.RING_RIGHT };
        for (int ring : rings) {
            List<TeleportDestination> destinations = PortalGunItem.getDestinations(inventory.get(0), ring);
            for (int slot = 0; slot < destinations.size(); slot++) {
                TeleportDestination destination = destinations.get(slot);
                if (destination != null) {
                    result.add(new SavedDestination(ring * PortalGunItem.SLOTS_PER_RING + slot, destination));
                }
            }
        }
        return result;
    }

    @Nullable public TeleportDestination getSavedDestination(int encodedIndex) {
        if (!hasPortalGun() || encodedIndex < 0 || encodedIndex >= 24) return null;
        int ring = encodedIndex / PortalGunItem.SLOTS_PER_RING;
        int slot = encodedIndex % PortalGunItem.SLOTS_PER_RING;
        List<TeleportDestination> list = PortalGunItem.getDestinations(inventory.get(0), ring);
        return slot < list.size() ? list.get(slot) : null;
    }

    public boolean selectSavedDestination(int encodedIndex) {
        if (!hasPortalGun() || getSavedDestination(encodedIndex) == null) {
            setWarning("SELECTED SAVED DESTINATION IS NOT AVAILABLE");
            return false;
        }

        PortalGunItem.setCurrentDestination(inventory.get(0), encodedIndex);
        selectedSavedDestination = encodedIndex;
        targetSource = TARGET_SAVED;
        clearWarning();
        markStationChanged();
        return true;
    }

    public boolean configureCustomTarget(int x, int y, int z, int dimension) {
        if (!hasPortalGun() || y < 1 || y > 254 || Math.abs((long) x) > 29999984L
                || Math.abs((long) z) > 29999984L || !DimensionGroupsCompat.isDimensionAvailable(dimension)) {
            setWarning("INVALID OR INCOMPLETE COORDINATES");
            markStationChanged();
            return false;
        }
        customX = x;
        customY = y;
        customZ = z;
        customDimension = dimension;
        customTargetEdited = true;
        customTargetValid = true;
        targetSource = TARGET_CUSTOM;
        clearWarning();
        markStationChanged();
        return true;
    }

    public void saveCustomTargetFields(int x, int y, int z, int dimension) {
        if (!hasPortalGun() || world == null || world.isRemote) return;
        boolean complete = x != Integer.MIN_VALUE && y != Integer.MIN_VALUE
                && z != Integer.MIN_VALUE && dimension != Integer.MIN_VALUE;

        if (x != Integer.MIN_VALUE) customX = x;
        if (y != Integer.MIN_VALUE) customY = y;
        if (z != Integer.MIN_VALUE) customZ = z;
        if (dimension != Integer.MIN_VALUE) customDimension = dimension;
        customTargetEdited = true;
        customTargetValid = complete && y >= 1 && y <= 254
                && Math.abs((long) x) <= 29999984L && Math.abs((long) z) <= 29999984L
                && DimensionGroupsCompat.isDimensionAvailable(dimension);
        targetSource = TARGET_CUSTOM;
        if (customTargetValid) clearWarning();
        else setWarning("INVALID OR INCOMPLETE COORDINATES");
        markStationChanged();
    }

    public boolean setInstalledGunName(String name) {
        if (world == null || world.isRemote || !hasPortalGun()) return false;
        String value = name == null ? "" : name;
        if (value.length() > 30 || !value.matches("[A-Za-z0-9' ]*")) {
            setWarning("INVALID PORTAL GUN NAME - USE ENGLISH LETTERS, NUMBERS, APOSTROPHES AND SPACES (30 MAX)");
            return false;
        }
        ItemStack gun = inventory.get(0);

        gun.setStackDisplayName(value);
        clearWarning();
        markStationChanged();
        return true;
    }

    public boolean setFrequencyFromText(String input) {
        if (world == null || world.isRemote || input == null) return false;
        try {
            if (input.length() > 11 || !input.matches("[+-]?[0-9]+")) {
                throw new NumberFormatException("Not a signed 32-bit integer");
            }
            frequency = Integer.parseInt(input);
            clearWarning();
            markStationChanged();
            return true;
        } catch (NumberFormatException e) {
            setWarning("INVALID FREQUENCY - ENTER A SIGNED 32-BIT INTEGER");
            return false;
        }
    }

    public void toggleMode() {
        if (!hasPortalGun()) return;
        PortalGunItem.toggleDualLinkedMode(inventory.get(0));
        markStationChanged();
    }

    public void toggleAirPlacement() {
        if (!hasPortalGun()) return;
        PortalGunItem.setAirPlacementEnabled(inventory.get(0), !PortalGunItem.isAirPlacementEnabled(inventory.get(0)));
        markStationChanged();
    }

    public void togglePortalAutoClose() {
        if (!hasPortalGun()) return;
        PortalGunItem.setAutoCloseEnabled(inventory.get(0), !PortalGunItem.isAutoCloseEnabled(inventory.get(0)));
        markStationChanged();
    }

    public boolean setDurationFromText(String input) {
        Integer seconds = parseTime(input, false);
        if (seconds == null || seconds <= 0 || seconds > 31536000) {
            setWarning("INVALID DURATION - USE 15s, 30m OR 1h");
            return false;
        }
        durationTicks = seconds * 20;
        clearWarning();
        markStationChanged();
        return true;
    }

    public boolean setIntervalFromText(String input) {
        Integer seconds = parseTime(input, true);
        if (seconds == null || seconds < -1 || seconds > 31536000) {
            setWarning("INVALID INTERVAL - USE -1, 45s, 30m OR 1h");
            return false;
        }
        intervalSeconds = seconds;
        if (seconds <= 0) {

            intervalStartTick = -1L;
            nextIntervalTick = -1L;
        } else if (activeSession || firing) {

            intervalStartTick = -1L;
            nextIntervalTick = -1L;
        } else if (intervalStartTick >= 0L) {

            updateIntervalDeadline();
        } else {

            nextIntervalTick = -1L;
        }
        clearWarning();
        markStationChanged();
        return true;
    }

    public static String formatTime(int ticks) {
        int seconds = Math.max(1, (ticks + 19) / 20);
        if (seconds % 3600 == 0) return (seconds / 3600) + "h";
        if (seconds % 60 == 0) return (seconds / 60) + "m";
        return seconds + "s";
    }

    public static String formatInterval(int seconds) {
        if (seconds < 0) return "-1";
        if (seconds % 3600 == 0) return (seconds / 3600) + "h";
        if (seconds % 60 == 0) return (seconds / 60) + "m";
        return seconds + "s";
    }

    @Nullable private static Integer parseTime(String value, boolean allowDisabled) {
        if (value == null) return null;
        String s = value.trim().toLowerCase(java.util.Locale.ROOT);
        if (allowDisabled && "-1".equals(s)) return -1;
        if (s.isEmpty()) return null;
        long multiplier = 1L;
        char suffix = s.charAt(s.length() - 1);
        if (suffix == 's' || suffix == 'm' || suffix == 'h') {
            s = s.substring(0, s.length() - 1).trim();
            multiplier = suffix == 's' ? 1L : suffix == 'm' ? 60L : 3600L;
        }
        try {
            long amount = Long.parseLong(s);
            long result = amount * multiplier;
            if (result > Integer.MAX_VALUE || result < Integer.MIN_VALUE) return null;
            return (int) result;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Nullable public TeleportDestination getActiveTarget() {
        if (!hasPortalGun()) return null;
        if (targetSource == TARGET_SAVED) return getSavedDestination(selectedSavedDestination);
        if (targetSource == TARGET_CUSTOM && customTargetValid) {

            return new TeleportDestination("CUSTOM", customDimension,
                    new BlockPos(customX, customY, customZ), EnumFacing.NORTH, true);
        }
        return null;
    }

    public boolean requestActivation(@Nullable TeleportDestination controllerTarget, boolean fromController, boolean controllerAir) {
        if (world == null || world.isRemote) return false;

        TeleportDestination activationTarget = fromController ? controllerTarget
                : hasPortalGun() && !PortalGunItem.isDualLinkedMode(inventory.get(0)) ? getActiveTarget() : null;
        String validationError = validateActivationRequest(activationTarget, fromController, controllerAir);
        if (validationError != null) {
            setWarning(validationError);
            return false;
        }
        if (!ensureActivationCharge()) return false;

        ensureDurationInitialized();
        firing = true;
        firingPhase = 0;
        firingProjectileLaunched = false;
        firingStartTick = world.getTotalWorldTime();
        firingController = fromController;
        firingControllerAir = controllerAir;
        firingControllerTarget = activationTarget;

        nextIntervalTick = -1L;
        intervalStartTick = -1L;
        clearWarning();
        updateRenderState();
        markStationChanged();
        return true;
    }

    @Nullable
    private String validateActivationRequest(@Nullable TeleportDestination activationTarget,
                                             boolean fromController, boolean controllerAir) {
        if (!hasPortalGun()) return "NO PORTAL GUN IS INSERTED";
        if (firing || activeSession) return "PORTAL GUN STATION IS BUSY";
        if (fromController && activationTarget == null) return "CONTROLLER TARGET IS INVALID";

        TransportSolutionType type = PortalGunItem.getTransportSolutionType(inventory.get(0));
        if (PortalGunItem.isDualLinkedMode(inventory.get(0))) {
            if (!fromController) return null;
            if (activationTarget == null || activationTarget.getDimension() == null
                    || activationTarget.getPos() == null || activationTarget.getSide() == null) {
                return "CONTROLLER TARGET IS INVALID";
            }
            if (!DimensionGroups.isDimensionAvailable(activationTarget.getDimension())) {
                return "DUAL LINKED CONTROLLER TARGET WORLD IS UNAVAILABLE";
            }
            World endpointWorld = TeleportationTools.resolveDestinationWorld(activationTarget.getDimension());
            if (endpointWorld == null || endpointWorld.isRemote) {
                return "DUAL LINKED CONTROLLER TARGET WORLD IS UNAVAILABLE";
            }
            if (endpointWorld.provider == null) return "DUAL LINKED ENDPOINT WORLD IS UNAVAILABLE";

            BlockPos endpointBlock = activationTarget.getPos();
            if (!controllerAir) {
                IBlockState targetState = endpointWorld.getBlockState(endpointBlock);
                if (targetState.getBlock() instanceof PortalSpawnerBlock) {
                    return "DUAL LINKED CONTROLLER TARGET CANNOT USE THIS PORTAL SPAWNER";
                }
                endpointBlock = endpointBlock.offset(activationTarget.getSide().getOpposite());
            }
            return TeleportationTools.isStationEndpointObstructed(endpointWorld, endpointBlock,
                    activationTarget.getSide(), controllerAir) ? "TARGET OBSTRUCTED" : null;
        }

        if (activationTarget == null) return fromController ? "CONTROLLER TARGET IS INVALID" : "NO VALID TARGET";
        return TeleportationTools.validateStationDestinationForActivation(world, activationTarget, type, true);
    }

    public boolean requestControllerActivation(EntityPlayer player, TeleportDestination destination, boolean airTarget) {
        if (player == null || world == null || world.isRemote) return false;
        return requestActivation(destination, true, airTarget);
    }

    public boolean closeActiveSessionFromController() {
        if (world == null || world.isRemote || firing || !activeSession) return false;
        if (!activeSessionClosing) closeActiveSession();
        return true;
    }

    private void restartIntervalCountdown() {
        if (intervalSeconds <= 0 || world == null) {
            intervalStartTick = -1L;
            nextIntervalTick = -1L;
            return;
        }
        intervalStartTick = world.getTotalWorldTime();
        updateIntervalDeadline();
    }

    private void updateIntervalDeadline() {
        if (intervalSeconds <= 0 || intervalStartTick < 0L) {
            nextIntervalTick = -1L;
            return;
        }
        long configuredTicks = (long) intervalSeconds * 20L;
        nextIntervalTick = intervalStartTick + configuredTicks;
    }

    private void restoreIntervalCountdown() {
        if (intervalSeconds <= 0 || intervalStartTick < 0L || activeSession || firing) {
            intervalStartTick = -1L;
            nextIntervalTick = -1L;
            return;
        }
        updateIntervalDeadline();
    }

    public void notifyControllerWarning(String message) {
        if (world != null && !world.isRemote) setWarning(message);
    }

    public String getRefillMaterialDescription() {
        if (!hasPortalGun()) return "INSERT A PORTAL GUN";
        switch (getTransportType()) {
            case INTRADIMENSIONAL: return "WATER";
            case INTERDIMENSIONAL: return "ENDER PEARL";
            case EXTRADIMENSIONAL: return "GOLD INGOT";
            case HYPERDIMENSIONAL: return "REDSTONE DUST";
            default: return "REFILL MATERIAL";
        }
    }

    public String getDurationText() { return formatTime(getDurationTicks()); }
    public String getIntervalText() { return formatInterval(intervalSeconds); }
    public boolean isIntradimensionalGun() { return hasPortalGun() && getTransportType() == TransportSolutionType.INTRADIMENSIONAL; }

    public void closeAllPortals() {
        if (!hasPortalGun() || world == null || world.isRemote) return;
        PortalGunItem.closeAllPortals(inventory.get(0));

        if (activeSession) {
            activeSessionClosing = true;
            setWarning("Closing Portal...");
        } else {
            clearWarning();
        }
        updateRenderState();
        markStationChanged();
    }

    public void togglePortalSession() {
        if (world == null || world.isRemote || !hasPortalGun()) return;
        if (activeSession) {

            if (!activeSessionClosing) closeActiveSession();
        } else {
            requestActivation(null, false, false);
        }
    }

    public void ejectAndDrop(EntityPlayer player) {
        if (world == null || world.isRemote || !hasPortalGun()) return;
        ItemStack ejected = ejectPortalGun();
        if (!ejected.isEmpty()) dropStack(ejected);
        if (player != null) player.closeScreen();
    }

    @Override public void update() {
        if (world == null || world.isRemote || isInvalid()) return;
        try {
            if (hasPortalGun()) ensureStationChunkTicket();
            updateRedstoneInput();
            if (!hasPortalGun()) return;
            long now = world.getTotalWorldTime();

            if (activeSession && !isActiveSessionStillPresent()) {
                activeSession = false;
                activeSessionClosing = false;
                activeSessionPosition = null;
                restartIntervalCountdown();
                updateRenderState();
                markStationChanged();
            } else if (activeSession && (nextIntervalTick != -1L || intervalStartTick != -1L)) {

                nextIntervalTick = -1L;
                intervalStartTick = -1L;
                markDirty();
            }

            if (activeSession && dualPending) {
                updatePendingFrequencyLink();
            }

            if (!activeSession && !firing && intervalSeconds > 0
                    && nextIntervalTick >= 0L && now >= nextIntervalTick) {
                nextIntervalTick = -1L;
                intervalStartTick = -1L;
                markDirty();
                requestActivation(null, false, false);
            }

            if (firing) {
                long elapsed = now - firingStartTick;
                if (elapsed < 0L) {

                    firingStartTick = now;
                    firingPhase = 0;
                    firingProjectileLaunched = false;
                    updateRenderState();
                    markStationChanged();
                } else {

                    if (elapsed >= FIRING_DURATION_TICKS - 6L && !firingProjectileLaunched) {
                        firingProjectileLaunched = true;
                        markDirty();
                        if (!spawnStationProjectile() && !isControllerDualLinkedActivation()) {
                            completeProjectileActivation(false, null);
                        }
                    }
                    if (firing && elapsed >= FIRING_DURATION_TICKS) {

                        if (isControllerDualLinkedActivation()) {
                            completeProjectileActivation(true, null);
                        } else if (firing && firingPhase != 5) {
                            firingPhase = 5;
                            updateRenderState();
                            markStationChanged();
                        }
                    } else if (firing) {
                        int phase = (int) (elapsed / 20L);
                        if (phase != firingPhase) {
                            firingPhase = phase;
                            updateRenderState();
                            markStationChanged();
                        }
                    }

                    if (firing && firingProjectileLaunched
                            && elapsed >= FIRING_DURATION_TICKS + 16L) {
                        completeProjectileActivation(false, null);
                    }
                }
            }

            if (!warning.isEmpty() && now > warningUntil) {
                warning = "";
                updateRenderState();
                markStationChanged();
            }
        } catch (Exception e) {
            MeeCreeps.setup.getLogger().error("Portal Gun Station update failed at " + pos, e);

            firing = false;
            firingPhase = 0;
            firingProjectileLaunched = false;
            firingController = false;
            firingControllerAir = false;
            firingControllerTarget = null;
            setWarning("STATION ERROR - ACTIVATION ABORTED");
            updateRenderState();
            markStationChanged();
        }
    }

    private void updateRedstoneInput() {
        boolean powered = world.isBlockPowered(pos) || world.isBlockPowered(pos.up());
        if (!redstoneStateKnown) {
            redstoneStateKnown = true;
            lastRedstonePowered = powered;
            markDirty();
            return;
        }
        if (powered && !lastRedstonePowered && hasPortalGun()) {
            if (!firing && activeSession) {
                if (!activeSessionClosing) closeActiveSession();
            } else if (!firing && !activeSession) {
                requestActivation(null, false, false);
            }
        }
        lastRedstonePowered = powered;
    }

    public void onStationProjectileImpact(EntityStationProjectile projectile, RayTraceResult hit) {
        if (!isCurrentStationProjectile(projectile)) return;
        if (isControllerDualLinkedActivation()) return;
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK
                || hit.getBlockPos() == null || hit.sideHit == null) {
            completeProjectileActivation(false, null);
            return;
        }
        completeProjectileActivation(true,
                new StationMuzzleTarget(hit.getBlockPos(), hit.sideHit, false));
    }

    public boolean onStationProjectileAirPlacement(EntityStationProjectile projectile,
                                                   BlockPos airPosition, EnumFacing side) {
        if (!isCurrentStationProjectile(projectile) || airPosition == null || side == null) return true;

        if (isControllerDualLinkedActivation()) return false;

        return completeProjectileActivation(true,
                new StationMuzzleTarget(airPosition, side, true), true);
    }

    public void onStationProjectileAirPlacementExhausted(EntityStationProjectile projectile) {
        if (!isCurrentStationProjectile(projectile) || isControllerDualLinkedActivation()) return;
        finishProjectileActivation();
    }

    public void onStationProjectileMissed(EntityStationProjectile projectile) {
        if (!isCurrentStationProjectile(projectile)) return;
        if (isControllerDualLinkedActivation()) return;
        completeProjectileActivation(false, null);
    }

    private boolean isControllerDualLinkedActivation() {
        return firing && firingController && firingControllerTarget != null
                && hasPortalGun() && PortalGunItem.isDualLinkedMode(inventory.get(0));
    }

    private boolean isCurrentStationProjectile(EntityStationProjectile projectile) {
        return projectile != null && world != null && !world.isRemote && firing
                && firingProjectileLaunched && pos != null
                && pos.equals(projectile.getStationPos())
                && getStationIdentity().equals(projectile.getStationIdentity())
                && firingStartTick == projectile.getFiringStartTick();
    }

    private void completeProjectileActivation(boolean projectileHit,
                                               @Nullable StationMuzzleTarget muzzleTarget) {
        completeProjectileActivation(projectileHit, muzzleTarget, false);
    }

    private boolean completeProjectileActivation(boolean projectileHit,
                                                  @Nullable StationMuzzleTarget muzzleTarget,
                                                  boolean retryOnPlacementFailure) {
        if (!firing) return true;
        try {
            if (projectileHit) {
                boolean success = performActivation(muzzleTarget);
                if (retryOnPlacementFailure && !success) return false;
            } else {
                setWarning("PORTAL PROJECTILE DID NOT HIT A VALID SURFACE");
            }
        } catch (Throwable t) {
            MeeCreeps.setup.getLogger().error("Portal Gun Station projectile activation failed at " + pos, t);
            setWarning("PORTAL STATION ACTIVATION FAILED");
        }

        finishProjectileActivation();
        return true;
    }

    private void finishProjectileActivation() {
        firing = false;
        firingPhase = 0;
        firingControllerTarget = null;
        firingController = false;
        firingControllerAir = false;
        firingProjectileLaunched = false;
        updateRenderState();
        markStationChanged();
    }

    private boolean performActivation(@Nullable StationMuzzleTarget muzzleTarget) {
        if (!hasPortalGun()) return false;

        UUID gunId = PortalGunItem.getGunId(inventory.get(0));
        TransportSolutionType type = PortalGunItem.getTransportSolutionType(inventory.get(0));
        boolean autoClose = PortalGunItem.isAutoCloseEnabled(inventory.get(0));
        boolean success = false;

        if (PortalGunItem.isDualLinkedMode(inventory.get(0))) {
            success = performDualLinkedActivation(gunId, type, autoClose, muzzleTarget);
        } else {
            TeleportDestination destination = firingControllerTarget;
            if (destination == null) {
                setWarning("NO VALID TARGET");
                return false;
            }
            if (muzzleTarget == null) {
                setWarning("PORTAL PROJECTILE DID NOT HIT A VALID SURFACE");
                return false;
            }
            BlockPos portal = TeleportationTools.createPortalPairFromStation(world, muzzleTarget.anchor.down(),
                    muzzleTarget.facing, destination, gunId, autoClose, type, durationTicks, muzzleTarget.airPlacement);
            if (portal == null) {
                portal = TeleportationTools.createPortalPairFromStation(world, muzzleTarget.anchor,
                        muzzleTarget.facing, destination, gunId, autoClose, type, durationTicks, muzzleTarget.airPlacement);
            }
            if (portal != null) {
                activeSession = true;
                activeSessionClosing = false;
                nextIntervalTick = -1L;
                activeSessionDimension = world.provider.getDimension();
                activeSessionPosition = portal;
                success = true;
            } else if (TeleportationTools.isStationDestinationObstructed(world, destination, type,
                    gunId != null)) {
                setWarning("TARGET OBSTRUCTED");
            } else {
                setWarning("PORTAL PLACEMENT FAILED");
            }
        }

        if (success) {
            PortalGunItem.setCharge(inventory.get(0), Math.max(0, PortalGunItem.getCharge(inventory.get(0)) - 1));
            if (!PortalGunItem.isDualLinkedMode(inventory.get(0))) clearWarning();
            markStationChanged();
        }
        return success;
    }

    private boolean performDualLinkedActivation(UUID gunId, TransportSolutionType type,
                                                  boolean autoClose,
                                                  @Nullable StationMuzzleTarget muzzleTarget) {
        BlockPos endpointBlock;
        EnumFacing endpointSide;
        boolean endpointAir;
        boolean preferLowerMuzzlePlacement = false;
        World endpointWorld = world;
        if (firingController && firingControllerTarget != null) {
            endpointWorld = DimensionManager.getWorld(firingControllerTarget.getDimension());
            endpointBlock = firingControllerTarget.getPos();
            endpointSide = firingControllerTarget.getSide();
            endpointAir = firingControllerAir;
            if (endpointWorld == null || endpointWorld.isRemote) {
                setWarning("DUAL LINKED CONTROLLER TARGET WORLD IS UNAVAILABLE");
                return false;
            }

            if (!endpointAir) {
                net.minecraft.block.state.IBlockState targetState = endpointWorld.getBlockState(endpointBlock);
                if (!(targetState.getBlock() instanceof PortalSpawnerBlock)) {
                    endpointBlock = endpointBlock.offset(endpointSide.getOpposite());
                } else {
                    setWarning("DUAL LINKED CONTROLLER TARGET CANNOT USE THIS PORTAL SPAWNER");
                    return false;
                }
            }
        } else {
            if (muzzleTarget == null) {
                setWarning("INVALID SURFACE");
                return false;
            }
            endpointBlock = muzzleTarget.anchor;
            endpointSide = muzzleTarget.facing;
            endpointAir = muzzleTarget.airPlacement;
            preferLowerMuzzlePlacement = true;
        }
        if (endpointWorld == null || endpointWorld.isRemote || endpointWorld.provider == null) {
            setWarning("DUAL LINKED ENDPOINT WORLD IS UNAVAILABLE");
            return false;
        }

        BlockPos portalPos;
        if (preferLowerMuzzlePlacement) {
            portalPos = TeleportationTools.placeDualLinkedEndpoint(endpointWorld, endpointBlock.down(),
                    endpointSide, endpointAir, gunId, getStationIdentity(), type);
            if (portalPos == null) {
                portalPos = TeleportationTools.placeDualLinkedEndpoint(endpointWorld, endpointBlock,
                        endpointSide, endpointAir, gunId, getStationIdentity(), type);
            }
        } else {
            portalPos = TeleportationTools.placeDualLinkedEndpoint(endpointWorld, endpointBlock,
                    endpointSide, endpointAir, gunId, getStationIdentity(), type);
        }
        if (portalPos == null) {
            boolean endpointObstructed = preferLowerMuzzlePlacement
                    ? TeleportationTools.isStationEndpointObstructed(endpointWorld, endpointBlock.down(),
                            endpointSide, endpointAir)
                        && TeleportationTools.isStationEndpointObstructed(endpointWorld, endpointBlock,
                            endpointSide, endpointAir)
                    : TeleportationTools.isStationEndpointObstructed(endpointWorld, endpointBlock,
                            endpointSide, endpointAir);
            setWarning(endpointObstructed ? "TARGET OBSTRUCTED" : "DUAL LINKED ENDPOINT COULD NOT BE PLACED");
            return false;
        }

        TileEntity tile = endpointWorld.getTileEntity(portalPos);
        if (!(tile instanceof PortalTileEntity)) {
            endpointWorld.setBlockToAir(portalPos);
            setWarning("DUAL LINKED ENDPOINT TILE IS UNAVAILABLE");
            return false;
        }

        PortalTileEntity newPortal = (PortalTileEntity) tile;
        newPortal.setStationFrequencyEndpoint(frequency);
        newPortal.setStationDurationTicks(durationTicks);
        newPortal.setAutoClose(autoClose);

        newPortal.setTimeout(Integer.MAX_VALUE);

        PortalTileEntity matchingPortal = findPendingFrequencyEndpoint(newPortal, frequency);
        boolean linked = matchingPortal != null && linkStationFrequencyEndpoints(newPortal, matchingPortal);

        activeSession = true;
        activeSessionClosing = false;
        nextIntervalTick = -1L;
        activeSessionDimension = endpointWorld.provider.getDimension();
        activeSessionPosition = portalPos;

        if (linked) {
            dualPending = false;
            dualPendingTarget = null;
            setWarning("PORTALS LINKED ON FREQUENCY " + frequency);
        } else {
            dualPending = true;
            dualPendingTarget = new TeleportDestination("STATION FREQUENCY", activeSessionDimension,
                    portalPos, endpointSide, false);
            setWarning("WAITING FOR ANOTHER PORTAL ON FREQUENCY " + frequency);
        }
        markStationChanged();
        return true;
    }

    private void updatePendingFrequencyLink() {
        if (!dualPending || activeSessionPosition == null || world == null || world.provider == null) return;

        World endpointWorld = activeSessionDimension == world.provider.getDimension()
                ? world : DimensionManager.getWorld(activeSessionDimension);
        if (endpointWorld == null || endpointWorld.isRemote) return;

        TileEntity tile = endpointWorld.getTileEntity(activeSessionPosition);
        if (!(tile instanceof PortalTileEntity)) return;
        PortalTileEntity ownPortal = (PortalTileEntity) tile;
        if (!ownPortal.isStationFrequencyEndpoint()) return;

        if (ownPortal.isPendingEndpoint()
                && !getStationIdentity().equals(ownPortal.getPendingPlayerId())) return;

        if (!ownPortal.isPendingEndpoint()) {
            if (ownPortal.getOtherPortal().isPresent()) {
                dualPending = false;
                dualPendingTarget = null;
                setWarning("PORTALS LINKED ON FREQUENCY " + ownPortal.getStationFrequency());
            }
            return;
        }

        PortalTileEntity matchingPortal = findPendingFrequencyEndpoint(
                ownPortal, ownPortal.getStationFrequency());
        if (matchingPortal != null && linkStationFrequencyEndpoints(ownPortal, matchingPortal)) {
            dualPending = false;
            dualPendingTarget = null;
            setWarning("PORTALS LINKED ON FREQUENCY " + ownPortal.getStationFrequency());
        }
    }

    @Nullable
    private PortalTileEntity findPendingFrequencyEndpoint(PortalTileEntity newPortal, int targetFrequency) {
        if (newPortal == null || newPortal.getWorld() == null) return null;
        int newDimension = newPortal.getWorld().provider.getDimension();
        for (World searchWorld : DimensionManager.getWorlds()) {
            if (searchWorld == null || searchWorld.isRemote || searchWorld.provider == null) continue;
            for (TileEntity tile : searchWorld.loadedTileEntityList) {
                if (!(tile instanceof PortalTileEntity) || tile == newPortal) continue;
                PortalTileEntity candidate = (PortalTileEntity) tile;
                if (candidate.isInvalid() || !candidate.isStationFrequencyEndpoint()
                        || !candidate.isPendingEndpoint() || candidate.isManualCloseRequested()
                        || candidate.getStationFrequency() != targetFrequency
                        || candidate.getPortalSide() == null) {
                    continue;
                }
                int candidateDimension = searchWorld.provider.getDimension();
                if (DimensionGroups.checkDestination(candidate.getTransportSolutionType(),
                        candidateDimension, newDimension) != DimensionGroups.DestinationStatus.ALLOWED
                        || DimensionGroups.checkDestination(newPortal.getTransportSolutionType(),
                        newDimension, candidateDimension) != DimensionGroups.DestinationStatus.ALLOWED) {
                    continue;
                }
                return candidate;
            }
        }
        return null;
    }

    private boolean linkStationFrequencyEndpoints(PortalTileEntity firstPortal, PortalTileEntity secondPortal) {
        if (firstPortal == null || secondPortal == null || firstPortal == secondPortal
                || !firstPortal.isPendingEndpoint() || !secondPortal.isPendingEndpoint()
                || !firstPortal.isStationFrequencyEndpoint() || !secondPortal.isStationFrequencyEndpoint()
                || firstPortal.getStationFrequency() != secondPortal.getStationFrequency()
                || firstPortal.getWorld() == null || secondPortal.getWorld() == null
                || firstPortal.getPortalSide() == null || secondPortal.getPortalSide() == null) {
            return false;
        }

        World firstWorld = firstPortal.getWorld();
        World secondWorld = secondPortal.getWorld();
        int firstDimension = firstWorld.provider.getDimension();
        int secondDimension = secondWorld.provider.getDimension();
        TransportSolutionType firstType = firstPortal.getTransportSolutionType();
        TransportSolutionType secondType = secondPortal.getTransportSolutionType();
        if (DimensionGroups.checkDestination(firstType, firstDimension, secondDimension)
                != DimensionGroups.DestinationStatus.ALLOWED
                || DimensionGroups.checkDestination(secondType, secondDimension, firstDimension)
                != DimensionGroups.DestinationStatus.ALLOWED) {
            return false;
        }

        UUID firstOwner = firstPortal.getPendingPlayerId();
        UUID secondOwner = secondPortal.getPendingPlayerId();
        int firstDuration = firstPortal.getStationDurationTicks() > 0
                ? firstPortal.getStationDurationTicks() : ConfigSetup.portalTimeout.get();
        int secondDuration = secondPortal.getStationDurationTicks() > 0
                ? secondPortal.getStationDurationTicks() : ConfigSetup.portalTimeout.get();
        boolean autoClose = firstPortal.isAutoClose() || secondPortal.isAutoClose();
        TeleportDestination firstToSecond = new TeleportDestination("", secondDimension,
                secondPortal.getPos(), secondPortal.getPortalSide(), false);
        TeleportDestination secondToFirst = new TeleportDestination("", firstDimension,
                firstPortal.getPos(), firstPortal.getPortalSide(), false);

        try {
            firstPortal.setOther(firstToSecond);
            secondPortal.setOther(secondToFirst);
            firstPortal.setAutoClose(autoClose);
            secondPortal.setAutoClose(autoClose);
            firstPortal.setTimeout(autoClose ? firstDuration : Integer.MAX_VALUE);
            secondPortal.setTimeout(autoClose ? secondDuration : Integer.MAX_VALUE);
            return true;
        } catch (Exception e) {
            try {
                firstPortal.setOther(null);
                firstPortal.setPendingEndpoint(true, firstOwner);
                firstPortal.setTimeout(Integer.MAX_VALUE);
            } catch (Exception rollbackException) {
                MeeCreeps.setup.getLogger().error("Failed to restore first station frequency endpoint", rollbackException);
            }
            try {
                secondPortal.setOther(null);
                secondPortal.setPendingEndpoint(true, secondOwner);
                secondPortal.setTimeout(Integer.MAX_VALUE);
            } catch (Exception rollbackException) {
                MeeCreeps.setup.getLogger().error("Failed to restore second station frequency endpoint", rollbackException);
            }
            MeeCreeps.setup.getLogger().error("Failed to link Portal Gun Station frequency endpoints", e);
            return false;
        }
    }

    private Vec3d getStationMuzzlePosition(EnumFacing stationFacing) {

        double muzzleX = pos.getX() + 0.8125D;
        double muzzleY = pos.getY() + 0.3125D;
        double muzzleZ = pos.getZ() - 0.03125D;
        switch (stationFacing) {
            case EAST:
                muzzleX = pos.getX() + 1.03125D;
                muzzleZ = pos.getZ() + 0.8125D;
                break;
            case SOUTH:
                muzzleX = pos.getX() + 0.1875D;
                muzzleZ = pos.getZ() + 1.03125D;
                break;
            case WEST:
                muzzleX = pos.getX() - 0.03125D;
                muzzleZ = pos.getZ() + 0.1875D;
                break;
            case NORTH:
            default:
                break;
        }
        return new Vec3d(muzzleX, muzzleY, muzzleZ);
    }

    private static Vec3d getStationFiringDirection(EnumFacing stationFacing) {
        return new Vec3d(stationFacing.getDirectionVec().getX(), 0.0D,
                stationFacing.getDirectionVec().getZ());
    }

    private boolean spawnStationProjectile() {
        if (world == null || world.isRemote || pos == null || !hasPortalGun()) return false;

        EnumFacing stationFacing = getStationFacing();
        Vec3d muzzle = getStationMuzzlePosition(stationFacing);
        Vec3d direction = getStationFiringDirection(stationFacing);

        try {
            EntityStationProjectile projectile = new EntityStationProjectile(world,
                    muzzle.x, muzzle.y, muzzle.z);
            projectile.setStation(pos, getStationIdentity(), firingStartTick);
            projectile.setTransportSolutionType(PortalGunItem.getTransportSolutionType(inventory.get(0)));
            projectile.setAirPlacementEnabled(PortalGunItem.isAirPlacementEnabled(inventory.get(0)));
            projectile.setOrigin(muzzle.x, muzzle.z);
            projectile.shoot(direction.x, direction.y, direction.z, 1.5F, 0.0F);
            projectile.setMaximumLifetime(10);
            return world.spawnEntity(projectile);
        } catch (Exception e) {
            MeeCreeps.setup.getLogger().warn("Unable to launch Portal Gun Station projectile at " + pos, e);
            return false;
        }
    }

    private static final class StationMuzzleTarget {
        private final BlockPos anchor;
        private final EnumFacing facing;
        private final boolean airPlacement;
        private StationMuzzleTarget(BlockPos anchor, EnumFacing facing, boolean airPlacement) {
            this.anchor = anchor;
            this.facing = facing;
            this.airPlacement = airPlacement;
        }
    }

    private boolean ensureActivationCharge() {
        if (!hasPortalGun()) return false;
        if (PortalGunItem.getCharge(inventory.get(0)) > 0 || tryRefill()) return true;
        setWarning("PORTAL GUN HAS NO CHARGE - INSERT REFILL MATERIAL");
        return false;
    }

    private boolean tryRefill() {
        if (!hasPortalGun() || inventory.get(1).isEmpty()) return false;
        TransportSolutionType type = PortalGunItem.getTransportSolutionType(inventory.get(0));
        ItemStack material = inventory.get(1);
        if (!isAcceptedRefill(material, type)) return false;
        int max = CartridgeItem.getMaxCharge(type);
        int charge = PortalGunItem.getCharge(inventory.get(0));
        if (charge > 0 || charge >= max) return false;

        ItemStack container = getRefillContainer(material);
        material.shrink(1);
        if (material.isEmpty()) {
            inventory.set(1, container);
        } else if (!container.isEmpty()) {
            dropStack(container);
        }
        PortalGunItem.setCharge(inventory.get(0), Math.min(max, charge + CartridgeItem.getRefillAmount(type)));
        markStationChanged();
        return PortalGunItem.getCharge(inventory.get(0)) > charge;
    }

    private boolean isAcceptedRefill(ItemStack stack, TransportSolutionType type) {
        if (stack == null || stack.isEmpty()) return false;
        switch (type) {
            case INTRADIMENSIONAL:
                if (stack.getItem() == Items.WATER_BUCKET) return true;
                return (stack.getItem() == Items.POTIONITEM || stack.getItem() == Items.SPLASH_POTION
                        || stack.getItem() == Items.LINGERING_POTION)
                        && PotionUtils.getPotionFromItem(stack) == PotionTypes.WATER;
            case INTERDIMENSIONAL: return stack.getItem() == Items.ENDER_PEARL;
            case EXTRADIMENSIONAL: return stack.getItem() == Items.GOLD_INGOT;
            case HYPERDIMENSIONAL: return stack.getItem() == Items.REDSTONE;
            default: return false;
        }
    }

    private ItemStack getRefillContainer(ItemStack used) {
        if (used.getItem() == Items.WATER_BUCKET) return new ItemStack(Items.BUCKET);
        if (used.getItem() == Items.POTIONITEM || used.getItem() == Items.SPLASH_POTION
                || used.getItem() == Items.LINGERING_POTION) return new ItemStack(Items.GLASS_BOTTLE);
        return ItemStack.EMPTY;
    }

    private void closeActiveSession() {
        if (!activeSession || activeSessionClosing || activeSessionPosition == null) return;
        World activeWorld = activeSessionDimension == world.provider.getDimension()
                ? world : TeleportationTools.resolveDestinationWorld(activeSessionDimension);
        if (activeWorld != null) {
            TileEntity te = activeWorld.getTileEntity(activeSessionPosition);
            if (te instanceof PortalTileEntity) ((PortalTileEntity) te).forceManualClose();
        }

        activeSessionClosing = true;
        setWarning("Closing Portal...");
        updateRenderState();
        markStationChanged();
    }

    private boolean isActiveSessionStillPresent() {
        if (!activeSession || activeSessionPosition == null || world == null) return false;
        World activeWorld = activeSessionDimension == world.provider.getDimension()
                ? world : DimensionManager.getWorld(activeSessionDimension);

        if (activeWorld == null) return false;
        TileEntity te = activeWorld.getTileEntity(activeSessionPosition);
        if (!(te instanceof PortalTileEntity)) return false;
        PortalTileEntity portal = (PortalTileEntity) te;
        if (portal.isPendingEndpoint()) {
            return portal.isStationFrequencyEndpoint()
                    && getStationIdentity().equals(portal.getPendingPlayerId());
        }

        return true;
    }

    private void clearPendingDualEndpoint() {
        if (dualPending && dualPendingTarget != null) {
            World pendingWorld = dualPendingTarget.getDimension() == null ? null
                    : TeleportationTools.resolveDestinationWorld(dualPendingTarget.getDimension());
            if (pendingWorld != null && dualPendingTarget.getPos() != null) {
                TileEntity te = pendingWorld.getTileEntity(dualPendingTarget.getPos());
                if (te instanceof PortalTileEntity) {
                    PortalTileEntity portal = (PortalTileEntity) te;
                    if (portal.isPendingEndpoint() && getStationIdentity().equals(portal.getPendingPlayerId())) {
                        portal.killPortal();
                    }
                }
            }
        }
        dualPending = false;
        dualPendingTarget = null;
    }

    private EnumFacing getStationFacing() {
        if (world == null) return EnumFacing.NORTH;
        net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof PortalGunStationBlock
                ? state.getValue(PortalGunStationBlock.FACING) : EnumFacing.NORTH;
    }

    private void ensureDurationInitialized() {
        if (durationTicks <= 0) durationTicks = ConfigSetup.portalTimeout.get();
    }

    private void resetStationConfiguration() {

        frequency = 0;
        selectedSavedDestination = -1;
        targetSource = TARGET_NONE;
        customTargetValid = false;
        customTargetEdited = false;
        customX = 0;
        customY = 0;
        customZ = 0;
        customDimension = world != null && world.provider != null ? world.provider.getDimension() : 0;
        durationTicks = ConfigSetup.portalTimeout == null ? 1200 : ConfigSetup.portalTimeout.get();
        intervalSeconds = -1;
        intervalStartTick = -1L;
        nextIntervalTick = -1L;
        redstoneStateKnown = false;
        lastRedstonePowered = false;
        firing = false;
        firingPhase = 0;
        firingProjectileLaunched = false;
        firingController = false;
        firingControllerAir = false;
        firingControllerTarget = null;
        dualPending = false;
        dualPendingTarget = null;
        activeSession = false;
        activeSessionClosing = false;
        activeSessionPosition = null;
        warning = "";
        warningUntil = 0L;
    }

    private void setWarning(String text) {
        warning = text == null ? "" : text;
        warningUntil = world == null ? 0L : world.getTotalWorldTime() + 100L;
        markStationChanged();
    }

    private void clearWarning() {
        warning = "";
        warningUntil = 0L;
    }

    public String getVisibleWarning() {
        if (warning == null || warning.isEmpty()) return "";
        return world == null || world.getTotalWorldTime() <= warningUntil ? warning : "";
    }

    public String getSharedInformation() {
        if (!hasPortalGun()) return "NO PORTAL GUN IS INSERTED";
        TeleportDestination destination = getActiveTarget();
        if (destination == null) return "SELECT A SAVED DESTINATION OR CONFIGURE COORDINATES";
        return describeDestination(destination);
    }

    public static String describeDestination(TeleportDestination destination) {
        if (destination == null || destination.getPos() == null || destination.getDimension() == null) return "INVALID DESTINATION";
        String dimName = "Dimension";
        World world = DimensionManager.getWorld(destination.getDimension());
        if (world != null && world.provider != null && world.provider.getDimensionType() != null) {
            dimName = world.provider.getDimensionType().getName();
        } else if (destination.getDimension() == 0) {
            dimName = "Overworld";
        } else if (destination.getDimension() == -1) {
            dimName = "Nether";
        } else if (destination.getDimension() == 1) {
            dimName = "The End";
        }
        BlockPos p = destination.getPos();
        return destination.getName() + "  X:" + p.getX() + " Y:" + p.getY() + " Z:" + p.getZ()
                + "  " + dimName + " (DIM " + destination.getDimension() + ")";
    }

    private void updateRenderState() {
        if (world == null || world.isRemote || isInvalid()) return;
        PortalGunStationBlock.StationState render;
        if (firing) {
            render = (firingPhase % 2 == 0) ? PortalGunStationBlock.StationState.UI : PortalGunStationBlock.StationState.ACTIVE;
        } else if (activeSession && isActiveSessionStillPresent()) {
            render = PortalGunStationBlock.StationState.ACTIVE;
        } else if (interfaceOpen && hasPortalGun()) {
            render = PortalGunStationBlock.StationState.UI;
        } else if (hasPortalGun()) {
            render = PortalGunStationBlock.StationState.CONNECTED;
        } else {
            render = PortalGunStationBlock.StationState.EMPTY;
        }
        net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof PortalGunStationBlock
                && state.getValue(PortalGunStationBlock.STATION_STATE) != render) {
            world.setBlockState(pos, state.withProperty(PortalGunStationBlock.STATION_STATE, render), 3);
        }
    }

    private void markStationChanged() {
        markDirty();
        if (world != null && !world.isRemote && !isInvalid()) {
            net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, state, state, 3);
        }
    }

    private void ensureStationChunkTicket() {
        if (world == null || world.isRemote || !(world instanceof WorldServer) || !hasPortalGun() || stationTicket != null) return;
        try {
            stationTicket = ForgeChunkManager.requestTicket(MeeCreeps.instance, world, ForgeChunkManager.Type.NORMAL);
            if (stationTicket != null) {
                PortalChunkLoadingCallback.prepareStationTicket(stationTicket, pos);
                ForgeChunkManager.forceChunk(stationTicket, new ChunkPos(pos));
            }
        } catch (Exception e) {
            MeeCreeps.setup.getLogger().warn("Unable to keep Portal Gun Station chunk loaded at " + pos, e);
        }
    }

    private void releaseStationChunkTicket() {
        if (stationTicket == null) return;
        try { ForgeChunkManager.releaseTicket(stationTicket); }
        catch (Exception e) { MeeCreeps.setup.getLogger().debug("Failed to release Portal Gun Station chunk ticket", e); }
        stationTicket = null;
    }

    public void restoreStationChunkTicket(ForgeChunkManager.Ticket ticket) {
        if (world == null || world.isRemote || ticket == null) return;
        stationTicket = ticket;
        ForgeChunkManager.forceChunk(ticket, new ChunkPos(pos));
    }

    @Override public void onLoad() {
        super.onLoad();
        if (world != null && !world.isRemote && hasPortalGun()) ensureStationChunkTicket();
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        if (getStationIdentity() != null) compound.setUniqueId(TAG_STATION_ID, getStationIdentity());
        NBTTagCompound inventoryTag = new NBTTagCompound();
        ItemStackHelper.saveAllItems(inventoryTag, inventory);
        compound.setTag(TAG_INVENTORY, inventoryTag);
        compound.setInteger(TAG_SELECTED, selectedSavedDestination);
        compound.setInteger(TAG_TARGET_SOURCE, targetSource);
        compound.setBoolean(TAG_CUSTOM_VALID, customTargetValid);
        compound.setBoolean(TAG_CUSTOM_EDITED, customTargetEdited);
        compound.setInteger(TAG_CUSTOM_X, customX);
        compound.setInteger(TAG_CUSTOM_Y, customY);
        compound.setInteger(TAG_CUSTOM_Z, customZ);
        compound.setInteger(TAG_CUSTOM_DIM, customDimension);
        compound.setInteger(TAG_FREQUENCY, frequency);
        compound.setInteger(TAG_DURATION, durationTicks);
        compound.setInteger(TAG_INTERVAL, intervalSeconds);
        compound.setLong(TAG_INTERVAL_START, intervalStartTick);
        compound.setLong(TAG_NEXT_INTERVAL, nextIntervalTick);
        compound.setBoolean(TAG_REDSTONE_KNOWN, redstoneStateKnown);
        compound.setBoolean(TAG_REDSTONE, lastRedstonePowered);
        compound.setBoolean(TAG_FIRING, firing);
        compound.setInteger(TAG_PHASE, firingPhase);
        compound.setBoolean(TAG_PROJECTILE_LAUNCHED, firingProjectileLaunched);
        compound.setLong(TAG_FIRING_START, firingStartTick);
        compound.setBoolean(TAG_FIRING_CONTROLLER, firingController);
        compound.setBoolean(TAG_FIRING_CONTROLLER_AIR, firingControllerAir);
        if (firingControllerTarget != null) compound.setTag(TAG_FIRING_CONTROLLER_TARGET, firingControllerTarget.getCompound());
        compound.setBoolean(TAG_DUAL_PENDING, dualPending);
        if (dualPendingTarget != null) compound.setTag(TAG_DUAL_TARGET, dualPendingTarget.getCompound());
        compound.setBoolean(TAG_ACTIVE, activeSession);
        compound.setBoolean(TAG_ACTIVE_CLOSING, activeSessionClosing);
        compound.setInteger(TAG_ACTIVE_DIM, activeSessionDimension);
        if (activeSessionPosition != null) compound.setLong(TAG_ACTIVE_POS, activeSessionPosition.toLong());
        compound.setString(TAG_WARNING, warning == null ? "" : warning);
        compound.setLong(TAG_WARNING_UNTIL, warningUntil);
        return compound;
    }

    @Override public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        stationIdentity = compound.hasUniqueId(TAG_STATION_ID) ? compound.getUniqueId(TAG_STATION_ID) : UUID.randomUUID();
        inventory = NonNullList.withSize(2, ItemStack.EMPTY);
        if (compound.hasKey(TAG_INVENTORY, 10)) {
            ItemStackHelper.loadAllItems(compound.getCompoundTag(TAG_INVENTORY), inventory);
        } else {

            if (compound.hasKey(TAG_GUN, 10)) {
                inventory.set(0, new ItemStack(compound.getCompoundTag(TAG_GUN)));
            }
            NonNullList<ItemStack> oldRefill = NonNullList.withSize(1, ItemStack.EMPTY);
            if (compound.hasKey(TAG_REFILL, 10)) {
                ItemStackHelper.loadAllItems(compound.getCompoundTag(TAG_REFILL), oldRefill);
            }
            inventory.set(1, oldRefill.get(0));
        }

        if (!isAssembledPortalGun(inventory.get(0))) inventory.set(0, ItemStack.EMPTY);
        else inventory.get(0).setCount(1);
        selectedSavedDestination = compound.getInteger(TAG_SELECTED);
        targetSource = compound.hasKey(TAG_TARGET_SOURCE) ? compound.getInteger(TAG_TARGET_SOURCE) : TARGET_NONE;
        customTargetValid = compound.getBoolean(TAG_CUSTOM_VALID);
        customTargetEdited = compound.hasKey(TAG_CUSTOM_EDITED)
                ? compound.getBoolean(TAG_CUSTOM_EDITED) : customTargetValid;
        customX = compound.getInteger(TAG_CUSTOM_X);
        customY = compound.getInteger(TAG_CUSTOM_Y);
        customZ = compound.getInteger(TAG_CUSTOM_Z);
        customDimension = compound.getInteger(TAG_CUSTOM_DIM);
        frequency = compound.hasKey(TAG_FREQUENCY) ? compound.getInteger(TAG_FREQUENCY) : 0;
        durationTicks = compound.getInteger(TAG_DURATION);
        if (durationTicks <= 0) durationTicks = ConfigSetup.portalTimeout == null ? 1200 : ConfigSetup.portalTimeout.get();
        intervalSeconds = compound.hasKey(TAG_INTERVAL) ? compound.getInteger(TAG_INTERVAL) : -1;
        if (compound.hasKey(TAG_INTERVAL_START)) {
            intervalStartTick = compound.getLong(TAG_INTERVAL_START);
            nextIntervalTick = compound.hasKey(TAG_NEXT_INTERVAL)
                    ? compound.getLong(TAG_NEXT_INTERVAL) : -1L;
        } else {
            intervalStartTick = -1L;
            nextIntervalTick = -1L;
        }
        redstoneStateKnown = compound.getBoolean(TAG_REDSTONE_KNOWN);
        lastRedstonePowered = compound.getBoolean(TAG_REDSTONE);
        firing = compound.getBoolean(TAG_FIRING);
        firingPhase = compound.getInteger(TAG_PHASE);
        firingProjectileLaunched = compound.getBoolean(TAG_PROJECTILE_LAUNCHED);
        firingStartTick = compound.getLong(TAG_FIRING_START);
        firingController = compound.getBoolean(TAG_FIRING_CONTROLLER);
        firingControllerAir = compound.getBoolean(TAG_FIRING_CONTROLLER_AIR);
        firingControllerTarget = compound.hasKey(TAG_FIRING_CONTROLLER_TARGET, 10)
                ? new TeleportDestination(compound.getCompoundTag(TAG_FIRING_CONTROLLER_TARGET)) : null;
        dualPending = compound.getBoolean(TAG_DUAL_PENDING);
        dualPendingTarget = compound.hasKey(TAG_DUAL_TARGET, 10)
                ? new TeleportDestination(compound.getCompoundTag(TAG_DUAL_TARGET)) : null;
        activeSession = compound.getBoolean(TAG_ACTIVE);
        activeSessionClosing = compound.getBoolean(TAG_ACTIVE_CLOSING);
        activeSessionDimension = compound.getInteger(TAG_ACTIVE_DIM);
        activeSessionPosition = compound.hasKey(TAG_ACTIVE_POS) ? BlockPos.fromLong(compound.getLong(TAG_ACTIVE_POS)) : null;
        restoreIntervalCountdown();
        warning = compound.getString(TAG_WARNING);
        warningUntil = compound.getLong(TAG_WARNING_UNTIL);
    }

    @Override public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 1, getUpdateTag());
    }
    @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
    @Override public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) { readFromNBT(pkt.getNbtCompound()); }

    @Override public int getSizeInventory() { return 2; }
    @Override public boolean isEmpty() { return inventory.get(0).isEmpty() && inventory.get(1).isEmpty(); }
    @Override public ItemStack getStackInSlot(int index) {
        if (index == 0) return inventory.get(0).isEmpty() ? ItemStack.EMPTY : inventory.get(0).copy();
        return index == 1 ? inventory.get(1) : ItemStack.EMPTY;
    }
    @Override public ItemStack decrStackSize(int index, int count) {

        if (index != 1) return ItemStack.EMPTY;
        ItemStack result = ItemStackHelper.getAndSplit(inventory, 1, count);
        if (!result.isEmpty()) markStationChanged();
        return result;
    }
    @Override public ItemStack removeStackFromSlot(int index) {
        if (index != 1) return ItemStack.EMPTY;
        ItemStack result = ItemStackHelper.getAndRemove(inventory, 1);
        if (!result.isEmpty()) markStationChanged();
        return result;
    }
    @Override public void setInventorySlotContents(int index, ItemStack stack) {

        if (index != 1) return;
        if (stack != null && !stack.isEmpty()) stack.setCount(Math.min(stack.getCount(), getInventoryStackLimit()));
        inventory.set(1, stack == null ? ItemStack.EMPTY : stack);
        markStationChanged();
    }
    @Override public int getInventoryStackLimit() { return 64; }
    @Override public boolean isUsableByPlayer(EntityPlayer player) {
        return world != null && world.getTileEntity(pos) == this
                && player.getDistanceSq(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }
    @Override public void openInventory(EntityPlayer player) { }
    @Override public void closeInventory(EntityPlayer player) { }

    @Override public int getField(int id) { return 0; }
    @Override public void setField(int id, int value) { }
    @Override public int getFieldCount() { return 0; }
    @Override public boolean isItemValidForSlot(int index, ItemStack stack) {
        return index == 1 && hasPortalGun() && stack != null && isAcceptedRefill(stack, getTransportType());
    }
    @Override public int[] getSlotsForFace(EnumFacing side) { return new int[] { 1 }; }
    @Override public boolean canInsertItem(int index, ItemStack itemStackIn, EnumFacing direction) { return index == 1 && isItemValidForSlot(index, itemStackIn); }
    @Override public boolean canExtractItem(int index, ItemStack stack, EnumFacing direction) { return index == 1; }
    @Override public String getName() { return "container.meecreeps.portal_gun_station"; }
    @Override public boolean hasCustomName() { return false; }
    @Override public void clear() {

        if (!inventory.get(1).isEmpty()) {
            inventory.set(1, ItemStack.EMPTY);
            markStationChanged();
        }
    }

    public static final class SavedDestination {
        public final int encodedIndex;
        public final TeleportDestination destination;
        public SavedDestination(int encodedIndex, TeleportDestination destination) {
            this.encodedIndex = encodedIndex;
            this.destination = destination;
        }
    }

    private static final class DimensionGroupsCompat {
        static boolean isDimensionAvailable(int dimension) {
            try { return xluke44.meecreeps.config.DimensionGroups.isDimensionAvailable(dimension); }
            catch (Exception ignored) { return false; }
        }
    }
}
