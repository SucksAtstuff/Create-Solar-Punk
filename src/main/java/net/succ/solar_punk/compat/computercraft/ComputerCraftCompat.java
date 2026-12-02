package net.succ.solar_punk.compat.computercraft;

import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.succ.solar_punk.Config;
import net.succ.solar_punk.block.custom.KineticBatteryBlock;
import net.succ.solar_punk.block.entity.ModBlockEntities;
import net.succ.solar_punk.block.entity.custom.FusionReactorCoreBlockEntity;
import net.succ.solar_punk.block.entity.custom.HeatBatteryBlockEntity;
import net.succ.solar_punk.block.entity.custom.KineticBatteryBlockEntity;
import net.succ.solar_punk.block.entity.custom.SolarPowerTowerBlockEntity;
import net.succ.solar_punk.block.entity.custom.TurbineRotorBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Function;

/**
 * CC: Tweaked peripherals for the big machines, read-only, with the same numbers as their
 * goggles and Display Link sources. Tanks and FE are left to CC's own generic fluid_storage
 * and energy_storage peripherals, which already work on any block with those capabilities;
 * these add what only the machine knows (formed, status, efficiency, rates).
 *
 * <p>Compiled against CC: Tweaked's API (compile-only); only call {@link #register} when
 * the mod is loaded, so the class never loads without it.
 */
public final class ComputerCraftCompat {

    private static final MachinePeripheral.Methods<TurbineRotorBlockEntity> TURBINE = new MachinePeripheral.Methods<TurbineRotorBlockEntity>()
            .add("isFormed", t -> t.structureValid)
            .add("getHeight", t -> t.turbineHeight)
            .add("getBladeCount", t -> t.andesiteBladeCount + t.brassBladeCount)
            .add("getEfficiency", TurbineRotorBlockEntity::getBladeEfficiency)
            .add("getSteamSupply", TurbineRotorBlockEntity::getSteamSupply)
            .add("getSpeed", t -> t.getSpeed())
            .add("getStressCapacity", TurbineRotorBlockEntity::getStressCapacity)
            .add("getFuel", t -> t.steamTank.getFluidAmount())
            .add("getFuelCapacity", t -> t.steamTank.getCapacity())
            .add("getFuelName", t -> fluidName(t.steamTank))
            .add("getWater", t -> t.condensateTank.getFluidAmount())
            .add("getWaterCapacity", t -> t.condensateTank.getCapacity())
            .add("isWaterFull", TurbineRotorBlockEntity::condensateFull);

    private static final MachinePeripheral.Methods<FusionReactorCoreBlockEntity> REACTOR = new MachinePeripheral.Methods<FusionReactorCoreBlockEntity>()
            .add("isFormed", c -> c.getStatus() != FusionReactorCoreBlockEntity.Status.INCOMPLETE)
            .add("getStatus", c -> c.getStatus().name().toLowerCase(Locale.ROOT))
            .add("isRunning", c -> c.getStatus() == FusionReactorCoreBlockEntity.Status.RUNNING)
            .add("getThrottle", c -> c.getThrottlePercent() / 100.0)
            .add("getBlanketEfficiency", c -> c.blanketEfficiency)
            .add("getSteamOutput", c -> c.steamOutputPerTick * 20)
            .add("getSteam", c -> c.steamTank.getFluidAmount())
            .add("getSteamCapacity", c -> c.steamTank.getCapacity())
            .add("getDeuterium", c -> c.deuteriumTank.getFluidAmount())
            .add("getDeuteriumCapacity", c -> c.deuteriumTank.getCapacity())
            .add("getLithiumSupply", FusionReactorCoreBlockEntity::getLithiumSupplyMb)
            .add("getTritiumSupply", FusionReactorCoreBlockEntity::getTritiumSupplyMb);

