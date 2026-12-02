package net.succ.solar_punk.compat.emi;

import com.simibubi.create.foundation.utility.CreateLang;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.succ.offbyonelib.util.EnergyFormat;
import net.succ.solar_punk.Config;
import net.succ.solar_punk.ModTags;
import net.succ.solar_punk.SolarPunk;
import net.succ.solar_punk.block.entity.custom.SolarPowerTowerBlockEntity;
import net.succ.solar_punk.compat.northstar.NorthstarCompat;
import net.succ.solar_punk.fluid.ModFluids;
import net.succ.solar_punk.item.ModItems;
import net.succ.solar_punk.recipe.CrystallizerRecipe;
import net.succ.solar_punk.recipe.EvaporatingRecipe;
import net.succ.solar_punk.recipe.FermentingRecipe;
import net.succ.solar_punk.recipe.ParticleAcceleratorRecipe;
import net.succ.solar_punk.recipe.SolarHeaterRecipe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The EMI pages, one class per JEI category with the same layout (see compat/jei). */
final class SolarPunkEmiRecipes {

    private static final String JEI = "jei." + SolarPunk.MODID + ".";

    static EmiStack fluid(Fluid fluid, long amount) {
        return EmiStack.of(fluid, amount);
    }

    static EmiStack fluid(FluidStack stack) {
        return EmiStack.of(stack.getFluid(), stack.getAmount());
    }

    // --- Solar Heater ---

    static final class SolarHeating extends SolarPunkEmiRecipe {
        private final EmiIngredient input;
        private final EmiStack result;

        SolarHeating(ResourceLocation id, SolarHeaterRecipe recipe) {
            super(SolarPunkEmiPlugin.SOLAR_HEATING, id, 100, 40, 28);
            input = EmiIngredient.of(recipe.ingredient());
            result = fluid(recipe.result());
            inputs = List.of(input);
            outputs = List.of(result);
        }

        @Override
        protected void addSlots(WidgetHolder widgets) {
            input(widgets, input, 5, 12);
            output(widgets, result, 61, 12);
        }
    }

    static final class Evaporating extends SolarPunkEmiRecipe {
        private final EmiStack input;
        private final EmiStack result;

        Evaporating(ResourceLocation id, EvaporatingRecipe recipe) {
            super(SolarPunkEmiPlugin.SOLAR_HEATING, id, 100, 40, 28);
            input = fluid(recipe.ingredient());
            result = EmiStack.of(recipe.result());
            inputs = List.of(input);
            outputs = List.of(result);
        }

        @Override
        protected void addSlots(WidgetHolder widgets) {
            input(widgets, input, 5, 12);
            output(widgets, result, 61, 12);
        }
    }

    // --- Solar Power Tower: one page per mode, for a full-width (3x3) tower ---

    static final class SolarPowerTower extends SolarPunkEmiRecipe {
        private static final int SHOWN_WIDTH = 3;
        private static final int OUTPUT = 1000;
        private final boolean steamMode;
        private final EmiStack water;
        private final EmiStack result;

        SolarPowerTower(boolean steamMode) {
            super(SolarPunkEmiPlugin.SOLAR_POWER_TOWER, synthetic("solar_power_tower/" + (steamMode ? "steam" : "molten_salt")), 100, 40, 28);
            this.steamMode = steamMode;
            water = fluid(Fluids.WATER, Math.round(SolarPowerTowerBlockEntity.waterPerMb(SHOWN_WIDTH, steamMode) * OUTPUT));
            result = fluid(steamMode ? ModFluids.STEAM_SOURCE.get() : ModFluids.MOLTEN_SALT_SOURCE.get(), OUTPUT);
            inputs = List.of(water);
            outputs = List.of(result);
        }

        @Override
        protected void addSlots(WidgetHolder widgets) {
            input(widgets, water, 5, 12).appendTooltip(Component.translatable(JEI + "solar_power_tower.water_note",
                    SHOWN_WIDTH, SHOWN_WIDTH, steamMode ? "0.5" : "1").withStyle(ChatFormatting.GOLD));
            output(widgets, result, 61, 12);
        }
    }

    // --- Fermentation Vat ---

    static final class Fermenting extends SolarPunkEmiRecipe {
        private final EmiIngredient input;
        private final EmiStack water;
        private final EmiStack result;

        Fermenting(ResourceLocation id, FermentingRecipe recipe) {
            super(SolarPunkEmiPlugin.FERMENTING, id, 110, 40, 50);
            input = EmiIngredient.of(recipe.ingredient());
            water = recipe.water() > 0 ? fluid(Fluids.WATER, recipe.water()) : EmiStack.EMPTY;
            result = fluid(recipe.result());
            inputs = water.isEmpty() ? List.of(input) : List.of(input, water);
            outputs = List.of(result);
        }

        @Override
        protected void addSlots(WidgetHolder widgets) {
            input(widgets, input, 5, 12);
            if (!water.isEmpty()) input(widgets, water, 26, 12);
            output(widgets, result, 83, 12);
        }
    }

