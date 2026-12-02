# Ideas - Create: Solarpunk

A running list of possible future features. Nothing here is committed. Grouped by theme,
with the strongest / most on-theme ideas near the top of each section.

## Next up: 2.3, Oxygen, Geothermal and Modpack Support

- **Cloud Seeder** (working name; "Cloud Breaker" only covers clearing) - a mid-game cannon
  that fires seeding rockets into the clouds (real cloud seeding). Rain cuts solar output and
  would boost the ion wind turbine, so both directions are useful:
  - **Make rain**: Salt (real hygroscopic seeding) plus Steam.
  - **Clear rain**: overseed so the clouds rain out early somewhere else (a heavier load, or
    Biochar/Ash as the particles).
  - Local, not global, so one player can't change a server's weather: each shot clears or
    seeds a configurable radius for a set time, tracked like `GreenhouseProtection`. Needs
    mixins (none in the mod yet): `Level.isRainingAt` server side, rain particles and sound
    in `LevelRenderer` client side. The sky stays grey since `rainLevel` is global, which
    reads fine as broken-up clouds overhead.
  - Rejected looks: suction (unrealistic), a Particle Accelerator beam (implausible, and ties
    it to a huge build), solar heating to divert storms (heating makes storms, not clears them).
  - The model is Firstwitch's (an air blast launch tube, GeckoLib): a weather vane and
    anemometer on an idle loop, an item tray that opens and closes, and a firing animation of
    a couple of small puffs and then a full launch. The rocket itself is particles. The gauge
    needle is its own bone, turned in code each frame like the Geyser Well's needle, so it
    needs no animation.
- **Solarpunk Village** (working name) - a living counterpart to the Abandoned Village: a rare
  random structure of a settlement that made it, with working early-tier tech. Built on the
  same simple-village generator (`SimpleVillageStructure`) with its own folder of house
  templates and structure JSON; the video set's walkthrough village can be the first draft of
  the templates.
  - Only cheap, early tech in it (solar panels, sprinklers, Grow Lamps, crops, lights, maybe a
    Solar Heater or a small Fermentation Vat), since players can break and keep anything that
    generates. Big machines stay in the ruins, broken and needing repair.
  - Villagers: Solar Engineers (and others) living in it. The simple-village generator has no
    villager support yet, so it needs that (the vanilla solar houses use a `minecraft:bottom`
    jigsaw).
  - No wires in the templates (saved wires point at fixed world positions, so they'd break
    when the village generates elsewhere) unless placement code fixes them up. Tanks
    generate empty unless their contents are saved in the template.
  - Rarer than the Abandoned Village, with an exclusion zone around vanilla villages and
    Abandoned Villages like the Dirt Hut and Abandoned Village have.

## After that: 2.4, a new generator

