package xluke44.meecreeps.setup;

import xluke44.meecreeps.gui.GuiAskName;
import xluke44.meecreeps.gui.GuiMeeCreeps;
import xluke44.meecreeps.gui.GuiWheel;
import xluke44.meecreeps.gui.GuiAskCoords;
import xluke44.meecreeps.gui.GuiPortalGunStation;
import xluke44.meecreeps.blocks.ContainerPortalGunStation;
import xluke44.meecreeps.blocks.PortalGunStationTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;

public class GuiProxy implements IGuiHandler {

    public static final int GUI_MEECREEP_QUESTION = 1;
    public static final int GUI_MEECREEP_DISMISS = 2;
    public static final int GUI_WHEEL = 3;
    public static final int GUI_ASKNAME = 4;
    public static final int GUI_ASKCOORDS = 5;
    public static final int GUI_PORTAL_GUN_STATION = 6;

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == GUI_PORTAL_GUN_STATION) {
            TileEntity tile = world.getTileEntity(new BlockPos(x, y, z));
            if (tile instanceof PortalGunStationTileEntity && ((PortalGunStationTileEntity) tile).hasPortalGun()) {
                return new ContainerPortalGunStation(player.inventory, (PortalGunStationTileEntity) tile);
            }
        }
        return null;
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == GUI_PORTAL_GUN_STATION) {
            TileEntity tile = world.getTileEntity(new BlockPos(x, y, z));
            if (tile instanceof PortalGunStationTileEntity) {
                return new GuiPortalGunStation(player.inventory, (PortalGunStationTileEntity) tile);
            }
        }
        if (id == GUI_MEECREEP_QUESTION) {
            return new GuiMeeCreeps(id);
        } else if (id == GUI_MEECREEP_DISMISS) {
            return new GuiMeeCreeps(id);
        } else if (id == GUI_WHEEL) {
            return new GuiWheel();
        } else if (id == GUI_ASKNAME) {
            return new GuiAskName();
        } else if (id == GUI_ASKCOORDS) {
            return new GuiAskCoords();
        }

        return null;
    }
}