    // --- Bioreactor: hardcoded, so one display-only page ---

    static final class Bioreactor extends SolarPunkEmiRecipe {
        private static final String KEY = JEI + "bioreactor.";
        private final EmiStack water;
        private final EmiIngredient seeds;
        private final EmiIngredient nutrient;
        private final EmiStack biomass;
        private final EmiStack oxygen;
        private final EmiStack culture;

        Bioreactor() {
            super(SolarPunkEmiPlugin.BIOREACTOR, synthetic("bioreactor"), 150, 62, 64);
            water = fluid(Fluids.WATER, Config.bioreactorCulturePerBiomass);
            seeds = EmiIngredient.of(Ingredient.of(ModTags.Items.ALGAE_SEEDS));
            int n = Config.bioreactorNutrientPerBiomass;
            nutrient = EmiIngredient.of(List.of(fluid(ModFluids.FERTILIZER_SOURCE.get(), n), fluid(ModFluids.RICH_FERTILIZER_SOURCE.get(), n)));
            biomass = EmiStack.of(ModItems.BIOMASS.get());
            oxygen = Config.bioreactorOxygenPerBiomass > 0 ? fluid(ModFluids.OXYGEN_SOURCE.get(), Config.bioreactorOxygenPerBiomass) : EmiStack.EMPTY;
            culture = fluid(ModFluids.ALGAE_CULTURE_SOURCE.get(), Config.bioreactorSeedMb);
            inputs = List.of(water, seeds, nutrient);
            outputs = oxygen.isEmpty() ? List.of(biomass, culture) : List.of(biomass, oxygen, culture);
        }

        @Override
        protected void addSlots(WidgetHolder widgets) {
            input(widgets, water, 5, 12);
            input(widgets, seeds, 24, 12).appendTooltip(Component.translatable(KEY + "seed_note").withStyle(ChatFormatting.GOLD));
            input(widgets, nutrient, 43, 12).appendTooltip(Component.translatable(KEY + "optional").withStyle(ChatFormatting.GOLD));
            output(widgets, biomass, 92, 12);
            if (!oxygen.isEmpty()) output(widgets, oxygen, 111, 12);
            output(widgets, culture, 130, 12).appendTooltip(Component.translatable(KEY + "culture_note").withStyle(ChatFormatting.GOLD));

            float perMinute = 1200f / Config.bioreactorTicksPerBiomass;
            int y = text(widgets, Component.translatable(KEY + "rate", String.format("%.1f", perMinute)), 5, 32);
            text(widgets, Component.translatable(KEY + "boost",
                    format(Config.bioreactorFertilizerBoost), format(Config.bioreactorRichFertilizerBoost)), 5, y);
        }

        private static String format(double boost) {
            return boost == Math.rint(boost) ? String.valueOf((int) boost) : String.valueOf(boost);
        }
    }

    // --- Crystallizer ---

    static final class Crystallizing extends SolarPunkEmiRecipe {
        private final EmiStack inputA;
        private final EmiStack inputB;
        private final EmiStack result;
        private final EmiStack bonus;
        private final EmiStack byproduct;
        private final int bonusPercent;

        Crystallizing(ResourceLocation id, CrystallizerRecipe recipe) {
            super(SolarPunkEmiPlugin.CRYSTALLIZING, id, 130, 40, 44);
            inputA = fluid(recipe.inputA());
            inputB = recipe.inputB().isEmpty() ? EmiStack.EMPTY : fluid(recipe.inputB());
            result = EmiStack.of(recipe.result());
            bonusPercent = Math.round(recipe.bonusChance() * 100);
            bonus = recipe.bonus().isEmpty() ? EmiStack.EMPTY : EmiStack.of(recipe.bonus()).setChance(recipe.bonusChance());
            byproduct = recipe.byproduct().isEmpty() ? EmiStack.EMPTY : fluid(recipe.byproduct());
            inputs = inputB.isEmpty() ? List.of(inputA) : List.of(inputA, inputB);
            List<EmiStack> out = new ArrayList<>(List.of(result));
            if (!bonus.isEmpty()) out.add(bonus);
            if (!byproduct.isEmpty()) out.add(byproduct);
            outputs = out;
        }

        @Override
        protected void addSlots(WidgetHolder widgets) {
            // A column with one slot sits level with the arrow; with two, they straddle it
            boolean twoInputs = !inputB.isEmpty();
            boolean twoOutputs = !byproduct.isEmpty();
            input(widgets, inputA, 5, twoInputs ? 4 : 13);
            if (twoInputs) input(widgets, inputB, 5, 22);
            output(widgets, result, 88, twoOutputs ? 4 : 13);
            if (!bonus.isEmpty())
                output(widgets, bonus, 107, twoOutputs ? 4 : 13)
                        .appendTooltip(Component.translatable(JEI + "chance", bonusPercent).withStyle(ChatFormatting.GOLD));
            if (twoOutputs) output(widgets, byproduct, 88, 22);
        }
    }

