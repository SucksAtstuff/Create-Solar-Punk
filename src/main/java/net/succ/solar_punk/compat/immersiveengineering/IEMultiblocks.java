package net.succ.solar_punk.compat.immersiveengineering;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Soft compat for Immersive Engineering's multiblocks, with no Gradle dependency. Every block
 * of a formed IE multiblock is the same block with its own block entity, so without this a
 * Diesel Generator would count as a pollution source 45 times. Only the master part counts,
 * and only while its machine says it's running, when its state has an {@code isActive()}
 * (the Diesel Generator does; the Coke Oven and Blast Furnaces show it in their {@code active}
 * blockstate property instead, which {@code GlobalWarmingHandler.sourcePollution} reads).
 *
 * <p>Through IE's API: a multiblock block entity's {@code getHelper()} returns an
 * {@code IMultiblockBEHelperMaster} on the master and a dummy helper on every other part.
 * Any reflection failure disables the compat and logs once.
 */
public final class IEMultiblocks {

    private static final Logger LOGGER = LoggerFactory.getLogger("solarpunk/immersiveengineering");

    public static final boolean LOADED = ModList.get().isLoaded("immersiveengineering");

    private static boolean triedInit = false;
    private static boolean failed = false;
    private static Class<?> masterHelper;
    private static Method getState;

    // Per class: its getHelper() / isActive() method, or empty if it has none
    private static final Map<Class<?>, Optional<Method>> HELPER_METHODS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Optional<Method>> ACTIVE_METHODS = new ConcurrentHashMap<>();

    /** True for an IE multiblock part that shouldn't count as a pollution source right now. */
    public static boolean ignore(BlockEntity be) {
        if (!LOADED || failed || !init()) return false;
        Optional<Method> helperMethod = HELPER_METHODS.computeIfAbsent(be.getClass(), c -> method(c, "getHelper"));
        if (helperMethod.isEmpty()) return false;
        try {
            Object helper = helperMethod.get().invoke(be);
            if (helper == null || !masterHelper.isInstance(helper)) return true;
            Object state = getState.invoke(helper);
            if (state == null) return false;
            Optional<Method> isActive = ACTIVE_METHODS.computeIfAbsent(state.getClass(), c -> method(c, "isActive"));
            return isActive.isPresent() && !(Boolean) isActive.get().invoke(state);
        } catch (Throwable t) {
            disable(t);
            return false;
        }
    }

    private static Optional<Method> method(Class<?> c, String name) {
        try {
            Method m = c.getMethod(name);
            return m.getParameterCount() == 0 ? Optional.of(m) : Optional.empty();
        } catch (NoSuchMethodException e) {
            return Optional.empty();
        }
    }

    private static boolean init() {
        if (triedInit) return masterHelper != null;
        triedInit = true;
        try {
            masterHelper = Class.forName("blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockBEHelperMaster");
            getState = Class.forName("blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockBEHelper")
                    .getMethod("getState");
        } catch (Throwable t) {
            masterHelper = null;
            disable(t);
        }
        return masterHelper != null;
    }

    private static void disable(Throwable t) {
        failed = true;
        LOGGER.warn("Immersive Engineering multiblock pollution compat disabled, its API has changed", t);
    }

    private IEMultiblocks() {}
}
