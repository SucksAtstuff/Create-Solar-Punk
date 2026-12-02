package net.succ.solar_punk.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ItemLike;
import net.succ.solar_punk.SolarPunk;
import net.succ.solar_punk.block.ModBlocks;
import net.succ.solar_punk.recipe.ModRecipeTypes;

/**
 * Native EMI pages for every JEI category (compat/jei), with the same layouts. The category
 * ids match the JEI recipe types, so when JEI is installed too, EMI's JEI bridge skips our JEI
 * categories instead of showing them twice. Titles reuse the JEI lang keys. EMI only loads
 * this class when it's installed.
 */
@EmiEntrypoint
public class SolarPunkEmiPlugin implements EmiPlugin {

    static final EmiRecipeCategory SOLAR_HEATING = category("solar_heating", ModBlocks.SOLAR_HEATER.get());
    static final EmiRecipeCategory SOLAR_POWER_TOWER = category("solar_power_tower", ModBlocks.SOLAR_POWER_TOWER.get());
    static final EmiRecipeCategory FERMENTING = category("fermentation_vat", ModBlocks.FERMENTATION_VAT.get());
    static final EmiRecipeCategory BIOREACTOR = category("bioreactor", ModBlocks.BIOREACTOR.get());
    static final EmiRecipeCategory CRYSTALLIZING = category("crystallizing", ModBlocks.CRYSTALLIZER.get());
    static final EmiRecipeCategory PARTICLE_ACCELERATOR = category("particle_accelerator", ModBlocks.PARTICLE_ACCELERATOR_INPUT.get());
    static final EmiRecipeCategory ELECTROLYSIS = category("electrolysis", ModBlocks.ELECTROLYZER.get());
    static final EmiRecipeCategory FUEL_CELL = category("fuel_cell", ModBlocks.FUEL_CELL.get());

    @Override
    public void register(EmiRegistry registry) {
        for (EmiRecipeCategory category : new EmiRecipeCategory[]{SOLAR_HEATING, SOLAR_POWER_TOWER, FERMENTING,
                BIOREACTOR, CRYSTALLIZING, PARTICLE_ACCELERATOR, ELECTROLYSIS, FUEL_CELL})
            registry.addCategory(category);

        registry.addWorkstation(SOLAR_HEATING, EmiStack.of(ModBlocks.SOLAR_HEATER.get()));
        registry.addWorkstation(SOLAR_POWER_TOWER, EmiStack.of(ModBlocks.SOLAR_POWER_TOWER.get()));
        registry.addWorkstation(FERMENTING, EmiStack.of(ModBlocks.FERMENTATION_VAT.get()));
        registry.addWorkstation(BIOREACTOR, EmiStack.of(ModBlocks.BIOREACTOR.get()));
        registry.addWorkstation(BIOREACTOR, EmiStack.of(ModBlocks.BIOREACTOR_BASE.get()));
        registry.addWorkstation(CRYSTALLIZING, EmiStack.of(ModBlocks.CRYSTALLIZER.get()));
        registry.addWorkstation(PARTICLE_ACCELERATOR, EmiStack.of(ModBlocks.PARTICLE_ACCELERATOR_INPUT.get()));
        registry.addWorkstation(ELECTROLYSIS, EmiStack.of(ModBlocks.ELECTROLYZER.get()));
        registry.addWorkstation(FUEL_CELL, EmiStack.of(ModBlocks.FUEL_CELL.get()));
        registry.addWorkstation(FUEL_CELL, EmiStack.of(ModBlocks.END_PLATE.get()));

        RecipeManager recipes = registry.getRecipeManager();
        for (var holder : recipes.getAllRecipesFor(ModRecipeTypes.SOLAR_HEATING.get()))
            registry.addRecipe(new SolarPunkEmiRecipes.SolarHeating(holder.id(), holder.value()));
        for (var holder : recipes.getAllRecipesFor(ModRecipeTypes.EVAPORATING.get()))
            registry.addRecipe(new SolarPunkEmiRecipes.Evaporating(holder.id(), holder.value()));
        registry.addRecipe(new SolarPunkEmiRecipes.SolarPowerTower(false));
        registry.addRecipe(new SolarPunkEmiRecipes.SolarPowerTower(true));
        for (var holder : recipes.getAllRecipesFor(ModRecipeTypes.FERMENTING.get()))
            registry.addRecipe(new SolarPunkEmiRecipes.Fermenting(holder.id(), holder.value()));
        registry.addRecipe(new SolarPunkEmiRecipes.Bioreactor());
        for (var holder : recipes.getAllRecipesFor(ModRecipeTypes.CRYSTALLIZING.get()))
            registry.addRecipe(new SolarPunkEmiRecipes.Crystallizing(holder.id(), holder.value()));
        for (var holder : recipes.getAllRecipesFor(ModRecipeTypes.PARTICLE_ACCELERATOR.get()))
            registry.addRecipe(new SolarPunkEmiRecipes.ParticleAccelerator(holder.id(), holder.value()));
        registry.addRecipe(new SolarPunkEmiRecipes.Electrolysis());
        registry.addRecipe(new SolarPunkEmiRecipes.FuelCell());
    }

    private static EmiRecipeCategory category(String path, ItemLike icon) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(SolarPunk.MODID, path);
        return new EmiRecipeCategory(id, EmiStack.of(icon)) {
            @Override
            public Component getName() {
                return Component.translatable("jei." + SolarPunk.MODID + ".category." + path);
            }
        };
    }
}
