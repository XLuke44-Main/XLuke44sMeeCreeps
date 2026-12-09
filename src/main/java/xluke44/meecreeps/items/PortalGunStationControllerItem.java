package xluke44.meecreeps.items;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import xluke44.meecreeps.MeeCreeps;
import xluke44.meecreeps.blocks.PortalGunStationTileEntity;
import xluke44.meecreeps.blocks.PortalSpawnerBlock;
import xluke44.meecreeps.network.MeeCreepsMessages;
import xluke44.meecreeps.teleport.TeleportDestination;
import xluke44.meecreeps.teleport.TeleportationTools;

import javax.annotation.Nullable;
import java.util.UUID;

public class PortalGunStationControllerItem extends Item {
    private static final String TAG_DIMENSION = "stationDimension";
    private static final String TAG_POSITION = "stationPosition";
    private static final String TAG_ID_MOST = "stationIdMost";
    private static final String TAG_ID_LEAST = "stationIdLeast";

    public PortalGunStationControllerItem() {
        setRegistryName("portal_gun_station_caller");
        setUnlocalizedName(MeeCreeps.MODID + ".portal_gun_station_controller");
        setMaxStackSize(1);
        setCreativeTab(MeeCreeps.setup.getTab());
    }

    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side,
                                           float hitX, float hitY, float hitZ, EnumHand hand) {
        if (!(world.getTileEntity(pos) instanceof PortalGunStationTileEntity)) return EnumActionResult.PASS;
        if (world.isRemote) return EnumActionResult.SUCCESS;
        PortalGunStationTileEntity station = (PortalGunStationTileEntity) world.getTileEntity(pos);
        if (player.isSneaking()) {
            bind(player.getHeldItem(hand), world, pos, station);
            MeeCreepsMessages.sendBalloon(player, "PORTAL GUN STATION CONTROLLER BOUND");
        } else {

            requestActivation(player, player.getHeldItem(hand));
        }
        return EnumActionResult.SUCCESS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (!world.isRemote) requestActivation(player, held);
        return new ActionResult<>(EnumActionResult.SUCCESS, held);
    }

    private static void bind(ItemStack controller, World world, BlockPos pos, PortalGunStationTileEntity station) {
        if (controller == null || controller.isEmpty() || station == null || world == null || world.isRemote) return;
        NBTTagCompound tag = controller.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            controller.setTagCompound(tag);
        }
        UUID identity = station.getStationIdentity();
        tag.setInteger(TAG_DIMENSION, world.provider.getDimension());
        tag.setLong(TAG_POSITION, pos.toLong());
        tag.setLong(TAG_ID_MOST, identity.getMostSignificantBits());
        tag.setLong(TAG_ID_LEAST, identity.getLeastSignificantBits());
    }

    private static void requestActivation(EntityPlayer player, ItemStack controller) {
        if (player == null || controller == null || controller.isEmpty() || player.world == null || player.world.isRemote) return;
        NBTTagCompound tag = controller.getTagCompound();
        if (tag == null || !tag.hasKey(TAG_DIMENSION) || !tag.hasKey(TAG_POSITION)
                || !tag.hasKey(TAG_ID_MOST) || !tag.hasKey(TAG_ID_LEAST)) {
            MeeCreepsMessages.sendBalloon(player, "CONTROLLER IS NOT BOUND TO A PORTAL GUN STATION");
            return;
        }

        int dimension = tag.getInteger(TAG_DIMENSION);
        BlockPos stationPos = BlockPos.fromLong(tag.getLong(TAG_POSITION));
        UUID stationId = new UUID(tag.getLong(TAG_ID_MOST), tag.getLong(TAG_ID_LEAST));
        World stationWorld = DimensionManager.getWorld(dimension);
        if (stationWorld == null || !(stationWorld.getTileEntity(stationPos) instanceof PortalGunStationTileEntity)) {
            MeeCreepsMessages.sendBalloon(player, "BOUND PORTAL GUN STATION IS UNAVAILABLE");
            return;
        }
        PortalGunStationTileEntity station = (PortalGunStationTileEntity) stationWorld.getTileEntity(stationPos);
        if (!stationId.equals(station.getStationIdentity())) {
            MeeCreepsMessages.sendBalloon(player, "BOUND PORTAL GUN STATION HAS BEEN REPLACED - REBIND CONTROLLER");
            return;
        }

        if (station.isFiring()) {
            MeeCreepsMessages.sendBalloon(player, "PORTAL GUN STATION IS BUSY");
            return;
        }
        if (station.closeActiveSessionFromController()) {
            MeeCreepsMessages.sendBalloon(player, "PORTAL GUN STATION PORTAL CLOSING");
            return;
        }
        if (!station.hasPortalGun()) {
            MeeCreepsMessages.sendBalloon(player, "BOUND PORTAL GUN STATION HAS NO PORTAL GUN");
            return;
        }

        CapturedTarget target = captureTarget(player, station.isAirPlacementEnabled());
        if (target == null) {
            station.notifyControllerWarning("CONTROLLER COULD NOT FIND A SAFE DESTINATION");
            MeeCreepsMessages.sendBalloon(player, "NO SUITABLE CONTROLLER TARGET - ENABLE AIR PLACEMENT OR AIM AT A SURFACE");
            return;
        }
        if (!station.requestControllerActivation(player, target.destination, target.airPlacement)) {
            String warning = station.getVisibleWarning();
            MeeCreepsMessages.sendBalloon(player, warning.isEmpty()
                    ? "CONTROLLER REQUEST WAS REJECTED" : warning);
        } else {
            MeeCreepsMessages.sendBalloon(player, "PORTAL GUN STATION ACTIVATION REQUESTED");
        }
    }

    @Nullable
    private static CapturedTarget captureTarget(EntityPlayer player, boolean airPlacementEnabled) {
        World world = player.world;
        Vec3d start = player.getPositionEyes(1.0F);
        Vec3d look = player.getLook(1.0F);
        Vec3d end = start.add(look.scale(64.0D));
        RayTraceResult hit = world.rayTraceBlocks(start, end, false, true, false);
        int dimension = world.provider.getDimension();
        if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK && hit.getBlockPos() != null && hit.sideHit != null) {
            BlockPos hitPos = hit.getBlockPos();
            IBlockState state = world.getBlockState(hitPos);
            if (state.getBlock() instanceof PortalSpawnerBlock) {
                BlockPos lower = state.getValue(PortalSpawnerBlock.HALF) == PortalSpawnerBlock.Half.UPPER
                        ? hitPos.down() : hitPos;
                IBlockState lowerState = world.getBlockState(lower);
                if (lowerState.getBlock() instanceof PortalSpawnerBlock
                        && lowerState.getValue(PortalSpawnerBlock.HALF) == PortalSpawnerBlock.Half.LOWER) {
                    EnumFacing facing = lowerState.getValue(PortalSpawnerBlock.FACING);
                    TeleportDestination receiver = new TeleportDestination("CONTROLLER", dimension, lower, facing, false);
                    if (TeleportationTools.isAvailablePortalSpawnerReceiver(world, receiver)) {
                        return new CapturedTarget(receiver, false);
                    }
                }
            }
            BlockPos portalPos = hitPos.offset(hit.sideHit);
            if (TeleportationTools.isSuitableControllerSurface(world, portalPos, hit.sideHit)) {
                return new CapturedTarget(new TeleportDestination("CONTROLLER", dimension, portalPos, hit.sideHit, false), false);
            }
        }

        if (!airPlacementEnabled) return null;
        Vec3d destination = start.add(look.scale(3.0D));
        BlockPos targetPos = new BlockPos(Math.floor(destination.x), Math.floor(destination.y), Math.floor(destination.z));
        EnumFacing towardPlayer = facingFromVector(-look.x, -look.y, -look.z);
        return new CapturedTarget(new TeleportDestination("CONTROLLER", dimension, targetPos, towardPlayer, true), true);
    }

    private static EnumFacing facingFromVector(double x, double y, double z) {
        double ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z);
        if (ay >= ax && ay >= az) return y >= 0.0D ? EnumFacing.UP : EnumFacing.DOWN;
        if (ax >= az) return x >= 0.0D ? EnumFacing.EAST : EnumFacing.WEST;
        return z >= 0.0D ? EnumFacing.SOUTH : EnumFacing.NORTH;
    }

    @SideOnly(Side.CLIENT)
    public void initModel() {
        ModelLoader.setCustomModelResourceLocation(this, 0,
                new ModelResourceLocation(getRegistryName(), "inventory"));
    }

    private static final class CapturedTarget {
        private final TeleportDestination destination;
        private final boolean airPlacement;
        private CapturedTarget(TeleportDestination destination, boolean airPlacement) {
            this.destination = destination;
            this.airPlacement = airPlacement;
        }
    }
}
