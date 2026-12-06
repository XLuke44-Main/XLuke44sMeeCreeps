package xluke44.meecreeps.network;

import io.netty.buffer.ByteBuf;
import mcjty.lib.thirteen.Context;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import xluke44.meecreeps.blocks.ContainerPortalGunStation;
import xluke44.meecreeps.blocks.PortalGunStationTileEntity;

import java.util.function.Supplier;

public class PacketPortalGunStationCommand implements IMessage {
    public static final int SELECT_SAVED = 0;
    public static final int USE_CUSTOM = 1;
    public static final int TOGGLE_MODE = 2;
    public static final int TOGGLE_AIR = 3;
    public static final int TOGGLE_AUTO_CLOSE = 4;
    public static final int SET_DURATION = 5;
    public static final int SET_INTERVAL = 6;
    public static final int CLOSE_ALL = 7;
    public static final int EJECT = 8;
    public static final int OPEN_PORTAL = 9;
    public static final int SAVE_CUSTOM_INPUTS = 10;
    public static final int SET_GUN_NAME = 11;
    public static final int SET_FREQUENCY = 12;

    private BlockPos position = BlockPos.ORIGIN;
    private int action;
    private int a, b, c, d;
    private String text = "";

    public PacketPortalGunStationCommand() { }

    public PacketPortalGunStationCommand(ByteBuf buf) {
        fromBytes(buf);
    }

    public PacketPortalGunStationCommand(BlockPos position, int action, int a, int b, int c, int d, String text) {
        this.position = position == null ? BlockPos.ORIGIN : position;
        this.action = action;
        this.a = a;
        this.b = b;
        this.c = c;
        this.d = d;
        this.text = text == null ? "" : text;
    }

    @Override public void fromBytes(ByteBuf buf) {
        position = BlockPos.fromLong(buf.readLong());
        action = buf.readByte();
        a = buf.readInt(); b = buf.readInt(); c = buf.readInt(); d = buf.readInt();
        text = ByteBufUtils.readUTF8String(buf);
    }

    @Override public void toBytes(ByteBuf buf) {
        buf.writeLong(position.toLong());
        buf.writeByte(action);
        buf.writeInt(a); buf.writeInt(b); buf.writeInt(c); buf.writeInt(d);
        ByteBufUtils.writeUTF8String(buf, text);
    }

    public void handle(Supplier<Context> supplier) {
        Context context = supplier.get();
        EntityPlayerMP player = context.getSender();
        context.enqueueWork(() -> {
            if (player == null || !(player.openContainer instanceof ContainerPortalGunStation)) return;
            ContainerPortalGunStation container = (ContainerPortalGunStation) player.openContainer;
            PortalGunStationTileEntity station = container.station;
            if (station == null || !position.equals(station.getPos()) || !container.canInteractWith(player)) return;
            World world = player.world;
            if (world.getTileEntity(position) != station) return;

            switch (action) {
                case SELECT_SAVED:
                    station.selectSavedDestination(a);
                    break;
                case USE_CUSTOM:
                    station.configureCustomTarget(a, b, c, d);
                    break;
                case SAVE_CUSTOM_INPUTS:
                    station.saveCustomTargetFields(a, b, c, d);
                    break;
                case SET_GUN_NAME:
                    station.setInstalledGunName(text);
                    break;
                case SET_FREQUENCY:
                    station.setFrequencyFromText(text);
                    break;
                case TOGGLE_MODE:
                    station.toggleMode();
                    break;
                case TOGGLE_AIR:
                    station.toggleAirPlacement();
                    break;
                case TOGGLE_AUTO_CLOSE:
                    station.togglePortalAutoClose();
                    break;
                case SET_DURATION:
                    station.setDurationFromText(text);
                    break;
                case SET_INTERVAL:
                    station.setIntervalFromText(text);
                    break;
                case CLOSE_ALL:
                    station.closeAllPortals();
                    break;
                case EJECT:
                    station.ejectAndDrop(player);
                    break;
                case OPEN_PORTAL:
                    station.togglePortalSession();
                    break;
                default:
                    MeeCreepsMessages.sendBalloon(player, "UNKNOWN PORTAL GUN STATION COMMAND");
                    break;
            }
        });
        context.setPacketHandled(true);
    }
}
