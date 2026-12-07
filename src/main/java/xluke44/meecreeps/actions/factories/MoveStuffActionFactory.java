package xluke44.meecreeps.actions.factories;

import xluke44.meecreeps.actions.workers.MoveStuffActionWorker;
import xluke44.meecreeps.api.IActionFactory;
import xluke44.meecreeps.api.IActionWorker;
import xluke44.meecreeps.api.IWorkerHelper;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nonnull;

public class MoveStuffActionFactory implements IActionFactory {

    @Override
    public boolean isPossible(World world, BlockPos pos, EnumFacing side) {
        if (world.getTileEntity(pos) == null) {
            return false;
        }
        return true;
    }

    @Override
    public boolean isPossibleSecondary(World world, BlockPos pos, EnumFacing side) {
        return false;
    }

    @Override
    public IActionWorker createWorker(@Nonnull IWorkerHelper helper) {
        return new MoveStuffActionWorker(helper);
    }
}
