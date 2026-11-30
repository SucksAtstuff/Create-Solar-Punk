package net.succ.solar_punk.client.screenshot;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.succ.solar_punk.Config;
import net.succ.solar_punk.SolarPunk;
import net.succ.solar_punk.pollution.PollutionSavedData;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Dev-only screenshot runner for the wiki (the {@code runScreenshots} Gradle task). Creates a fresh
 * world with a fixed seed, plays every scene script in the folder named by the
 * {@code solarpunk.screenshots} system property, saves the shots, then quits the game. Does
 * nothing in production or without the property.
 *
 * <p>A scene is a text file of steps, one per line ({@code #} starts a comment):
 * <pre>
 * anchor biome &lt;dimension&gt; &lt;biome&gt; [nth]    origin = nearest dry, level spot of that biome (or the nth other one)
 * anchor structure &lt;dimension&gt; &lt;structure&gt; [min pieces] [piece]   origin = centre of the nearest one, on
 *                                            the ground; with piece, of its jigsaw piece whose template id contains it
 * anchor offset &lt;dx&gt; &lt;dy&gt; &lt;dz&gt;              move the origin
 * anchor ground                              drop/raise the origin onto the ground
 * anchor find &lt;block&gt; &lt;radius&gt;               origin = nearest such block within radius
 * anchor mark &lt;name&gt;                         origin = a saved mark
 * mark &lt;name&gt;                                save the origin
 * feature &lt;configured feature&gt; &lt;tries&gt; [plain]   place it near the origin, retrying spots until it fits;
 *                                            plain: a geyser with no frame or rusted cap
 * ponder &lt;path&gt; &lt;dx dy dz&gt; [rotation]       paste a Ponder schematic (assets/solarpunk/ponder/&lt;path&gt;.nbt)
 *                                            without its base plate; dy is where the plate would be
 * run &lt;command&gt;                              a command (no slash), positioned at the origin, so ~ is relative to it;
 *                                            {time} and {time+N} become the game time, {pos dx dy dz} the
 *                                            packed position (BlockPos.asLong) of origin+d, for wires
 * clear_trees &lt;radius&gt; [keep]                remove logs, leaves and wart blocks around the origin, not inside
 *                                            the structure or within keep blocks of the origin
 * camera &lt;dx dy dz&gt; &lt;lx ly lz&gt;              put the camera at origin+d looking at origin+l
 * camera auto &lt;distance&gt; &lt;height&gt;           circle the structure and use the angle that sees most of it
 * fov &lt;degrees&gt;
 * pollute &lt;radius chunks&gt; &lt;amount&gt; &lt;blocks per second&gt;   turn global warming on and pollute around the origin
 * wait &lt;ticks&gt;
 * shot &lt;name&gt;                                save name.png once the world around the camera has rendered
 * </pre>
 * {@code solarpunk.screenshots.only} (comma separated scene names) runs only those scenes.
 */
@EventBusSubscriber(modid = SolarPunk.MODID, value = Dist.CLIENT)
public final class ScreenshotDirector {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SCENES = System.getProperty("solarpunk.screenshots");
    private static final boolean ENABLED = SCENES != null && !SCENES.isBlank() && !FMLEnvironment.production;
    private static final String WORLD = "solarpunk_screenshots";
    private static final long SEED = Long.getLong("solarpunk.screenshots.seed", 20261128L);
    private static final int SETTLE_TIMEOUT = 600;
    private static final int LOAD_RADIUS = 4;
    private static final Pattern TIME = Pattern.compile("\\{time(?:\\+(\\d+))?}");
    private static final Pattern POS = Pattern.compile("\\{pos (-?\\d+) (-?\\d+) (-?\\d+)}");

    private enum Phase { TITLE, LOADING, RUNNING, DONE }

    private static Phase phase = Phase.TITLE;
    private static int countdown;
    private static final Deque<String> steps = new ArrayDeque<>();
    private static CompletableFuture<?> pending;
    private static String pendingShot;
    private static int settleTicks;
    private static ResourceKey<Level> dimension = Level.OVERWORLD;
    private static volatile BlockPos origin = BlockPos.ZERO;
    private static final Map<String, BlockPos> marks = new HashMap<>();
    private static volatile List<BoundingBox> pieces = List.of();
    private static Path outDir;

    private ScreenshotDirector() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || phase == Phase.DONE) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            switch (phase) {
                case TITLE -> { if (mc.screen instanceof TitleScreen) createWorld(mc); }
                case LOADING -> waitForWorld(mc);
                case RUNNING -> runSteps(mc);
                default -> {}
            }
        } catch (Exception e) {
            LOGGER.error("[screenshots] stopped", e);
            phase = Phase.DONE;
        }
    }

    // ---- world and scene loading ----

    private static void createWorld(Minecraft mc) throws IOException {
        Path saves = mc.gameDirectory.toPath().resolve("saves").resolve(WORLD);
        if (Files.exists(saves)) {
            try (Stream<Path> walk = Files.walk(saves)) {
                for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
        outDir = Path.of(System.getProperty("solarpunk.screenshots.out",
                mc.gameDirectory.toPath().resolve("screenshots").resolve("solarpunk").toString()));
        Files.createDirectories(outDir);
        loadScenes();

        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_DOFIRETICK).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBLOOT).set(false, null);
        rules.getRule(GameRules.RULE_SENDCOMMANDFEEDBACK).set(false, null);
        rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, null);
        LevelSettings settings = new LevelSettings(WORLD, GameType.SPECTATOR, false, Difficulty.PEACEFUL,
                true, rules, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(SEED, true, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),
                mc.screen);
        phase = Phase.LOADING;
        countdown = 100;
        LOGGER.info("[screenshots] creating world, {} steps queued", steps.size());
    }

    private static void loadScenes() throws IOException {
        Set<String> only = Arrays.stream(System.getProperty("solarpunk.screenshots.only", "").split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        List<Path> files;
        try (Stream<Path> list = Files.list(Path.of(SCENES))) {
            files = list.filter(p -> p.toString().endsWith(".txt")).sorted().toList();
        }
        for (Path file : files) {
            String name = file.getFileName().toString().replace(".txt", "");
            if (!only.isEmpty() && !only.contains(name)) continue;
            steps.add("scene " + name);
            for (String line : Files.readAllLines(file)) {
                String trimmed = line.strip();
                if (!trimmed.isEmpty() && !trimmed.startsWith("#")) steps.add(trimmed);
            }
        }
    }

    private static void waitForWorld(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.screen != null) return;
        if (--countdown > 0) return;
        mc.options.hideGui = true;
        mc.options.renderDistance().set(12);
        mc.options.fov().set(70);
        phase = Phase.RUNNING;
    }

    // ---- step runner ----

    private static void runSteps(Minecraft mc) throws IOException {
        if (pending != null) {
            if (!pending.isDone()) return;
            pending = null;
        }
        if (pendingShot != null) {
            if (!settled(mc)) return;
            takeShot(mc, pendingShot);
            pendingShot = null;
            return;
        }
        if (countdown > 0) { countdown--; return; }

        while (!steps.isEmpty() && pending == null && pendingShot == null && countdown == 0) {
            step(mc, steps.poll());
        }
        if (steps.isEmpty() && pending == null && pendingShot == null && countdown == 0) {
            LOGGER.info("[screenshots] done, saved to {}", outDir);
            phase = Phase.DONE;
            mc.execute(mc::stop);
        }
    }

    private static void step(Minecraft mc, String line) {
        LOGGER.info("[screenshots] {}", line);
        String[] a = line.split("\\s+", 2);
        String rest = a.length > 1 ? a[1] : "";
        String[] args = rest.isEmpty() ? new String[0] : rest.split("\\s+");
        switch (a[0]) {
            case "scene" -> {
                // A failed step skips the rest of its scene, so drop anything left from the last one
                dimension = Level.OVERWORLD;
                origin = BlockPos.ZERO;
                pieces = List.of();
                marks.clear();
                mc.options.fov().set(70);
            }
            case "wait" -> countdown = Integer.parseInt(args[0]);
            case "fov" -> mc.options.fov().set(Integer.parseInt(args[0]));
            case "mark" -> marks.put(args[0], origin);
            case "run" -> onServer(mc, server -> {
                ServerLevel level = server.getLevel(dimension);
                command(server, mc, "execute in " + dimension.location() + " positioned " + origin.getX() + " "
                        + origin.getY() + " " + origin.getZ() + " run " + withTime(rest, level.getGameTime()));
            });
            case "camera" -> {
                if (args[0].equals("auto")) cameraAuto(mc, Double.parseDouble(args[1]), Double.parseDouble(args[2]));
                else camera(mc, args);
            }
            case "anchor" -> anchor(mc, args);
            case "feature" -> feature(mc, args[0], Integer.parseInt(args[1]), args.length > 2 && args[2].equals("plain"));
            case "ponder" -> ponder(mc, args);
            case "clear_trees" -> clearTrees(mc, Integer.parseInt(args[0]), args.length > 1 ? Integer.parseInt(args[1]) : 0);
            case "pollute" -> pollute(mc, args);
            case "shot" -> { pendingShot = args[0]; settleTicks = 0; }
            default -> LOGGER.warn("[screenshots] unknown step: {}", line);
        }
    }

    private static String withTime(String command, long time) {
        Matcher m = TIME.matcher(command);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            long add = m.group(1) != null ? Long.parseLong(m.group(1)) : 0;
            m.appendReplacement(out, Long.toString(time + add));
        }
        m.appendTail(out);
        // {pos dx dy dz}: origin + offset as BlockPos.asLong(), for NBT that stores positions (wires)
        Matcher p = POS.matcher(out.toString());
        StringBuilder done = new StringBuilder();
        while (p.find()) {
            long packed = origin.offset(Integer.parseInt(p.group(1)), Integer.parseInt(p.group(2)),
                    Integer.parseInt(p.group(3))).asLong();
            p.appendReplacement(done, packed + "L");
        }
        p.appendTail(done);
        return done.toString();
    }

    private interface ServerTask { void run(MinecraftServer server); }

    /** Runs a task on the server thread; the runner waits for it. A failure skips the rest of the scene. */
    private static void onServer(Minecraft mc, ServerTask task) {
        MinecraftServer server = mc.getSingleplayerServer();
        pending = server.submit(() -> {
            try {
                task.run(server);
            } catch (Exception e) {
                LOGGER.error("[screenshots] step failed, skipping the rest of the scene", e);
                mc.execute(ScreenshotDirector::skipScene);
            }
        });
    }

    private static void skipScene() {
        while (!steps.isEmpty() && !steps.peek().startsWith("scene ")) steps.poll();
    }

    private static void command(MinecraftServer server, Minecraft mc, String cmd) {
        ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
        // Nothing in chat, but a failed command (bad syntax, bad NBT, unloaded area) goes to the log
        CommandSourceStack source = player.createCommandSourceStack().withPermission(4).withSource(new CommandSource() {
            @Override public void sendSystemMessage(Component message) {
                LOGGER.warn("[screenshots] command said: {}\n  {}", message.getString(), cmd);
            }
            // "data get" is for debugging a scene, so its answer is logged too
            @Override public boolean acceptsSuccess() { return cmd.contains(" run data get "); }
            @Override public boolean acceptsFailure() { return true; }
            @Override public boolean shouldInformAdmins() { return false; }
        });
        server.getCommands().performPrefixedCommand(source, cmd);
    }

    // ---- camera ----

    private static void camera(Minecraft mc, String[] a) {
        Vec3 o = Vec3.atBottomCenterOf(origin);
        Vec3 eye = o.add(Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]));
        Vec3 look = o.add(Double.parseDouble(a[3]), Double.parseDouble(a[4]), Double.parseDouble(a[5]));
        onServer(mc, server -> teleport(server, mc, eye, look));
    }

    private static void teleport(MinecraftServer server, Minecraft mc, Vec3 eye, Vec3 look) {
        double dx = look.x - eye.x, dy = look.y - eye.y, dz = look.z - eye.z;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
        // tp moves the feet; the camera is at eye height. Twice: a tp into another dimension
        // doesn't keep the position and rotation on the client, the second one (in place) does
        String tp = String.format(Locale.ROOT, "execute in %s run tp @s %.3f %.3f %.3f %.2f %.2f",
                dimension.location(), eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        command(server, mc, tp);
        command(server, mc, tp);
    }

    /**
     * Tries 24 angles around the origin at that distance and height, and keeps the one with a clear
     * line to the most structure pieces (or ground points around the origin with no structure).
     */
    private static void cameraAuto(Minecraft mc, double distance, double height) {
        onServer(mc, server -> {
            ServerLevel level = server.getLevel(dimension);
            List<Vec3> targets = new ArrayList<>();
            if (!pieces.isEmpty()) {
                for (BoundingBox box : pieces) {
                    BlockPos c = box.getCenter();
                    targets.add(new Vec3(c.getX() + 0.5, box.maxY() - 0.5, c.getZ() + 0.5));
                    targets.add(Vec3.atCenterOf(c));
                }
            } else {
                // The origin and the air above it (a vent's steam column), and the ground around it
                for (int y = 0; y <= 8; y += 2) targets.add(Vec3.atCenterOf(origin.above(y)));
                for (int x = -8; x <= 8; x += 8)
                    for (int z = -8; z <= 8; z += 8)
                        targets.add(Vec3.atCenterOf(ground(level, origin.getX() + x, origin.getZ() + z, origin.getY() + 8)));
            }
            Vec3 o = Vec3.atBottomCenterOf(origin);
            Vec3 best = null;
            int bestSeen = -1;
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI * 2 / 24;
                Vec3 eye = o.add(Math.cos(angle) * distance, height, Math.sin(angle) * distance);
                if (!level.getBlockState(BlockPos.containing(eye)).isAir()) continue;
                int seen = 0;
                for (Vec3 t : targets) {
                    var hit = level.clip(new ClipContext(eye, t, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE,
                            CollisionContext.empty()));
                    if (hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(t) < 9) seen++;
                }
                if (seen > bestSeen) { bestSeen = seen; best = eye; }
            }
            LOGGER.info("[screenshots] camera auto: {} of {} visible", bestSeen, targets.size());
            teleport(server, mc, best, o.add(0, 2, 0));
        });
    }

    // ---- anchors ----

    private static void anchor(Minecraft mc, String[] a) {
        switch (a[0]) {
            case "offset" -> {
                origin = origin.offset(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
                onServer(mc, server -> load(server.getLevel(dimension), origin, LOAD_RADIUS));
            }
            case "mark" -> origin = marks.get(a[1]);
            case "ground" -> onServer(mc, server -> {
                ServerLevel level = server.getLevel(dimension);
                origin = ground(level, origin.getX(), origin.getZ(), origin.getY() + 8);
            });
            case "biome" -> {
                dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(a[1]));
                ResourceKey<Biome> biome = ResourceKey.create(Registries.BIOME, ResourceLocation.parse(a[2]));
                int nth = a.length > 3 ? Integer.parseInt(a[3]) : 0;
                onServer(mc, server -> {
                    ServerLevel level = server.getLevel(dimension);
                    origin = dryBiomeSpot(level, biome, nth);
                    load(level, origin, LOAD_RADIUS);
                    LOGGER.info("[screenshots] {} at {}", biome.location(), origin);
                });
            }
            case "structure" -> {
                dimension = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(a[1]));
                ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(a[2]));
                int minPieces = a.length > 3 ? Integer.parseInt(a[3]) : 1;
                String piece = a.length > 4 ? a[4] : null;
                onServer(mc, server -> structure(server.getLevel(dimension), key, minPieces, piece));
            }
            case "find" -> {
                var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(a[1]));
                int r = Integer.parseInt(a[2]);
                onServer(mc, server -> {
                    ServerLevel level = server.getLevel(dimension);
                    BlockPos best = null;
                    for (BlockPos p : BlockPos.betweenClosed(origin.offset(-r, -r, -r), origin.offset(r, r, r))) {
                        if (level.getBlockState(p).is(block) && (best == null || p.distSqr(origin) < best.distSqr(origin)))
                            best = p.immutable();
                    }
                    if (best == null) throw new IllegalStateException("no " + a[1] + " near " + origin);
                    origin = best;
                    LOGGER.info("[screenshots] found {} at {}", a[1], origin);
                });
            }
            default -> LOGGER.warn("[screenshots] unknown anchor: {}", a[0]);
        }
    }

    /**
     * A dry, level spot of the biome, searching outward from several starts: the nearest one, or
     * with nth > 0 the nth further one found at least 64 blocks from the earlier ones, so scenes
     * can each have their own natural flat spot.
     */
    private static BlockPos dryBiomeSpot(ServerLevel level, ResourceKey<Biome> biome, int nth) {
        boolean ceiling = level.dimensionType().hasCeiling();
        List<BlockPos> spots = new ArrayList<>();
        for (int attempt = 0; attempt < 24 + nth * 8; attempt++) {
            double angle = attempt * 2.4;
            int dist = attempt * 700;
            BlockPos from = new BlockPos((int) (Math.cos(angle) * dist), 64, (int) (Math.sin(angle) * dist));
            var found = level.findClosestBiome3d(h -> h.is(biome), from, 3200, 32, 64);
            if (found == null) continue;
            BlockPos p = found.getFirst();
            BlockPos g = ground(level, p.getX(), p.getZ(), ceiling ? p.getY() + 16 : 0);
            if (!dryAround(level, g, ceiling)) continue;
            if (spots.stream().anyMatch(f -> f.distSqr(g) < 64 * 64)) continue;
            if (spots.size() == nth) return g;
            spots.add(g);
        }
        throw new IllegalStateException("no dry " + biome.location());
    }

    /**
     * No water or lava on the ground nearby (12 blocks, 6 under a ceiling, where the floor is rough),
     * and the spot isn't on a cliff.
     */
    private static boolean dryAround(ServerLevel level, BlockPos g, boolean ceiling) {
        int r = ceiling ? 6 : 12, step = ceiling ? 3 : 4;
        for (int x = -r; x <= r; x += step) {
            for (int z = -r; z <= r; z += step) {
                BlockPos p = ground(level, g.getX() + x, g.getZ() + z, g.getY() + 8);
                if (!level.getFluidState(p.below()).isEmpty() || !level.getFluidState(p).isEmpty()) return false;
                if (Math.abs(p.getY() - g.getY()) > (ceiling ? 10 : 4)) return false;
            }
        }
        return true;
    }

    /**
     * Anchors on the nearest start of the structure with at least minPieces pieces. With a piece
     * filter, only starts with a jigsaw piece whose template id contains it count, and the origin
     * and pieces are that piece's (a mod house in a vanilla village).
     */
    private static void structure(ServerLevel level, ResourceKey<Structure> key, int minPieces, String piece) {
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(key);
        for (int attempt = 0; attempt < (piece != null ? 48 : 16); attempt++) {
            double angle = attempt * 2.4;
            int dist = attempt * 1200;
            BlockPos from = new BlockPos((int) (Math.cos(angle) * dist), 64, (int) (Math.sin(angle) * dist));
            var found = level.getChunkSource().getGenerator()
                    .findNearestMapStructure(level, HolderSet.direct(holder), from, 100, false);
            if (found == null) continue;
            ChunkPos cp = new ChunkPos(found.getFirst());
            StructureStart start = level.getChunk(cp.x, cp.z, ChunkStatus.STRUCTURE_STARTS, true)
                    .getStartForStructure(holder.value());
            if (start == null || !start.isValid()) continue;
            List<StructurePiece> list = start.getPieces();
            LOGGER.info("[screenshots] {} near {} has {} pieces", key.location(), found.getFirst(), list.size());
            if (list.size() < minPieces) continue;
            BoundingBox box = start.getBoundingBox();
            pieces = list.stream().map(StructurePiece::getBoundingBox).toList();
            if (piece != null) {
                StructurePiece match = list.stream()
                        .filter(p -> p instanceof PoolElementStructurePiece pool && pool.getElement().toString().contains(piece))
                        .findFirst().orElse(null);
                if (match == null) continue;
                box = match.getBoundingBox();
                pieces = List.of(box);
            }
            BlockPos c = box.getCenter();
            int radius = Math.max(box.getXSpan(), box.getZSpan()) / 32 + 3;
            load(level, c, radius);
            // A house's centre column is its roof, so a piece anchors on its floor instead
            origin = piece != null ? new BlockPos(c.getX(), box.minY() + 1, c.getZ()) : ground(level, c.getX(), c.getZ(), 0);
            LOGGER.info("[screenshots] {} at {}, box {}", key.location(), origin, box);
            return;
        }
        throw new IllegalStateException("no " + key.location() + " with " + minPieces + " pieces"
                + (piece != null ? " and a " + piece : ""));
    }

    /** Force-loads the chunks around a position so commands can build there and machines tick. */
    private static void load(ServerLevel level, BlockPos center, int radius) {
        ChunkPos c = new ChunkPos(center);
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                level.setChunkForced(c.x + x, c.z + z, true);
                level.getChunk(c.x + x, c.z + z);
            }
        }
    }

    /** The first air block above the ground: the heightmap, or scanning down from startY under a ceiling. */
    private static BlockPos ground(ServerLevel level, int x, int z, int startY) {
        level.getChunk(x >> 4, z >> 4);
        if (!level.dimensionType().hasCeiling()) {
            return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        }
        for (int y = startY; y > level.getMinBuildHeight(); y--) {
            BlockState below = level.getBlockState(new BlockPos(x, y - 1, z));
            if (level.getBlockState(new BlockPos(x, y, z)).isAir() && below.isSolid()) return new BlockPos(x, y, z);
        }
        return new BlockPos(x, startY, z);
    }

    // ---- building ----

    /** Places a configured feature at the origin, or at spots spiralling out from it until one takes. */
    private static void feature(Minecraft mc, String id, int tries, boolean plain) {
        onServer(mc, server -> {
            ServerLevel level = server.getLevel(dimension);
            ConfiguredFeature<?, ?> feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                    .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.parse(id)));
            // "plain": a geyser dome with no frame or rusted cap, for building on
            int frame = Config.geyserFrameChance, rusted = Config.rustedGeyserCapChance;
            if (plain) { Config.geyserFrameChance = 0; Config.rustedGeyserCapChance = 0; }
            try {
                placeFeature(level, feature, id, tries);
            } finally {
                Config.geyserFrameChance = frame;
                Config.rustedGeyserCapChance = rusted;
            }
        });
    }

    private static void placeFeature(ServerLevel level, ConfiguredFeature<?, ?> feature, String id, int tries) {
        {
            for (int i = 0; i < tries; i++) {
                double angle = i * 2.4;
                int dist = i * 6;
                BlockPos at = origin.offset((int) (Math.cos(angle) * dist), 0, (int) (Math.sin(angle) * dist));
                load(level, at, 1);
                // Stay in the anchored biome (a Nether vent's frame depends on it)
                if (!level.getBiome(at).is(level.getBiome(origin).unwrapKey().orElseThrow())) continue;
                if (feature.place(level, level.getChunkSource().getGenerator(), level.random, at)) {
                    origin = at;
                    LOGGER.info("[screenshots] placed {} at {} (try {})", id, at, i + 1);
                    return;
                }
            }
            throw new IllegalStateException("couldn't place " + id + " near " + origin);
        }
    }

    /** Pastes a Ponder schematic, skipping its smooth stone base plate. */
    private static void ponder(Minecraft mc, String[] a) {
        String path = "/assets/solarpunk/ponder/" + a[0] + ".nbt";
        BlockPos offset = new BlockPos(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
        Rotation rotation = a.length > 4 ? Rotation.valueOf(a[4].toUpperCase(Locale.ROOT)) : Rotation.NONE;
        onServer(mc, server -> {
            ServerLevel level = server.getLevel(dimension);
            CompoundTag tag;
            try (InputStream in = ScreenshotDirector.class.getResourceAsStream(path)) {
                if (in == null) throw new IllegalStateException("no " + path);
                tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            StructureTemplate template = level.getStructureManager().readStructure(tag);
            BlockPos at = origin.offset(offset);
            StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation)
                    .addProcessor(new BlockIgnoreProcessor(List.of(Blocks.SMOOTH_STONE, Blocks.AIR)));
            template.placeInWorld(level, at, at, settings, level.random, 3);
        });
    }

    /** Removes logs, leaves and wart blocks around the origin, outside the structure and the keep radius. */
    private static void clearTrees(Minecraft mc, int radius, int keep) {
        onServer(mc, server -> {
            ServerLevel level = server.getLevel(dimension);
            int removed = 0;
            for (BlockPos p : BlockPos.betweenClosed(origin.offset(-radius, -10, -radius), origin.offset(radius, 40, radius))) {
                BlockState state = level.getBlockState(p);
                if (!state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.WART_BLOCKS)
                        && !state.is(Blocks.SHROOMLIGHT)) continue;
                int dx = p.getX() - origin.getX(), dz = p.getZ() - origin.getZ();
                if (dx * dx + dz * dz <= keep * keep) continue;
                boolean inside = false;
                for (BoundingBox box : pieces) if (box.inflatedBy(1).isInside(p)) { inside = true; break; }
                if (inside) continue;
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
                removed++;
            }
            LOGGER.info("[screenshots] removed {} tree blocks", removed);
        });
    }

    private static void pollute(Minecraft mc, String[] a) {
        int radius = Integer.parseInt(a[0]);
        long amount = Long.parseLong(a[1]);
        int blocks = Integer.parseInt(a[2]);
        onServer(mc, server -> {
            Config.globalWarmingEnabled = true;
            Config.biomeDecayInterval = 20;
            Config.blocksDecayedPerInterval = blocks;
            ServerLevel level = server.getLevel(dimension);
            ChunkPos center = new ChunkPos(origin);
            load(level, origin, radius + 1);
            PollutionSavedData data = PollutionSavedData.get(level);
            for (int dx = -radius; dx <= radius; dx++)
                for (int dz = -radius; dz <= radius; dz++)
                    if (dx * dx + dz * dz <= radius * radius)
                        data.addPollution(new ChunkPos(center.x + dx, center.z + dz), amount);
        });
    }

    // ---- shots ----

    /** True once the camera's chunks are in and every section has compiled, or after a timeout. */
    private static boolean settled(Minecraft mc) {
        settleTicks++;
        if (settleTicks >= SETTLE_TIMEOUT) {
            LOGGER.warn("[screenshots] {} didn't settle, taking it anyway", pendingShot);
            return true;
        }
        if (mc.screen != null) {
            // Something opened a screen (chat, pause): close it and let a few clean frames render
            mc.setScreen(null);
            settleTicks = Math.min(settleTicks, 20);
        }
        if (settleTicks < 40) return false;
        return mc.levelRenderer.hasRenderedAllSections() && mc.levelRenderer.isSectionCompiled(mc.player.blockPosition());
    }

    private static void takeShot(Minecraft mc, String name) {
        // Nothing but the world: no screen (chat, pause), no HUD
        if (mc.screen != null) mc.setScreen(null);
        mc.options.hideGui = true;
        NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        Path file = outDir.resolve(name + ".png");
        Util.ioPool().execute(() -> {
            try (image) {
                image.writeToFile(file);
                LOGGER.info("[screenshots] saved {}", file);
            } catch (IOException e) {
                LOGGER.error("[screenshots] couldn't save {}", file, e);
            }
        });
    }
}
