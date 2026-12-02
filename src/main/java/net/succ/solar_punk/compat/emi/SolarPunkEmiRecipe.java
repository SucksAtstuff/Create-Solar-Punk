package net.succ.solar_punk.compat.emi;

import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/**
 * The EMI version of the library's JEI layout (AddonRecipeCategory): the same page sizes, slot
 * positions and arrow, and grey text wrapped to the page. Subclasses list their inputs and
 * outputs in the constructor (for EMI's lookups) and lay out the page in {@link #addWidgets}.
 * Positions are JEI's: x, y of the 16x16 item inside the slot.
 */
abstract class SolarPunkEmiRecipe extends BasicEmiRecipe {

    private static final int ARROW_Y = 12;
    private static final int TEXT_COLOR = 0x404040;
    private static final int TEXT_MARGIN = 5;

    private final int arrowX;

    SolarPunkEmiRecipe(EmiRecipeCategory category, ResourceLocation id, int width, int height, int arrowX) {
        super(category, id, width, height);
        this.arrowX = arrowX;
    }

    protected int arrowY() {
        return ARROW_Y;
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addFillingArrow(arrowX, arrowY(), 10_000);
        addSlots(widgets);
    }

    protected abstract void addSlots(WidgetHolder widgets);

    protected SlotWidget input(WidgetHolder widgets, EmiIngredient ingredient, int x, int y) {
        return widgets.addSlot(ingredient, x - 1, y - 1);
    }

    protected SlotWidget output(WidgetHolder widgets, EmiStack stack, int x, int y) {
        return widgets.addSlot(stack, x - 1, y - 1).recipeContext(this);
    }

    /** Grey text at (x, y), wrapped to the page width; returns the y below it. */
    protected int text(WidgetHolder widgets, Component text, int x, int y) {
        Font font = Minecraft.getInstance().font;
        for (FormattedCharSequence line : font.split(text, Math.max(20, width - x - TEXT_MARGIN))) {
            widgets.addText(line, x, y, TEXT_COLOR, false);
            y += font.lineHeight + 1;
        }
        return y;
    }
}
