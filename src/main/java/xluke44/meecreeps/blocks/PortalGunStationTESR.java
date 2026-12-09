package xluke44.meecreeps.blocks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public class PortalGunStationTESR extends TileEntitySpecialRenderer<PortalGunStationTileEntity> {

    private static final double ITEM_OFFSET_X = 13.0D / 16.0D;
    private static final double ITEM_OFFSET_Y = 4.0D / 16.0D;
    private static final double ITEM_OFFSET_Z = 8.0D / 16.0D;

    @Override
    public void render(PortalGunStationTileEntity station, double x, double y, double z,
                       float partialTicks, int destroyStage, float alpha) {
        if (station == null || station.getWorld() == null || station.isInvalid()) {
            return;
        }

        ItemStack installedGun = station.getInstalledGun();
        if (installedGun.isEmpty()) {
            return;
        }

        IBlockState state = station.getWorld().getBlockState(station.getPos());
        if (!(state.getBlock() instanceof PortalGunStationBlock)) {
            return;
        }

        EnumFacing facing = state.getValue(PortalGunStationBlock.FACING);
        float yaw = getYawForFacing(facing);

        GlStateManager.pushAttrib();
        GlStateManager.pushMatrix();
        try {

            GlStateManager.translate(x + 0.5D, y + 0.5D, z + 0.5D);
            GlStateManager.rotate(yaw, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(-0.5D, -0.5D, -0.5D);

            GlStateManager.translate(ITEM_OFFSET_X, ITEM_OFFSET_Y, ITEM_OFFSET_Z);

            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            RenderHelper.enableStandardItemLighting();
            GlStateManager.enableLighting();
            GlStateManager.enableDepth();
            GlStateManager.enableRescaleNormal();
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);

            Minecraft.getMinecraft().getRenderItem().renderItem(
                    installedGun, ItemCameraTransforms.TransformType.NONE);
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.popAttrib();
        }
    }

    private static float getYawForFacing(EnumFacing facing) {
        switch (facing) {
            case EAST: return 270.0F;
            case SOUTH: return 180.0F;
            case WEST: return 90.0F;
            case NORTH:
            default: return 0.0F;
        }
    }

    public static void register() {
        ClientRegistry.bindTileEntitySpecialRenderer(
                PortalGunStationTileEntity.class, new PortalGunStationTESR());
    }
}
