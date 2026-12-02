package net.succ.solar_punk.compat.mekanism;

import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.succ.solar_punk.block.entity.ModBlockEntities;
import net.succ.solar_punk.compat.northstar.NorthstarCompat;
import net.succ.solar_punk.fluid.ModFluids;
import org.jetbrains.annotations.Nullable;

/**
 * Mekanism keeps Hydrogen and Oxygen as chemicals, not fluids, so its Pressurized Tubes can't
 * reach the Electrolyzer or the Fuel Cell stack through their fluid handlers. This gives both a
 * Mekanism chemical handler that wraps the block's own sided fluid handler, so the sides work
 * the same (each Electrolyzer flange gives its own gas, the Fuel Cell gas port takes either),
 * and translates Mekanism's Hydrogen and Oxygen to ours 1:1 (1 mB = 1 unit). Tubes pull from
 * the Electrolyzer in Pull mode; Mekanism machines push into the Fuel Cell by themselves.
 *
 * <p>Compiled against Mekanism's API (compile-only); only call {@link #register} when
 * the mod is loaded, so the class never loads without Mekanism.
 */
public final class MekanismCompat {

    // Mekanism's own capability, looked up by name (BlockCapability.create returns the
    // instance Mekanism registered under the same name and type)
    private static final BlockCapability<IChemicalHandler, @Nullable Direction> CHEMICAL =
            BlockCapability.createSided(ResourceLocation.fromNamespaceAndPath("mekanism", "chemical_handler"), IChemicalHandler.class);

    private static final ResourceLocation HYDROGEN = ResourceLocation.fromNamespaceAndPath("mekanism", "hydrogen");
    private static final ResourceLocation OXYGEN = ResourceLocation.fromNamespaceAndPath("mekanism", "oxygen");

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CHEMICAL, ModBlockEntities.ELECTROLYZER.get(),
                (be, side) -> new FluidChemicalHandler(be.fluidHandler(side)));
        event.registerBlockEntity(CHEMICAL, ModBlockEntities.END_PLATE.get(),
                (be, side) -> new FluidChemicalHandler(be.fluidHandler(side)));
    }

    private static ChemicalStack toChemical(FluidStack fluid) {
        if (fluid.isEmpty()) return ChemicalStack.EMPTY;
        ResourceLocation id = NorthstarCompat.isHydrogen(fluid.getFluid()) ? HYDROGEN
                : fluid.getFluid().isSame(ModFluids.OXYGEN_SOURCE.get()) ? OXYGEN : null;
        if (id == null) return ChemicalStack.EMPTY;
        return MekanismAPI.CHEMICAL_REGISTRY.getHolder(id)
                .map(chemical -> new ChemicalStack(chemical, fluid.getAmount()))
                .orElse(ChemicalStack.EMPTY);
    }

    private static FluidStack toFluid(ChemicalStack chemical, long amount) {
        if (chemical.isEmpty() || amount <= 0) return FluidStack.EMPTY;
        Holder<Chemical> holder = chemical.getChemicalHolder();
        Fluid fluid = holder.is(HYDROGEN) ? ModFluids.HYDROGEN_SOURCE.get()
                : holder.is(OXYGEN) ? ModFluids.OXYGEN_SOURCE.get() : null;
        return fluid == null ? FluidStack.EMPTY : new FluidStack(fluid, (int) Math.min(amount, Integer.MAX_VALUE));
    }

    /** A Mekanism chemical view of a fluid handler, showing only its Hydrogen and Oxygen. */
    private record FluidChemicalHandler(@Nullable IFluidHandler fluids) implements IChemicalHandler {

        @Override
        public int getChemicalTanks() {
            return fluids == null ? 0 : fluids.getTanks();
        }

        @Override
        public ChemicalStack getChemicalInTank(int tank) {
            return fluids == null ? ChemicalStack.EMPTY : toChemical(fluids.getFluidInTank(tank));
        }

        // Only Mekanism's own internals set tanks directly; outside code goes through insert/extract
        @Override
        public void setChemicalInTank(int tank, ChemicalStack stack) {}

        @Override
        public long getChemicalTankCapacity(int tank) {
            return fluids == null ? 0 : fluids.getTankCapacity(tank);
        }

        @Override
        public boolean isValid(int tank, ChemicalStack stack) {
            FluidStack fluid = toFluid(stack, 1);
            return fluids != null && !fluid.isEmpty() && fluids.fill(fluid, FluidAction.SIMULATE) > 0;
        }

        // The fluid handlers pick the tank themselves, so the tank index is only a hint here
        @Override
        public ChemicalStack insertChemical(int tank, ChemicalStack stack, Action action) {
            FluidStack fluid = toFluid(stack, stack.getAmount());
            if (fluids == null || fluid.isEmpty()) return stack;
            int filled = fluids.fill(fluid, action.toFluidAction());
            return filled <= 0 ? stack : stack.copyWithAmount(stack.getAmount() - filled);
        }

        @Override
        public ChemicalStack extractChemical(int tank, long amount, Action action) {
            if (fluids == null || tank < 0 || tank >= fluids.getTanks()) return ChemicalStack.EMPTY;
            FluidStack inTank = fluids.getFluidInTank(tank);
            if (toChemical(inTank).isEmpty()) return ChemicalStack.EMPTY;
            FluidStack drained = fluids.drain(inTank.copyWithAmount((int) Math.min(amount, Integer.MAX_VALUE)),
                    action.toFluidAction());
            return toChemical(drained);
        }
    }

    private MekanismCompat() {}
}
