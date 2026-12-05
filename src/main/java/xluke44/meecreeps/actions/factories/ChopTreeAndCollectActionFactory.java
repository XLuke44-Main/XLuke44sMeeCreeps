package xluke44.meecreeps.actions.factories;

import xluke44.meecreeps.actions.workers.ChopTreeAndCollectActionWorker;
import xluke44.meecreeps.api.IActionFactory;
import xluke44.meecreeps.api.IActionWorker;
import xluke44.meecreeps.api.IWorkerHelper;
import net.minecraft.block.BlockLog;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public class ChopTreeAndCollectActionFactory implements IActionFactory {

    @Override
    public boolean isPossible(World world, BlockPos pos, EnumFacing side) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof BlockLog) {
            return true;
        }
        return false;
    }

    @Override
    public boolean isPossibleSecondary(World world, BlockPos pos, EnumFacing side) {
        return false;
    }

    @Nullable
    @Override
    public IActionWorker createWorker(@Nonnull IWorkerHelper helper) {
        return new ChopTreeAndCollectActionWorker(helper);
    }
}
