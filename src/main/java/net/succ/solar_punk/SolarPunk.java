package net.succ.solar_punk;

import net.succ.offbyonelib.solar.SolarSettings;
import net.succ.offbyonelib.solar.SolarHelper;
import net.succ.solar_punk.wire.ModWires;
import net.succ.solar_punk.block.custom.AcceleratorRing;
import net.succ.solar_punk.item.HeadwearDispenseBehavior;
import net.minecraft.world.level.block.DispenserBlock;
import net.succ.solar_punk.block.custom.StreetlampBlock;
import net.succ.solar_punk.block.entity.custom.StreetlampBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.api.stress.BlockStressValues.GeneratedRpm;
import net.minecraft.core.Direction;
import net.neoforged.bus.api.IEventBus;
import net.succ.solar_punk.datamap.ModDataMaps;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.succ.solar_punk.advancement.ModTriggers;
import net.succ.offbyonelib.util.GoggleLines;
import net.succ.solar_punk.block.ModBlocks;
import net.succ.solar_punk.block.custom.FuelCellBlock;
import net.succ.solar_punk.block.entity.ModBlockEntities;
import net.succ.solar_punk.block.entity.custom.FermentationVatBlockEntity;
import net.succ.solar_punk.block.entity.custom.BioreactorBlockEntity;
import net.succ.solar_punk.block.entity.custom.HeatBatteryBlockEntity;
import net.succ.solar_punk.block.entity.custom.TurbineRotorBlockEntity;
import net.succ.solar_punk.compat.computercraft.ComputerCraftCompat;
import net.succ.solar_punk.compat.mekanism.MekanismCompat;
import net.succ.solar_punk.datagen.DataGenerators;
import net.succ.solar_punk.display.ModDisplaySources;
import net.succ.solar_punk.fluid.ModFluidTypes;
import net.succ.solar_punk.fluid.ModFluids;
import net.succ.solar_punk.item.ModCreativeModeTabs;
import net.succ.solar_punk.item.ModDataComponents;
import net.succ.solar_punk.item.ModItems;
import net.succ.solar_punk.pollution.GlobalWarmingHandler;
import net.succ.solar_punk.recipe.ModRecipeTypes;
import net.succ.solar_punk.particle.ModParticles;
import net.succ.solar_punk.sound.ModSounds;
import net.succ.solar_punk.worldgen.ModBiomeModifierTypes;
import net.succ.solar_punk.worldgen.ModFeatures;
import net.succ.solar_punk.worldgen.structure.VillageHouses;
import net.succ.solar_punk.villager.ModVillagers;
import net.succ.solar_punk.worldgen.structure.village.ModStructures;

@Mod(SolarPunk.MODID)
public class SolarPunk {
    public static final String MODID = "solarpunk";

    // Goggle tank lines, labelled from create.solar_punk.tooltip.<key>
    public static final GoggleLines GOGGLES = new GoggleLines("create", "solar_punk.tooltip.");

    // Every sunlight check goes through this, with Solarpunk's dimension tags and config
    public static final SolarHelper SOLAR = new SolarHelper(new SolarSettings(
            ModTags.DimensionTypes.ALWAYS_SUNNY, ModTags.DimensionTypes.NO_WEATHER,
            () -> Config.sunAngle, () -> Config.spaceSolarMultiplier, () -> Config.spaceRealSun,
            () -> Config.sereneSeasonsEnabled,
            () -> Config.sereneSeasonsSummerMultiplier, () -> Config.sereneSeasonsWinterMultiplier));

