package xluke44.meecreeps.blocks;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
public class ContainerPortalGunStation extends Container {

    public static final int REFILL_SLOT_X = 586;
    public static final int REFILL_SLOT_Y = 165;
    public static final int PLAYER_INVENTORY_X = 229;
    public static final int PLAYER_INVENTORY_Y = 268;
    public static final int PLAYER_HOTBAR_Y = 322;
    public static final int SLOT_SPACING = 18;

    public final PortalGunStationTileEntity station;

    public ContainerPortalGunStation(InventoryPlayer playerInventory, PortalGunStationTileEntity station) {
        this.station = station;

        addSlotToContainer(new Slot(station, 1, REFILL_SLOT_X, REFILL_SLOT_Y));

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlotToContainer(new Slot(playerInventory, col + row * 9 + 9,
                        PLAYER_INVENTORY_X + col * SLOT_SPACING,
                        PLAYER_INVENTORY_Y + row * SLOT_SPACING));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlotToContainer(new Slot(playerInventory, col,
                    PLAYER_INVENTORY_X + col * SLOT_SPACING, PLAYER_HOTBAR_Y));
        }
    }

    @Override public boolean canInteractWith(EntityPlayer player) {
        return station != null && station.isUsableByPlayer(player);
    }

    @Override public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index < 0 || index >= inventorySlots.size()) return ItemStack.EMPTY;
        Slot slot = inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return ItemStack.EMPTY;
        ItemStack original = slot.getStack();
        ItemStack result = original.copy();
        if (index == 0) {
            if (!mergeItemStack(original, 1, inventorySlots.size(), true)) return ItemStack.EMPTY;
        } else {
            if (!station.isItemValidForSlot(1, original) || !mergeItemStack(original, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (original.isEmpty()) slot.putStack(ItemStack.EMPTY);
        else slot.onSlotChanged();
        if (original.getCount() == result.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, original);
        return result;
    }

    @Override public void onContainerClosed(EntityPlayer player) {
        super.onContainerClosed(player);
        if (station != null && station.getWorld() != null && !station.getWorld().isRemote) {
            station.setInterfaceOpen(false);
        }
    }
}
