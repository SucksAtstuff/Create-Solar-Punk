package net.succ.solar_punk.block.custom;

import net.succ.offbyonelib.util.MachineInteractions;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.succ.solar_punk.Config;
import net.succ.solar_punk.block.entity.ModBlockEntities;
import net.succ.solar_punk.block.entity.custom.HeatBatteryBlockEntity;

public class HeatBatteryBlock extends Block implements IBE<HeatBatteryBlockEntity>, IWrenchable {

    // 0 = off, 1 = heated, 2 = superheated
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 2);
    // Create's Blaze Burner heat level, kept in step with HEAT. Basins (mixing, compacting) and
    // anything else that asks BasinBlockEntity.getHeatLevelOf() read only this blockstate property,
    // so with it a Heat Battery counts as heated / superheated like a Blaze Burner
    public static final EnumProperty<BlazeBurnerBlock.HeatLevel> HEAT_LEVEL = BlazeBurnerBlock.HEAT_LEVEL;

    public HeatBatteryBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HEAT, 0).setValue(HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HEAT, HEAT_LEVEL);
    }

    /** The Blaze Burner heat level matching a HEAT value: none, heated or superheated. */
    public static BlazeBurnerBlock.HeatLevel heatLevelFor(int heat) {
        return switch (heat) {
            case 2 -> BlazeBurnerBlock.HeatLevel.SEETHING;
            case 1 -> BlazeBurnerBlock.HeatLevel.KINDLED;
            default -> BlazeBurnerBlock.HeatLevel.NONE;
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof HeatBatteryBlockEntity be))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return MachineInteractions.useItem(level, player, hand, stack, be, be.fluidTank, null, 0);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof HeatBatteryBlockEntity be)
            return Math.round(be.getHeatStored() / (float) Config.heatBatteryMaxHeat * 15);
        return 0;
    }

    @Override
    public Class<HeatBatteryBlockEntity> getBlockEntityClass() {
        return HeatBatteryBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends HeatBatteryBlockEntity> getBlockEntityType() {
        return ModBlockEntities.HEAT_BATTERY.get();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.HEAT_BATTERY.get()) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<HeatBatteryBlockEntity>) (l, p, s, be) -> be.tick();
    }
}