    private static final MachinePeripheral.Methods<SolarPowerTowerBlockEntity> TOWER = new MachinePeripheral.Methods<SolarPowerTowerBlockEntity>()
            .add("isFormed", t -> true)
            .add("getMode", t -> t.steamMode ? "steam" : "molten_salt")
            .add("getMirrorCount", SolarPowerTowerBlockEntity::getMirrorCount)
            .add("getEfficiency", SolarPowerTowerBlockEntity::getEfficiency)
            .add("getGenerationRate", t -> t.getGenerationRate() * 20)
            .add("getWater", t -> t.waterTank.getFluidAmount())
            .add("getWaterCapacity", t -> t.waterTank.getCapacity())
            .add("getOutput", t -> output(t).getFluidAmount())
            .add("getOutputCapacity", t -> output(t).getCapacity());

    private static final MachinePeripheral.Methods<HeatBatteryBlockEntity> HEAT_BATTERY = new MachinePeripheral.Methods<HeatBatteryBlockEntity>()
            .add("getHeat", HeatBatteryBlockEntity::getHeatStored)
            .add("getMaxHeat", b -> Config.heatBatteryMaxHeat)
            .add("getCharge", b -> b.getHeatStored() / (double) Config.heatBatteryMaxHeat)
            .add("getHeatLevel", b -> switch (b.getHeatLevel()) {
                case 2 -> "superheated";
                case 1 -> "heated";
                default -> "none";
            })
            .add("getFluid", b -> b.fluidTank.getFluidAmount())
            .add("getFluidCapacity", b -> b.fluidTank.getCapacity());

    private static final MachinePeripheral.Methods<KineticBatteryBlockEntity> KINETIC_BATTERY = new MachinePeripheral.Methods<KineticBatteryBlockEntity>()
            .add("getCharge", b -> b.getChargeLevel() / (double) Config.kineticBatteryMaxCharge)
            .add("getStoredCharge", KineticBatteryBlockEntity::getChargeLevel)
            .add("getMaxCharge", b -> Config.kineticBatteryMaxCharge)
            .add("isDischarging", b -> b.getBlockState().getOptionalValue(KineticBatteryBlock.LIT).orElse(false))
            .add("getSpeed", b -> b.getSpeed());

    public static void register(RegisterCapabilitiesEvent event) {
        BlockCapability<IPeripheral, @Nullable Direction> cap = PeripheralCapability.get();
        peripheral(event, cap, ModBlockEntities.TURBINE_ROTOR.get(), "steam_turbine", TurbineRotorBlockEntity::findMaster, TURBINE);
        peripheral(event, cap, ModBlockEntities.TURBINE_CASING.get(), "steam_turbine", c -> c.findMaster(), TURBINE);
        peripheral(event, cap, ModBlockEntities.FUSION_REACTOR_CORE.get(), "fusion_reactor", c -> c, REACTOR);
        peripheral(event, cap, ModBlockEntities.FUSION_REACTOR_CASING.get(), "fusion_reactor", c -> c.core(), REACTOR);
        peripheral(event, cap, ModBlockEntities.SOLAR_POWER_TOWER.get(), "solar_power_tower", t -> t.getControllerBE(), TOWER);
        peripheral(event, cap, ModBlockEntities.HEAT_BATTERY.get(), "heat_battery", b -> b, HEAT_BATTERY);
        peripheral(event, cap, ModBlockEntities.KINETIC_BATTERY.get(), "kinetic_battery", b -> b, KINETIC_BATTERY);
    }

    // Peripheral types are "solarpunk_<machine>", like other mods' "<mod>_<block>"
    private static <B extends BlockEntity, T> void peripheral(RegisterCapabilitiesEvent event,
                                                              BlockCapability<IPeripheral, @Nullable Direction> cap,
                                                              BlockEntityType<B> type, String name,
                                                              Function<B, @Nullable T> target,
                                                              MachinePeripheral.Methods<T> methods) {
        String peripheralType = "solarpunk_" + name;
        event.registerBlockEntity(cap, type, (be, side) -> new MachinePeripheral<>(peripheralType, be, target, methods));
    }

    private static FluidTank output(SolarPowerTowerBlockEntity tower) {
        return tower.steamMode ? tower.steamTank : tower.saltTank;
    }

    @Nullable
    private static String fluidName(FluidTank tank) {
        return tank.isEmpty() ? null : BuiltInRegistries.FLUID.getKey(tank.getFluid().getFluid()).toString();
    }

    private ComputerCraftCompat() {}
}