    // --- Particle Accelerator ---

    static final class ParticleAccelerator extends SolarPunkEmiRecipe {
        private static final int TEXT_Y = 62;
        private static final int CENTER_Y = 31;
        private final ParticleAcceleratorRecipe recipe;
        private final List<EmiIngredient> ingredients;
        private final EmiStack result;

        ParticleAccelerator(ResourceLocation id, ParticleAcceleratorRecipe recipe) {
            super(SolarPunkEmiPlugin.PARTICLE_ACCELERATOR, id, 160, 104, 66);
            this.recipe = recipe;
            ingredients = recipe.ingredients().stream()
                    .map(sized -> EmiIngredient.of(Arrays.stream(sized.getItems()).map(EmiStack::of).toList()))
                    .toList();
            result = EmiStack.of(recipe.result());
            inputs = ingredients;
            outputs = List.of(result);
        }

        @Override
        protected int arrowY() {
            return CENTER_Y - 9;
        }

        @Override
        protected void addSlots(WidgetHolder widgets) {
            int rows = Math.max(1, (ingredients.size() + 2) / 3);
            int top = CENTER_Y - rows * 9;
            for (int i = 0; i < ingredients.size(); i++)
                input(widgets, ingredients.get(i), 5 + (i % 3) * 18, top + (i / 3) * 18);
            output(widgets, result, 100, CENTER_Y - 9);

            String key = JEI + "particle_accelerator.";
            int y = text(widgets, Component.translatable(key + "diameter", recipe.minDiameter()), 5, TEXT_Y);
            y = text(widgets, Component.translatable(key + "stress", CreateLang.number(recipe.stress()).component()), 5, y);
            text(widgets, Component.translatable(key + "speed", recipe.minSpeed()), 5, y);
        }
    }

    // --- Electrolyzer: hardcoded, 1000 mB Water -> Hydrogen + Oxygen ---

    static final class Electrolysis extends SolarPunkEmiRecipe {
        private static final int WATER = 1000;
        private final EmiStack water = fluid(Fluids.WATER, WATER);
        private final EmiStack hydrogen = fluid(NorthstarCompat.electrolyzerHydrogen(), WATER);
        private final EmiStack oxygen = fluid(ModFluids.OXYGEN_SOURCE.get(), WATER / 2);

        Electrolysis() {
            super(SolarPunkEmiPlugin.ELECTROLYSIS, synthetic("electrolysis"), 110, 40, 28);
            inputs = List.of(water);
            outputs = List.of(hydrogen, oxygen);
        }

        @Override
        protected void addSlots(WidgetHolder widgets) {
            input(widgets, water, 5, 12);
            output(widgets, hydrogen, 61, 12);
            output(widgets, oxygen, 80, 12);
            long fe = (long) Config.electrolyzerFePerTick * WATER / Math.max(1, Config.electrolyzerWaterPerTick);
            text(widgets, Component.translatable(JEI + "energy_used", EnergyFormat.fe(fe)), 5, 31);
        }
    }

    // --- Fuel Cell stack: hardcoded, Hydrogen + Oxygen -> Water and FE ---

    static final class FuelCell extends SolarPunkEmiRecipe {
        private static final int HYDROGEN = 1000;
        private final EmiIngredient hydrogen;
        private final EmiStack oxygen = fluid(ModFluids.OXYGEN_SOURCE.get(), HYDROGEN / 2);
        private final EmiStack water = fluid(Fluids.WATER, HYDROGEN);

        FuelCell() {
            super(SolarPunkEmiPlugin.FUEL_CELL, synthetic("fuel_cell"), 110, 40, 47);
            // Northstar's Liquid Hydrogen burns too, when it's installed
            EmiStack ours = fluid(ModFluids.HYDROGEN_SOURCE.get(), HYDROGEN);
            hydrogen = NorthstarCompat.LIQUID_HYDROGEN != Fluids.EMPTY
                    ? EmiIngredient.of(List.of(ours, fluid(NorthstarCompat.LIQUID_HYDROGEN, HYDROGEN)))
                    : ours;
            inputs = List.of(hydrogen, oxygen);
            outputs = List.of(water);
        }

        @Override
        protected void addSlots(WidgetHolder widgets) {
            input(widgets, hydrogen, 5, 12);
            input(widgets, oxygen, 24, 12);
            output(widgets, water, 80, 12);
            long fe = (long) Config.fuelCellFePerTick * HYDROGEN / Math.max(1, Config.fuelCellHydrogenPerTick);
            text(widgets, Component.translatable(JEI + "energy_made", EnergyFormat.fe(fe)), 5, 31);
        }
    }

    // Display-only pages have no recipe id of their own; EMI's convention is a leading slash
    private static ResourceLocation synthetic(String path) {
        return ResourceLocation.fromNamespaceAndPath(SolarPunk.MODID, "/" + path);
    }

    private SolarPunkEmiRecipes() {}
}
