package net.succ.solar_punk.compat.computercraft;

import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.ILuaContext;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IDynamicPeripheral;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * A read-only CC: Tweaked peripheral for one machine: a list of named getters, each a Lua
 * method returning one value. The block a computer is attached to (a casing, a tower block)
 * is resolved to the block entity that holds the data ({@code target}) on every call, so it
 * follows the multiblock forming and breaking. With no target every method returns nil,
 * except {@code isFormed}, which returns false. Getters run on the server thread.
 */
public final class MachinePeripheral<B extends BlockEntity, T> implements IDynamicPeripheral {

    /** The getters for one kind of machine, in the order they're listed to Lua. */
    public static final class Methods<T> {
        private final Map<String, Function<T, Object>> getters = new LinkedHashMap<>();

        public Methods<T> add(String name, Function<T, Object> getter) {
            getters.put(name, getter);
            return this;
        }
    }

    private final String type;
    private final B blockEntity;
    private final Function<B, @Nullable T> target;
    private final String[] names;
    private final Function<T, Object>[] getters;

    @SuppressWarnings("unchecked")
    public MachinePeripheral(String type, B blockEntity, Function<B, @Nullable T> target, Methods<T> methods) {
        this.type = type;
        this.blockEntity = blockEntity;
        this.target = target;
        this.names = methods.getters.keySet().toArray(String[]::new);
        this.getters = methods.getters.values().toArray(Function[]::new);
    }

    @Override
    public String getType() {
        return type;
    }

    @Override
    public String[] getMethodNames() {
        return names;
    }

    @Override
    public MethodResult callMethod(IComputerAccess computer, ILuaContext context, int method, IArguments arguments) throws LuaException {
        return context.executeMainThreadTask(() -> {
            if (blockEntity.isRemoved()) return null;
            T t = target.apply(blockEntity);
            if (t == null) return names[method].equals("isFormed") ? new Object[]{false} : null;
            return new Object[]{getters[method].apply(t)};
        });
    }

    @Override
    public Object getTarget() {
        return blockEntity;
    }

    @Override
    public boolean equals(@Nullable IPeripheral other) {
        return other instanceof MachinePeripheral<?, ?> p && p.blockEntity == blockEntity && p.type.equals(type);
    }
}
