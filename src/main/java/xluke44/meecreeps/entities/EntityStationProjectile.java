package xluke44.meecreeps.entities;

import xluke44.meecreeps.blocks.PortalGunStationTileEntity;
import xluke44.meecreeps.items.TransportSolutionType;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.UUID;

public class EntityStationProjectile extends EntityThrowable {
    private static final DataParameter<Integer> PORTAL_SOLUTION =
            EntityDataManager.createKey(EntityStationProjectile.class, DataSerializers.VARINT);

    private int maximumLifetime = 10;
    private int ageTicks;
    private BlockPos stationPos;
    private UUID stationIdentity;
    private long firingStartTick;
    private boolean airPlacementEnabled;
    private double originX;
    private double originZ;
    private boolean originInitialized;
    private boolean airPlacementAttempted;
    private boolean resultReported;

    public EntityStationProjectile(World worldIn) {
        super(worldIn);
    }

    public EntityStationProjectile(World worldIn, double x, double y, double z) {
        super(worldIn, x, y, z);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(PORTAL_SOLUTION, TransportSolutionType.INTERDIMENSIONAL.getId());
    }

    public void setTransportSolutionType(TransportSolutionType type) {
        TransportSolutionType safeType = type == null
                ? TransportSolutionType.INTERDIMENSIONAL : type;
        dataManager.set(PORTAL_SOLUTION, safeType.getId());
    }

    public TransportSolutionType getTransportSolutionType() {
        return TransportSolutionType.fromId(dataManager.get(PORTAL_SOLUTION));
    }

    public void setMaximumLifetime(int ticks) {
        maximumLifetime = Math.max(1, Math.min(80, ticks));
    }

    public void setStation(BlockPos stationPos, UUID stationIdentity, long firingStartTick) {
        this.stationPos = stationPos;
        this.stationIdentity = stationIdentity;
        this.firingStartTick = firingStartTick;
    }

    public BlockPos getStationPos() {
        return stationPos;
    }

    public UUID getStationIdentity() {
        return stationIdentity;
    }

    public long getFiringStartTick() {
        return firingStartTick;
    }

    public void setAirPlacementEnabled(boolean enabled) {
        airPlacementEnabled = enabled;
    }

    public void setOrigin(double x, double z) {
        originX = x;
        originZ = z;
        originInitialized = true;
    }

    @Override
    protected float getGravityVelocity() {
        return 0.0F;
    }

    @Override
    public void onUpdate() {
        if (world == null) {
            setDead();
            return;
        }

        if (world.isRemote) {
            super.onUpdate();
            return;
        }

        if (isDead) return;

        try {
            ageTicks++;
            if (!originInitialized) {
                originX = posX;
                originZ = posZ;
                originInitialized = true;
            }

            Vec3d start = new Vec3d(posX, posY, posZ);
            Vec3d end = new Vec3d(posX + motionX, posY + motionY, posZ + motionZ);
            RayTraceResult hit = world.rayTraceBlocks(start, end, false, true, false);

            if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) {
                setPosition(hit.hitVec.x, hit.hitVec.y, hit.hitVec.z);
                onImpact(hit);
                return;
            }

            setPosition(end.x, end.y, end.z);

            if (airPlacementEnabled && hasReachedAirPlacementDistance()) {
                BlockPos airPosition = new BlockPos(posX, posY, posZ);
                airPlacementAttempted = true;
                if (reportAirPlacement(airPosition, getAirPortalSide())) {
                    setDead();
                    return;
                }
            }

            motionX *= 0.99D;
            motionY *= 0.99D;
            motionZ *= 0.99D;
            motionY -= getGravityVelocity();

            if (motionX * motionX + motionZ * motionZ > 1.0E-7D) {
                rotationYaw = (float) (Math.atan2(motionX, motionZ) * 180.0D / Math.PI);
                double horizontal = Math.sqrt(motionX * motionX + motionZ * motionZ);
                rotationPitch = (float) (Math.atan2(motionY, horizontal) * 180.0D / Math.PI);
            }

            if (ageTicks >= maximumLifetime) {
                if (airPlacementEnabled) {
                    if (!airPlacementAttempted) {
                        airPlacementAttempted = true;
                        reportAirPlacement(new BlockPos(posX, posY, posZ), getAirPortalSide());
                    }
                    finishAirPlacement();
                } else {
                    reportMissed();
                }
                setDead();
            }
        } catch (Throwable t) {
            if (airPlacementEnabled) {
                if (!airPlacementAttempted) {
                    airPlacementAttempted = true;
                    reportAirPlacement(new BlockPos(posX, posY, posZ), getAirPortalSide());
                }
                finishAirPlacement();
            } else {
                reportMissed();
            }
            setDead();
        }
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        if (world == null || resultReported) {
            setDead();
            return;
        }
        if (world.isRemote) {
            setDead();
            return;
        }

