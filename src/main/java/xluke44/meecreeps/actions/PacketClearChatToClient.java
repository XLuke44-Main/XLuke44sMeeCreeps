package xluke44.meecreeps.actions;

import io.netty.buffer.ByteBuf;
import mcjty.lib.thirteen.Context;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

import java.util.function.Supplier;

public class PacketClearChatToClient implements IMessage {

    public PacketClearChatToClient() {
    }

    public PacketClearChatToClient(ByteBuf buf) {
        fromBytes(buf);
    }

    @Override
    public void fromBytes(ByteBuf buf) {

    }

    @Override
    public void toBytes(ByteBuf buf) {

    }

    public void handle(Supplier<Context> supplier) {
        Context context = supplier.get();
        context.enqueueWork(ClientActionManager::clearChat);
        context.setPacketHandled(true);
    }
}