    public SolarPunk(IEventBus modEventBus, ModContainer modContainer) {
        ModWires.init();
        ModFluidTypes.register(modEventBus);
        ModFluids.register(modEventBus);
        ModItems.register(modEventBus);
        ModDataComponents.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModCreativeModeTabs.register(modEventBus);
        ModRecipeTypes.register(modEventBus);
        ModSounds.register(modEventBus);
        ModParticles.register(modEventBus);
        ModFeatures.register(modEventBus);
        ModBiomeModifierTypes.register(modEventBus);
        ModTriggers.register(modEventBus);
        ModDisplaySources.register(modEventBus);
        ModVillagers.register(modEventBus);
        ModStructures.register(modEventBus);

        modEventBus.addListener(ModDataMaps::register);
        modEventBus.addListener(DataGenerators::gatherData);
        modEventBus.addListener(Config::onLoad);
        modEventBus.addListener(SolarPunk::registerCapabilities);
        modEventBus.addListener(SolarPunk::commonSetup);

        NeoForge.EVENT_BUS.addListener(GlobalWarmingHandler::onLevelTick);
        NeoForge.EVENT_BUS.addListener(VillageHouses::onServerAboutToStart);
        NeoForge.EVENT_BUS.addListener(ModVillagers::onVillagerTrades);

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // Optional mods: these classes are compiled against their APIs, so only touch them
        // (not even a static field) when the mod is present
        if (ModList.get().isLoaded("mekanism")) MekanismCompat.register(event);
        if (ModList.get().isLoaded("computercraft")) ComputerCraftCompat.register(event);

        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.SOLAR_HEATER.get(),
                (be, side) -> be.automationHandler
        );
        // Particle Accelerator Input: items through the cap, the opposite side and the top, so
        // one face can feed it while another pulls results out. Not through the pipe ends or
        // the shaft underneath (null side = internal access).
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.PARTICLE_ACCELERATOR_INPUT.get(),
                (be, side) -> {
                    if (side == null || side == Direction.UP) return be.capHandler;
                    Direction cap = AcceleratorRing.capSide(be.getBlockState());
                    return side == cap || side == cap.getOpposite() ? be.capHandler : null;
                }
        );
        // Top face intentionally blocked: a pipe there would block the sky check.
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.SOLAR_HEATER.get(),
                (be, side) -> side == Direction.UP ? null : be.combinedFluidHandler
        );
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                ModBlockEntities.BRASS_SOLAR_PANEL.get(),
                (be, side) -> be.energyStorage
        );
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                ModBlockEntities.SOLAR_SHINGLES.get(),
                (be, side) -> be.energyStorage
        );
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                ModBlockEntities.SOLAR_GLASS.get(),
                (be, side) -> be.energyStorage
        );
        // Either half of a Streetlamp takes FE into the lower half's buffer, so a Wire
        // Connector works on the lamp head too.
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, be, side) -> {
                    BlockPos lower = state.getValue(StreetlampBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
                    return level.getBlockEntity(lower) instanceof StreetlampBlockEntity lamp ? lamp.energyStorage : null;
                },
                ModBlocks.STREETLAMP.get()
        );
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                ModBlockEntities.GROW_LAMP.get(),
                (be, side) -> be.energyStorage
        );
        // Either End Plate of a Fuel Cell stack: FE out of any face, gas into one port, Water out
        // of the other (EndPlateBlock.gasSide/waterSide), all on the controlling plate's tanks.
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                ModBlockEntities.END_PLATE.get(),
                (be, side) -> be.energyStorage
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.END_PLATE.get(),
                (be, side) -> be.fluidHandler(side)
        );
        // Fuel Cells give the stack's FE out of any face, so a Wire Connector can go on a cell.
        event.registerBlock(
                Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, be, side) -> new FuelCellBlock.Energy(level, pos),
                ModBlocks.FUEL_CELL.get()
        );
        // Takes FE from every side.
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                ModBlockEntities.ELECTRIC_MOTOR.get(),
                (be, side) -> be.energyStorage
        );
        // FE in from every side. Fluids depend on the side: each flange gives out its own gas,
        // every other face takes Water.
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                ModBlockEntities.ELECTROLYZER.get(),
                (be, side) -> be.energyStorage
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.ELECTROLYZER.get(),
                (be, side) -> be.fluidHandler(side)
        );
        // Only on the face touching the block it's on.
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                ModBlockEntities.WIRE_CONNECTOR.get(),
                (be, side) -> side == null || side == be.back() ? be.energyStorage : null
        );
        // No sky check here (unlike the Solar Heater), so every face is open.
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.CRYSTALLIZER.get(),
                (be, side) -> be.itemHandler
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.CRYSTALLIZER.get(),
                (be, side) -> be.combinedFluidHandler
        );
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.FIREBOX_BOILER.get(),
                (be, side) -> be.automationHandler
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.FIREBOX_BOILER.get(),
                (be, side) -> be.combinedFluidHandler
        );
        // Geyser Well: only through its two pipe ports
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.GEYSER_WELL.get(),
                (be, side) -> be.fluidHandler(side)
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.HEAT_BATTERY.get(),
                (be, side) -> be.fluidTank
        );
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.FERMENTATION_VAT.get(),
                (be, side) -> {
                    FermentationVatBlockEntity ctrl = be.getControllerBE();
                    return ctrl != null ? ctrl.itemHandler : null;
                }
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.FERMENTATION_VAT.get(),
                (be, side) -> be.combinedFluidHandler
        );
        // Bioreactor: the glass takes Water or Algae Culture and gives culture (not through the
        // top, where a pipe would shade it); the Base takes Water, culture, nutrients and seeds
        // and gives Oxygen and Biomass. The Base's handlers find the tank above on every call,
        // since it can form, split or be replaced while the Base stays.
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.BIOREACTOR.get(),
                (be, side) -> side == Direction.UP ? null : be.tankFluidHandler
        );
        event.registerBlock(
                Capabilities.FluidHandler.BLOCK,
                (level, pos, state, be, side) -> side == Direction.UP ? null
                        : new BioreactorBlockEntity.FluidPort(() -> BioreactorBlockEntity.above(level, pos), true),
                ModBlocks.BIOREACTOR_BASE.get()
        );
        event.registerBlock(
                Capabilities.ItemHandler.BLOCK,
                (level, pos, state, be, side) -> side == Direction.UP ? null
                        : new BioreactorBlockEntity.ItemPort(() -> BioreactorBlockEntity.above(level, pos)),
                ModBlocks.BIOREACTOR_BASE.get()
        );
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.BIOMASS_GASIFIER.get(),
                (be, side) -> be.automationHandler
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.BIOMASS_GASIFIER.get(),
                (be, side) -> be.fluidHandler
        );
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.BIOFILTER.get(),
                (be, side) -> be.automationHandler
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.BIOFUEL_ENGINE.get(),
                (be, side) -> be.fluidHandler
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.SOLAR_POWER_TOWER.get(),
                (be, side) -> be.combinedFluidHandler
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.KINETIC_SPRINKLER.get(),
                (be, side) -> be.fluidTank
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.TURBINE_ROTOR.get(),
                (be, side) -> {
                    if (!be.isMaster) return null;
                    if (side == Direction.UP) return null; // shaft face
                    return be.combinedFluidHandler;
                }
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.TURBINE_CASING.get(),
                (be, side) -> be.getFluidHandler()
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.FUSION_REACTOR_CORE.get(),
                (be, side) -> be.combinedFluidHandler
        );
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.FUSION_REACTOR_CORE.get(),
                (be, side) -> be.itemHandler
        );
        // The Core itself is buried at dead center of the sealed Casing sphere and
        // unreachable by any pipe/hopper once the reactor is built - the direct Core
        // registrations above only ever matter mid-construction, before the shell
        // closes. Every exterior Casing block proxies through to the same tanks and slots.
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.FUSION_REACTOR_CASING.get(),
                (be, side) -> be.getFluidHandler()
        );
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.FUSION_REACTOR_CASING.get(),
                (be, side) -> be.getItemHandler()
        );
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            HeadwearDispenseBehavior headwear = new HeadwearDispenseBehavior();
            DispenserBlock.registerBehavior(ModBlocks.WIRE_CONNECTOR.get(), headwear);
            DispenserBlock.registerBehavior(ModBlocks.GROW_LAMP.get(), headwear);
            BoilerHeater.REGISTRY.register(ModBlocks.HEAT_BATTERY.get(), (level, pos, state) -> {
                if (!(level.getBlockEntity(pos) instanceof HeatBatteryBlockEntity be))
                    return BoilerHeater.NO_HEAT;
                return be.getHeatLevel();
            });

            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.HEAT_BATTERY.get(), ModDisplaySources.HEAT_BATTERY_CHARGE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.HEAT_BATTERY.get(), ModDisplaySources.HEAT_BATTERY_STATUS.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.KINETIC_BATTERY.get(), ModDisplaySources.KINETIC_BATTERY_CHARGE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.BIOREACTOR.get(), ModDisplaySources.BIOREACTOR_BIOMASS_RATE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.BIOREACTOR.get(), ModDisplaySources.BIOREACTOR_LIGHT.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.BIOREACTOR.get(), ModDisplaySources.BIOREACTOR_CULTURE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.ELECTRIC_MOTOR.get(), ModDisplaySources.ELECTRIC_MOTOR_CONSUMPTION.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.WIRE_CONNECTOR.get(), ModDisplaySources.WIRE_CONNECTOR_THROUGHPUT.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.SOLAR_POWER_TOWER.get(), ModDisplaySources.SOLAR_POWER_TOWER_EFFICIENCY.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.SOLAR_POWER_TOWER.get(), ModDisplaySources.SOLAR_POWER_TOWER_MIRROR_COUNT.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.SOLAR_POWER_TOWER.get(), ModDisplaySources.SOLAR_POWER_TOWER_GENERATION_RATE.get());
            // Registered on both the Core and its Casing shell - the Core is buried at dead
            // center and unreachable once the reactor is built (see FusionReactorCasingBlockEntity),
            // so the Casing registration is what actually matters post-construction.
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.FUSION_REACTOR_CORE.get(), ModDisplaySources.FUSION_REACTOR_LITHIUM_BUFFER.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.FUSION_REACTOR_CASING.get(), ModDisplaySources.FUSION_REACTOR_LITHIUM_BUFFER.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.FUSION_REACTOR_CORE.get(), ModDisplaySources.FUSION_REACTOR_TRITIUM_SUPPLY.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.FUSION_REACTOR_CASING.get(), ModDisplaySources.FUSION_REACTOR_TRITIUM_SUPPLY.get());
            // The rest are Casing-only (Casing and Casing Glass share this BE type) - read
            // from the outside of the shell, never the buried Core.
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.FUSION_REACTOR_CASING.get(), ModDisplaySources.FUSION_REACTOR_STATUS.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.FUSION_REACTOR_CASING.get(), ModDisplaySources.FUSION_REACTOR_STEAM_OUTPUT.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.FUSION_REACTOR_CASING.get(), ModDisplaySources.FUSION_REACTOR_THROTTLE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.FUSION_REACTOR_CASING.get(), ModDisplaySources.FUSION_REACTOR_DEUTERIUM.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.FUSION_REACTOR_CASING.get(), ModDisplaySources.FUSION_REACTOR_STEAM_TANK.get());

            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.ANDESITE_SOLAR_PANEL.get(), ModDisplaySources.SOLAR_PANEL_SUN_ANGLE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.ANDESITE_SOLAR_PANEL.get(), ModDisplaySources.SOLAR_PANEL_SUN_OFFSET.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.BRASS_SOLAR_PANEL.get(), ModDisplaySources.SOLAR_PANEL_SUN_ANGLE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.BRASS_SOLAR_PANEL.get(), ModDisplaySources.SOLAR_PANEL_SUN_OFFSET.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.ANDESITE_SOLAR_PANEL.get(), ModDisplaySources.SOLAR_PANEL_SUN_EXPOSURE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.BRASS_SOLAR_PANEL.get(), ModDisplaySources.SOLAR_PANEL_SUN_EXPOSURE.get());

            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.BIOFILTER.get(), ModDisplaySources.BIOFILTER_POLLUTION.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.BIOFILTER.get(), ModDisplaySources.BIOFILTER_POLLUTION_LEVEL.get());

            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.PARTICLE_ACCELERATOR_INPUT.get(), ModDisplaySources.PARTICLE_ACCELERATOR_STATUS.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.PARTICLE_ACCELERATOR_INPUT.get(), ModDisplaySources.PARTICLE_ACCELERATOR_RECIPE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.PARTICLE_ACCELERATOR_INPUT.get(), ModDisplaySources.PARTICLE_ACCELERATOR_PROGRESS.get());

            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.GREENHOUSE_CONTROLLER.get(), ModDisplaySources.GREENHOUSE_STATUS.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.GREENHOUSE_CONTROLLER.get(), ModDisplaySources.GREENHOUSE_PLANT_COUNT.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.GREENHOUSE_CONTROLLER.get(), ModDisplaySources.GREENHOUSE_GROWTH.get());

            // Generators: capacity and generated RPM for stress tooltips
            BlockStressValues.CAPACITIES.register(ModBlocks.ANDESITE_SOLAR_PANEL.get(),
                () -> (double) Config.andesiteNoonSu);
            BlockStressValues.RPM.register(ModBlocks.ANDESITE_SOLAR_PANEL.get(),
                new GeneratedRpm(Config.andesiteNoonRpm, true));

            BlockStressValues.CAPACITIES.register(ModBlocks.BIOMASS_GASIFIER.get(),
                () -> (double) Config.gasifierSu);
            BlockStressValues.RPM.register(ModBlocks.BIOMASS_GASIFIER.get(),
                new GeneratedRpm(Config.gasifierRpm, false));

            BlockStressValues.CAPACITIES.register(ModBlocks.BIOFUEL_ENGINE.get(),
                () -> (double) Config.biofuelEngineSu);
            BlockStressValues.RPM.register(ModBlocks.BIOFUEL_ENGINE.get(),
                new GeneratedRpm(Config.biofuelEngineRpm, false));

            BlockStressValues.CAPACITIES.register(ModBlocks.ELECTRIC_MOTOR.get(),
                () -> (double) Config.motorSu);
            BlockStressValues.RPM.register(ModBlocks.ELECTRIC_MOTOR.get(),
                new GeneratedRpm(Config.motorMaxRpm, true));

            BlockStressValues.CAPACITIES.register(ModBlocks.GEYSER_CAP.get(),
                () -> (double) Config.geyserCapSu);
            BlockStressValues.RPM.register(ModBlocks.GEYSER_CAP.get(),
                new GeneratedRpm(Config.geyserCapRpm, false));

            BlockStressValues.CAPACITIES.register(ModBlocks.KINETIC_BATTERY.get(),
                () -> (double) Config.kineticBatterySu);
            BlockStressValues.RPM.register(ModBlocks.KINETIC_BATTERY.get(),
                new GeneratedRpm(Config.kineticBatteryRpm, false));

            BlockStressValues.CAPACITIES.register(ModBlocks.TURBINE_ROTOR.get(),
                () -> (double) Config.turbineSuPerLayer * TurbineRotorBlockEntity.MAX_LAYERS);
            BlockStressValues.RPM.register(ModBlocks.TURBINE_ROTOR.get(),
                new GeneratedRpm(Config.turbineMaxRpm, false));

            // Consumer: stress impact for tooltip
            BlockStressValues.IMPACTS.register(ModBlocks.BIOFILTER.get(),
                () -> (double) Config.biofilterSu);
        });
    }
}
