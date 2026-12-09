package xluke44.meecreeps.actions.factories;

import xluke44.meecreeps.actions.workers.FollowAndLightupActionWorker;
import xluke44.meecreeps.api.IActionFactory;
import xluke44.meecreeps.api.IActionWorker;
import xluke44.meecreeps.api.IWorkerHelper;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nonnull;

public class FollowAndLightupActionFactory implements IActionFactory {

    @Override
    public boolean isPossible(World world, BlockPos pos, EnumFacing side) {
        return true;
    }

    @Override
    public boolean isPossibleSecondary(World world, BlockPos pos, EnumFacing side) {
        return false;
    }

    @Override
    public IActionWorker createWorker(@Nonnull IWorkerHelper helper) {
        return new FollowAndLightupActionWorker(helper);
    }
}
