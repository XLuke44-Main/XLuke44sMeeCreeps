package xluke44.meecreeps.blocks;

import xluke44.meecreeps.MeeCreeps;
import xluke44.meecreeps.items.PortalGunItem;
import xluke44.meecreeps.network.MeeCreepsMessages;
import xluke44.meecreeps.setup.GuiProxy;
import net.minecraft.block.Block;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;

public class PortalGunStationBlock extends Block {
    public enum StationState implements IStringSerializable {
        EMPTY("empty"), CONNECTED("connected"), UI("ui"), ACTIVE("active");
        private final String name;
        StationState(String name) { this.name = name; }
        @Override public String getName() { return name; }
    }

    public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
    public static final PropertyEnum<StationState> STATION_STATE = PropertyEnum.create("station_state", StationState.class);

    public PortalGunStationBlock() {
        super(Material.IRON);
        setRegistryName("portal_gun_station");
        setUnlocalizedName(MeeCreeps.MODID + ".portal_gun_station");
        setHardness(3.0F);
        setResistance(10.0F);
        setCreativeTab(MeeCreeps.setup.getTab());
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
                .withProperty(STATION_STATE, StationState.EMPTY));
    }

    @Override protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, STATION_STATE);
    }

    @Override public IBlockState getStateFromMeta(int meta) {
        EnumFacing facing;
        switch (meta & 3) {
            case 1: facing = EnumFacing.EAST; break;
            case 2: facing = EnumFacing.SOUTH; break;
            case 3: facing = EnumFacing.WEST; break;
            default: facing = EnumFacing.NORTH; break;
        }
        StationState state = StationState.values()[(meta >> 2) & 3];
        return getDefaultState().withProperty(FACING, facing).withProperty(STATION_STATE, state);
    }

    @Override public int getMetaFromState(IBlockState state) {
        int facing;
        switch (state.getValue(FACING)) {
            case EAST: facing = 1; break;
            case SOUTH: facing = 2; break;
            case WEST: facing = 3; break;
            default: facing = 0; break;
        }
        return facing | (state.getValue(STATION_STATE).ordinal() << 2);
    }

    @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side,
                                                       float hitX, float hitY, float hitZ, int meta,
                                                       EntityLivingBase placer) {

        EnumFacing facing = placer == null ? EnumFacing.NORTH : placer.getHorizontalFacing();
        return getDefaultState().withProperty(FACING, facing).withProperty(STATION_STATE, StationState.EMPTY);
    }

    @Override public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override public TileEntity createTileEntity(World world, IBlockState state) {
        return new PortalGunStationTileEntity();
    }

    @Override public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    @SideOnly(Side.CLIENT)
    @Override public BlockRenderLayer getBlockLayer() {

        return BlockRenderLayer.CUTOUT;
    }

    @Override public int getLightOpacity(IBlockState state, IBlockAccess world, BlockPos pos) { return 0; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullBlock(IBlockState state) { return false; }
    @Override public boolean isNormalCube(IBlockState state, IBlockAccess world, BlockPos pos) { return false; }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                               EntityPlayer player, EnumHand hand, EnumFacing side,
                                               float hitX, float hitY, float hitZ) {
        if (world.isRemote) return true;
        if (!(world.getTileEntity(pos) instanceof PortalGunStationTileEntity)) return true;
        PortalGunStationTileEntity station = (PortalGunStationTileEntity) world.getTileEntity(pos);
        ItemStack held = player.getHeldItem(hand);

        if (!station.hasPortalGun()) {
            if (!held.isEmpty() && held.getItem() instanceof PortalGunItem) {

                ItemStack inserted = held.copy();
                inserted.setCount(1);
                if (station.insertPortalGun(inserted) && station.hasPortalGun()) {
                    held.shrink(1);
                    if (held.isEmpty()) player.setHeldItem(hand, ItemStack.EMPTY);
                    player.inventory.markDirty();
                    player.inventoryContainer.detectAndSendChanges();
                } else {
                    MeeCreepsMessages.sendBalloon(player,
                            "PORTAL GUN INSERTION FAILED - THE GUN WAS NOT CONSUMED");
                }
            } else {
                MeeCreepsMessages.sendBalloon(player, "NO PORTAL GUN IS INSERTED");
            }
            return true;
        }

        station.setInterfaceOpen(true);
        player.openGui(MeeCreeps.instance, GuiProxy.GUI_PORTAL_GUN_STATION,
                world, pos.getX(), pos.getY(), pos.getZ());
        return true;
    }

    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote) {
            net.minecraft.tileentity.TileEntity tile = world.getTileEntity(pos);
            if (tile instanceof PortalGunStationTileEntity) {
                ((PortalGunStationTileEntity) tile).dropStoredItemsAndRelease();
            }
        }
        super.breakBlock(world, pos, state);
    }

    @SideOnly(Side.CLIENT)
    public void initModel() {

        Item item = Item.getItemFromBlock(this);
        ModelLoader.setCustomModelResourceLocation(item, 0,
                new ModelResourceLocation(getRegistryName(), "inventory"));
    }
}
