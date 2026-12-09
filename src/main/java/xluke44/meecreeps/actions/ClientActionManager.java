package xluke44.meecreeps.actions;

import xluke44.meecreeps.MeeCreeps;
import xluke44.meecreeps.render.BalloonRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.UUID;

public class ClientActionManager {

    public static ActionOptions lastOptions = null;

    public static void showActionOptions(ActionOptions options, int guiid) {
        EntityPlayer player = MeeCreeps.proxy.getClientPlayer();
        World worldIn = MeeCreeps.proxy.getClientWorld();
        BlockPos pos = options.getTargetPos();
        lastOptions = options;
        player.openGui(MeeCreeps.instance, guiid, worldIn, pos.getX(), pos.getY(), pos.getZ());
    }

    public static void showConfirmation(String message, UUID token, String... parameters) {
        String translated = I18n.format(message, (Object[]) parameters);
        BalloonRenderer.addConfirmation(translated, token);
    }

    public static void showProblem(String message, String... parameters) {
        String translated = I18n.format(message, (Object[]) parameters);
        BalloonRenderer.addMessage(translated);
    }

    public static void clearChat() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.ingameGUI != null) {

            minecraft.ingameGUI.getChatGUI().clearChatMessages(false);
        }
    }
}
