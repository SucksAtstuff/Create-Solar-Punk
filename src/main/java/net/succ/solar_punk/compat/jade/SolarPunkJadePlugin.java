package net.succ.solar_punk.compat.jade;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.succ.solar_punk.SolarPunk;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * Jade shows a Solarpunk machine's goggle lines to players who aren't wearing Engineer's
 * Goggles (with goggles on, Create's own overlay already shows them). The lines come from the
 * same addToGoggleTooltip, on the client's synced copy of the block entity, so Jade needs no
 * server data of its own. Blocks that pass their goggles to another block (a Bioreactor Base,
 * a Fuel Cell) show that block's lines. Jade only loads this class when it's installed.
 */
@WailaPlugin
public class SolarPunkJadePlugin implements IWailaPlugin {

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(GoggleInfo.INSTANCE, Block.class);
    }

    private enum GoggleInfo implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(SolarPunk.MODID, "goggle_info");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!SolarPunk.MODID.equals(BuiltInRegistries.BLOCK.getKey(accessor.getBlock()).getNamespace())) return;
            if (GogglesItem.isWearingGoggles(accessor.getPlayer())) return;

            BlockEntity be = accessor.getBlockEntity();
            if (accessor.getBlock() instanceof IProxyHoveringInformation proxy) {
                BlockPos source = proxy.getInformationSource(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState());
                be = accessor.getLevel().getBlockEntity(source);
            }
            if (!(be instanceof IHaveGoggleInformation goggles)) return;

            List<Component> lines = new ArrayList<>();
            if (!goggles.addToGoggleTooltip(lines, accessor.getPlayer().isShiftKeyDown())) return;
            for (Component line : lines) tooltip.add(unindent(line));
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    // Create indents every goggle line by 4 spaces (a leading literal), which only fits the
    // goggle overlay; Jade's own layout has its margin already. Deeper indents keep the rest.
    private static Component unindent(Component line) {
        if (!(line.getContents() instanceof PlainTextContents.LiteralContents literal)) return line;
        String text = literal.text();
        int spaces = 0;
        while (spaces < text.length() && spaces < 4 && text.charAt(spaces) == ' ') spaces++;
        if (spaces == 0) return line;
        MutableComponent copy = Component.literal(text.substring(spaces)).setStyle(line.getStyle());
        line.getSiblings().forEach(copy::append);
        return copy;
    }
}