The ion wind turbine: FE from wind, boosted by rain and storms, covering solar's weak
spots. Not built yet; the full design is under Biggest gaps. It also gets a boost in the End
(Firstwitch's idea: ionic winds).

## Biggest gaps in the renewable lineup

- **Thermal Generator** - Molten Salt heat to FE.
- **Seebeck generator** - a solid-state thermoelectric generator that turns hot water into a
  trickle of FE from the temperature difference, with no moving parts. Puts waste heat to use,
  like the Steam Turbine's condensed water. There's no hot water fluid yet, so the turbine (and
  maybe the Crystallizer) would need to give out Hot Water instead of plain Water, which cools
  back to Water as it passes through.
- **FE battery** - skipped: the Hydrogen chain is the FE storage.
- **Tidal / wave power** - SU from ocean water levels, changing with the time of day, so it's
  different from Create's water wheel.
- **Ion wind turbine** (a real EWICON: electrostatic wind energy converter) - a solid-state
  FE generator with no moving parts, the wind counterpart to the Brass Solar Panel, since
  Create's windmill only gives SU. Sprays charged water droplets that the wind carries off,
  so it uses a trickle of piped Water. Small, unsteady output: more with height above sea
  level, needs open air around it (count air blocks in a radius, with a penalty for packing
  them close together), and rain and thunder boost it, which covers solar's night gap.
  Works better in the End (Firstwitch's idea: ionic winds), the way Nether vents give more
  than Overworld ones, so it's a reason to build there.
- **Dedicated grid-scale storage** beyond Heat Battery / Kinetic Battery - a gravity battery
  that hoists a weighted block on surplus power. (Flywheel storage is largely what the Kinetic
  Battery already does.)

## Dimensions

Firstwitch's idea: each dimension's conditions give a renewable source a bonus or a twist,
instead of new fuels that only come from a portal. Nether Geyser Vents (twice the output)
already do this.

- **End: ion wind** - the ion wind turbine's End boost, planned with the turbine for 2.4.
- **End: passive radiation** - something harvested passively in the End, maybe an End-only
  variant of solar. Vague so far.
- **Nether heat carried home** - collect heat in the Nether and bring it back to use. Heat
  Batteries and tanks of Molten Salt already allow this, so it's more of a playstyle to
  encourage (or make easier) than a new block.
- Rejected: a "Nether radiator" kept running by an open link to the Nether that boils water
  (overlaps Nether vents and the Geyser Well, and isn't renewable like the rest), and an FE
  to SU converter better than the Electric Motor (the motor's cost is linear on purpose, so
  gearing gives no advantage, and a better one would make power lines less worth building).

## More uses for FE

Right now FE mostly just powers lights and Grow Lamps, so Brass Panels, Shingles and Solar
Glass have little to feed. The Electric Motor (2.2) gives FE a big job; these come after.

- **Electric Sprinkler** - an FE-powered Kinetic Sprinkler, so a greenhouse can run entirely
  on its own Solar Glass roof.
- **Electric Heater** - FE heats a Create boiler (passive heat at low FE/t, superheat at
  high). Competes with the Heat Battery, so only if it's clearly more expensive per heat.

## Solar chain depth

- **Visible output scaling** - goggle readout of current vs peak output, with rain/snow/night
  penalties shown explicitly.
- **Parabolic trough** - a linear mid-tier between the Solar Heater and the Solar Power Tower.
  Overlaps both, so low priority.
- **Stirling dish concentrator** - direct SU/FE from a focused dish, no molten salt loop.
  Overlaps the Solar Heater and tower, so low priority.

## Geothermal

Vents are meant to be scarce, so ideas here should make a natural vent worth more rather than
let geothermal work anywhere.

- **Geyser Collector** - for players who like the eruptions: sits beside an uncapped vent and
  catches each eruption as a big burst of Steam into its tank, keeping the eruptions. Lower
  output than the Well on average, but bursty, so it pairs with storage. Lower priority.
- **Geothermal greenhouse heating** (real: Iceland grows bananas this way) - a Greenhouse
  with a capped vent or Well inside, or Steam piped to its controller, grows faster or lets
  crops grow in cold biomes. Ties into the Greenhouse.
- **Hot Water** - the Well's spent water could come out as Hot Water for the Seebeck generator
  (see Biggest gaps), if that gets built.
- Skipped: ground-source heat pumps and geothermal that works anywhere, since vents are meant
  to be scarce. A vent heating a Create boiler directly competes with the Heat Battery.

## Modpack support

KubeJS recipes and data-driven fuels are in (2.3). What's left:

- **Shorter script syntax** - a `kubejs/recipe_mappings.json` so scripts can write
  `event.solarpunkFermenting(...)` instead of `event.recipes.solarpunk.fermenting(...)` (keep the
  mod prefix: mapping names are shared with every mod), and `.aerobic()` as a no-argument switch
  like Create's `.heated()` instead of `.aerobic(true)`. Mapping support would go in the
  library's `KubeRecipeSchemaProvider` so other addons get it too.
- **More recipe types** - Solar Power Tower output is still hardcoded, so modpacks can't change
  it.
- **Pollution sources as a data map** - they're a tag plus a config list now; a data map on
  block entity types would let datapacks and KubeJS set how much each source pollutes, like
  the fuels.

## Mod compat

- **Farmer's Delight Rich Soil** - a Kinetic Sprinkler spraying Rich Fertilizer could slowly
  turn the dirt it waters into Rich Soil.

## Particle Accelerator

- **More recipes over time**, especially turning waste or byproducts into useful materials.

## Grid management

Lower priority: a lot of UI work, Create's own overstress already handles overload, and
Display Links cover most monitoring.

- **Grid controller** - priority routing, load shedding, comparator output on charge level.
- **Energy monitor block** with an output-over-time graph GUI.
- **Brownout behavior** when demand exceeds supply.

## Wires

- **Wires to and between Aeronautics contraptions** - right now a wire can't join a contraption
  to the world, or two contraptions to each other. Being able to would be very cool: power a
  docked airship from a ground station's solar roof, tow a battery barge, or string lights
  between two moving ships. Tricky, because a block on a Sable sub-level lives at plot
  coordinates, not its real position: a wire would have to know which sub-level each end is on
  and map it to the real world every frame (`SableCompat.placement()` already does that for the
  sun), the renderer would draw a wire whose length and sag change as the ship moves, and the
  wire would need to snap and drop its items when the ends move further apart than its tier
  allows. The network search also only walks loaded connectors by position, so it would need
  to follow an end onto a sub-level.

## Solarpunk building / aesthetic

Pure decoration drifts from the mod's power focus, so the best ideas here also do something
small: make power, absorb pollution, give light, or use up a byproduct. Blocks that are only
decorative should at least come from the mod's own materials (Salt, Biochar, Ash, Lithium).

- **More Abandoned Village pieces** - it has 6 buildings around the ruined solar tower. A few
  small pieces (a broken streetlamp, a rusted Kinetic Sprinkler in a dead field of Coarse Dirt,
  Dead Grass Blocks and Dead Bushes) would fill the gaps along the streets, and a second centre
  piece in `abandoned_village/center/` would vary the middle.

## Seasonal events

Already in: model and texture swaps (`client/SeasonalModels`), holiday colours for geyser steam,
Trellis flowers and the Garden Light's glow (`util/SeasonalColors`), and Christmas lights on
wires. What's left needs new art.

- **Easter** - little decorated eggs hidden on the Trellis. Rare chance of an egg item popping
  out of a harvested crop.
- **Halloween** - Garden Lights become carved pumpkin lanterns (the orange glow is done) that
  flicker, cobwebs on the railings, bats perched on the solar panels.
- **St. Patrick's Day** - clovers on the Trellis.
- **April Fools' (Apr 1)** - a chaos pick. Solar panels show a moon or a smiley face, Garden
  Lights look upside down, or the geyser cap has googly eyes.
- **Earth Day (Apr 22)** - solar panels get a globe or leaf pattern, and moss or flowers grow
  over Rammed Earth.
- **Day of the Dead** - papel picado (cut-paper bunting) strung on the railings.
- **Pride Month** - rainbow ribbons on the railings. Garden Lights that slowly cycle through
  the rainbow (they're a fixed colour per block now; cycling needs a renderer). Other pride
  flags (trans, bi, etc.) as random variants per block.
- **New Year's** - confetti on the solar panels.