        try {
            if (result != null && result.typeOfHit == RayTraceResult.Type.BLOCK
                    && result.getBlockPos() != null && result.sideHit != null) {
                PortalGunStationTileEntity station = getOwningStation();
                if (station != null) {
                    resultReported = true;
                    station.onStationProjectileImpact(this, result);
                }
            } else {
                reportMissed();
            }
        } finally {
            setDead();
        }
    }

    private boolean reportAirPlacement(BlockPos position, EnumFacing side) {
        if (resultReported) return true;
        PortalGunStationTileEntity station = getOwningStation();
        if (station == null) {
            reportMissed();
            return true;
        }
        boolean finished = station.onStationProjectileAirPlacement(this, position, side);
        if (finished) resultReported = true;
        return finished;
    }

    private void finishAirPlacement() {
        PortalGunStationTileEntity station = getOwningStation();
        if (station != null) {
            station.onStationProjectileAirPlacementExhausted(this);
        }
    }

    private void reportMissed() {
        if (resultReported) return;
        resultReported = true;
        PortalGunStationTileEntity station = getOwningStation();
        if (station != null) {
            station.onStationProjectileMissed(this);
        }
    }

    private PortalGunStationTileEntity getOwningStation() {
        if (world == null || stationPos == null || stationIdentity == null) return null;
        net.minecraft.tileentity.TileEntity tile = world.getTileEntity(stationPos);
        if (!(tile instanceof PortalGunStationTileEntity)) return null;
        PortalGunStationTileEntity station = (PortalGunStationTileEntity) tile;
        return stationIdentity.equals(station.getStationIdentity()) ? station : null;
    }

    private boolean hasReachedAirPlacementDistance() {
        double dx = posX - originX;
        double dz = posZ - originZ;
        return dx * dx + dz * dz >= 9.0D;
    }

    private EnumFacing getAirPortalSide() {
        if (Math.abs(motionX) >= Math.abs(motionZ)) {
            return motionX >= 0.0D ? EnumFacing.WEST : EnumFacing.EAST;
        }
        return motionZ >= 0.0D ? EnumFacing.NORTH : EnumFacing.SOUTH;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setInteger("maximumLifetime", maximumLifetime);
        compound.setInteger("ageTicks", ageTicks);
        compound.setBoolean("airPlacementEnabled", airPlacementEnabled);
        compound.setDouble("originX", originX);
        compound.setDouble("originZ", originZ);
        compound.setBoolean("originInitialized", originInitialized);
        compound.setBoolean("airPlacementAttempted", airPlacementAttempted);
        compound.setLong("firingStartTick", firingStartTick);
        if (stationPos != null) compound.setLong("stationPos", stationPos.toLong());
        if (stationIdentity != null) compound.setUniqueId("stationIdentity", stationIdentity);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        maximumLifetime = Math.max(1, Math.min(80,
                compound.hasKey("maximumLifetime") ? compound.getInteger("maximumLifetime") : 10));
        ageTicks = Math.max(0, compound.getInteger("ageTicks"));
        airPlacementEnabled = compound.getBoolean("airPlacementEnabled");
        originX = compound.getDouble("originX");
        originZ = compound.getDouble("originZ");
        originInitialized = compound.getBoolean("originInitialized");
        airPlacementAttempted = compound.getBoolean("airPlacementAttempted");
        firingStartTick = compound.getLong("firingStartTick");
        stationPos = compound.hasKey("stationPos") ? BlockPos.fromLong(compound.getLong("stationPos")) : null;
        stationIdentity = compound.hasUniqueId("stationIdentity")
                ? compound.getUniqueId("stationIdentity") : null;
    }
}
