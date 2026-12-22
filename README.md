# Dreamineer Department

A Fabric mod for **Minecraft Java 26.4.1** for building roller coasters and Disney-style dark rides.
You lay out a ride with invisible path blocks, then dress it up with scenery, decorative track and cart models.
It works alongside Axiom, so you can copy and paste whole track sections.

## Install

1. Open the repository's **Actions** tab, click the newest green **Build mod** run, and download
   **dreamineer-department-jar** under *Artifacts*. Unzip it to get `dreamineer-department-0.9.2.jar`.
2. Put that jar and **Fabric API** (for 26.4.1) in your `.minecraft/mods` folder.
3. Launch the Fabric 26.4.1 profile. Everything is in the **Dreamineer Department** creative tab.
   The first item there is the **Dreamineer Chest**: place it and open it to get one of every item in the mod
   (track pieces and cart models come in two bundles inside).
   `/dreamineer kit [players]` gives one too (handy in survival or on a server).

On a server, the server and every player need the mod.

## Build a ride in 2 minutes

1. Grab the **Ride Wrench**. While you hold it, the invisible ride blocks show up as icons.
2. Place an **Entrance Station**. Its arrow points the way you were facing: that's where the car leaves.
3. Place **Ride Path** blocks in a line from the station and back around to it. Like vanilla rails, each path
   block joins exactly two sides (a straight or a 90° corner) and shapes itself to the track next to it when you
   place it, so two tracks running side by side never mix. One-block climbs and drops connect automatically.
   With the wrench you can see each block's two joined sides as sparks; right-click a plain path block with the
   wrench to pick a different shape, or use `/dreamineer set shape north_east` (also works on control blocks).
   Blocks placed with `/fill` or Axiom that never got a shape still work: the car goes straight on, or turns onto
   track that points back at it.
4. Swap some path blocks for control blocks (see below), for example a **Speed Block**.
5. To ride, either:
   - right-click the station with anything but the wrench (it has a thin clickable pad at the bottom), or
   - set up a queue with a **Ride Activator** and **Ride Gates** (both invisible without the wrench):
     put the activator in the queue path and a row of gates (Ride Gates are two blocks tall, or use Animated Ride Gates) between the queue and the station. Walking into the
     activator brings a car to the nearest station (within 16 blocks) and opens the gates. Step onto the station to
     board; the car leaves after the station's boarding time and the gates close again. A called car waits for the station's
     despawn time (30 seconds by default). If you're already standing on the station when the activator fires (for example it's placed right
     above the station), you're seated and leave right away. Redstone pulses also fire the activator.
   Friends who click the same station during boarding join the same car (set seats with `/dreamineer set seats 2`).

When the car reaches a station, riders get off and the car **stays parked** there for the next riders: step back
onto the station to ride again. An empty parked car disappears after the station's despawn time
(`/dreamineer set despawn 60`, or `/dreamineer set despawn never`; default 30 seconds). Cars don't survive a server restart.

**Unload and load stations, like a real coaster:** make one station an unload station with `/dreamineer set mode unload`.
Riders get off there, and the empty car rolls on to the next station (a normal `load` station), where it parks and
waits for the next riders. If the path just ends, the car disappears there.
Riders can't hop off mid-ride (the lap bar is down); `/dreamineer leave` gets you out.

**Exit Station:** riders get off there. By default the empty car then rolls on round the track back to the entrance
station and parks for the next riders (wrench-click to switch it to "car disappears", or `/dreamineer set return false`).

## Ride operation

- **Ride Control Panel** (visible block): place it within 16 blocks of the entrance station and right-click it. Its
  buttons appear in chat: **Dispatch**, **Shut off / Turn on** (pauses every car where it is, riders stay seated),
  **EMERGENCY STOP** (removes every car on the ride), plus **Cart** (model) and **Cars** (1 to 6 cars on the ride).
  Cart and Cars only change while you hold the Ride Wrench. With 2+ cars, a new car pulls into the station once the
  last one has left, and cars hold back if they get within 3 blocks of the car ahead.
- **Ride Reset Button** (big red button): press it or power it with redstone to clear the ride: every car on the
  nearest station's ride and within 48 blocks is removed, riders get off, gates close and a shut-off ride is turned
  back on. Press it on your way out so idle carts don't cost performance. `/dreamineer reset [x y z]` does the same.
- **Lap Counter** (path block): the car disappears the Nth time it passes (riders are let off there). Wrench cycles
  1, 2, 3, 4, 5, 10, or `/dreamineer set laps 7`.

## Ride blocks

Every ride block is invisible, has no collision and only shows while you hold the wrench (main hand or off-hand:
with the wrench in your off-hand you can still break and place blocks with your main hand).
**Right-click with the wrench** to cycle the main setting. **Sneak + right-click** to read the settings.

| Block | What it does | Wrench cycles | Command (look at the block) |
|---|---|---|---|
| Ride Path | The path itself. Joins two sides like a rail. | Shape (straight or corner) | `/dreamineer set shape east_west` |
| Direction Block | Forces the next step in its arrow's direction, including up and down. It's a straight piece along its arrow, so direction blocks placed side by side don't mix. | Arrow direction | - |
| Speed Block | Car smoothly speeds up or slows down to this speed. Turns gravity off. | 1 to 24 blocks/sec | `/dreamineer set speed 6` |
| Stop Block | Car waits here | 1 to 20 seconds | `/dreamineer set wait 5` |
| Rotation Block | Car turns to face a direction while it keeps moving along the track | 0, ±45, ±90, ±135, 180° | `/dreamineer set rotate 90 2 relative` or `... absolute`, or `/dreamineer set look <x y z> 2` to keep facing a spot |
| Scene Trigger Block | Runs commands as the car passes. `@s` is the rider. Separate several with `&&`. | - | `/dreamineer set command playsound minecraft:entity.ghast.scream master @a ~ ~ ~ && particle minecraft:soul ~ ~2 ~ 1 1 1 0.02 40` |
| Lift Hill Block | Chain lift: pulls the car at a steady speed (with chain sounds) until the track tips downhill | 1 to 24 blocks/sec | `/dreamineer set speed 3` |
| Gravity Block | Coaster physics on: faster downhill, slower uphill | - | - |
| Loop Block | Vertical loop. The car goes up and over in a circle, then carries on from the block beside the entrance (1 block to the right by default), so continue your track from there. Give it room: the loop is twice the radius tall. | Radius 3 to 10 | `/dreamineer set loop 5 1` (radius, sideways shift: + right, - left) |
| Ride Activator | Not part of the path. Walking into it (or a redstone pulse) starts a ride from the nearest station for you and everyone standing on it. | Sneak-click shows which station it starts | - |
| Exit Station | Riders get off here; the empty car rolls back to the entrance (or disappears). | Return / disappear | `/dreamineer set return true` |
| Lap Counter | Car disappears on its Nth pass. | 1 to 10 laps | `/dreamineer set laps 3` |
| Ride Gate | Not part of the path. An invisible two-block-tall wall that opens while a car waits at the nearest station. | - | - |
| Animated Ride Gate | Visible one-block double swing gate (with a taller invisible collision so nobody hops it) that swings open and shut with the ride. | Look: iron, wooden, golden, queue | - |
| Entrance Station | Boarding, start and finish. Clicking it (without the wrench) boards. | Cart model | `/dreamineer set cart darkride:cart/mine_train`, `set wait 5` (boarding time), `set seats 2`, `set soundtrack <sound id>`, `set camera false`, `set despawn 60` (or `never`), `set mode unload` / `set mode load`, `set cars 2` |

Use `/dreamineer setat <x y z> ...` instead of `set` to change a block by its coordinates (handy in command blocks).

**Smooth turns:** the car rounds every corner on a curve from edge to edge of the corner block, and runs straight
along stair-step diagonals instead of zig-zagging. Your view turns with the car every frame (like riding a boat),
and you can still look around while it does.

**Rotation modes**: `relative` turns the car relative to the direction of travel (90 = face right, 180 = ride backwards).
`absolute` faces a compass angle (0 south, 90 west, 180 north, -90 east). `look` keeps the car pointed at a block as it rolls past.
By default the rider's view turns with the car; turn that off per station with `/dreamineer set camera false`.

### Controlling the car from a trigger block

These act on the car that `@s` is riding, so they work inside trigger commands:

- `/dreamineer car speed 2`
- `/dreamineer car pause 3`
- `/dreamineer car face 180 2` (relative) or `/dreamineer car face 90 1 absolute`
- `/dreamineer car look 120 66 340 2`

`/dreamineer board <station x y z> [players]` puts players on a ride from a command block.

Other commands: `/dreamineer reset [x y z]`, `/dreamineer info` (settings of the block you're looking at), `/dreamineer stop` (end every ride), `/dreamineer leave`.

## Scenery blocks

- **Track pieces** (steel, wooden and dark-ride styles; straight, curve and slope): visible track that sits on
  the block below it and **is ride path too**, so you can build a whole coaster out of them. Each piece faces the
  way you look when placing it; slopes rise toward that direction (place them going uphill) and the car rides up
  them smoothly.
- **Track on control blocks**: click any control block (speed, stop, station, loop...) with a track piece to draw
  that track on it, facing the way you're looking. Click again with the same piece to remove it. The block keeps
  working; it just looks like track now.
- **Moving Walkway**: carries anyone standing on it the way it faces. Sneak to stand still. The **Right Curve** and
  **Left Curve** pieces turn the flow 90°: place them facing the way people arrive.
- **Escalator (Up)** and **Escalator (Down)**: animated stair-shaped walkways. Place a staircase of them with the
  high step uphill (face uphill when placing); the up one carries you up, the down one carries you down.
- **Speaker**: plays a sound. Right-click to preview, power it with redstone to play once, or set a loop with the wrench
  or `/dreamineer set interval 20`. Choose the sound with `/dreamineer set sound minecraft:ambient.cave 1.0 1.0` and the
  range with `/dreamineer set range 24`. Use it for ambient zones and spooky one-shots.

## Park train

- **Train Track** is five blocks wide: rails three blocks apart, wooden ties one per block, and gravel ballast.
  Each piece is ride path, and the train runs down the middle block. Lay the **Straight** pieces in a line (the
  track sits on the block below it). **Slope** pieces climb one block per block, facing uphill.
- **Right Curve** and **Left Curve** are big sweeps with a 6.5-block radius. Place one where the straight ends,
  facing the way the train is going. The curve swings round over the next few blocks and ends 6 blocks ahead and
  7 to the side, and a straight piece is placed there for you to carry the line on from. Leave the blocks inside
  the sweep empty of other track. Trains can run through a curve in either direction.
- The track is drawn by display entities, because a block model can't be wider than three blocks. Each piece
  keeps its own displays in place, puts them back if they go missing (for example after copying the track with
  Axiom) and removes them when you break it.
- **Steam Train**: set a station's cart to `darkride:cart/steam_train` (wrench-click the station or use the
  Control Panel). An original old-time steam locomotive runs at the front and pulls an open passenger coach
  about 7.5 blocks behind it, following the same track round corners. Riders sit in the coach, which has low sides so you can see out. The train stops with
  the **coach** at the station (the locomotive waits further up the track), so riders board from the station
  block, and it unloads at exits and stations once the coach gets there. Leave about 8 blocks of track after a
  station for the locomotive. Both are sized to the
  five-wide train track: wheels on the rails, about 4 blocks wide and 5.5 tall. The locomotive is about 9.5 blocks
  long and the coach about 6.
  It whistles when it leaves the station, chuffs faster as it speeds up (with smoke puffing from the stack),
  hisses steam now and then, and rings its bell when it pulls into a station.

## Dreamineer Team maintenance cart

Place the **Dreamineer Team Maintenance Cart** item on the ground to park a little utility cart with
"DREAMINEER TEAM" lettering on the cargo bed. It's player-sized: about 1.6 blocks wide, 3.4 blocks long and
2.3 blocks tall to the roof.

- Right-click it to get in. **W/S** drive and reverse, **A/D** steer, **Jump** honks "beep beep", **Sneak** gets out.
  It climbs one-block steps and a second player can ride along.
- **Sneak + right-click** opens the 27-slot cargo bed.
- **Sneak + punch** an empty cart picks it back up as an item, cargo included.
- It's saved with the world, cargo included.

## Double-decker bus

Place the **Double-Decker Bus** item on the ground to park an old-fashioned open-platform double-decker: dark
green with a cream band and yellow wheels. It's about 2.9 blocks wide, 8 long and 5 tall.

- Right-click it to get on. The first person on takes the driver's seat (front right): **W/S** drive and reverse,
  **A/D** steer, **Jump** rings the conductor's bell ("ding ding"), **Sneak** gets off.
- Everyone else gets a seat: 6 downstairs and 8 upstairs.
- It climbs one-block steps, but it's tall: it needs 5 blocks of headroom and room to swing round.
- **Sneak + punch** an empty bus to pick it back up as an item.

## Cart models and Blockbench

Three carts ship with the mod: `darkride:cart/shell_pod`, `darkride:cart/mine_train` and `darkride:cart/coaster_car`
(plus `darkride:cart/none` for an invisible car).

The `blockbench/` folder has a `.bbmodel` project for each one. Open it in Blockbench, reshape and repaint it, then
**File > Export > Export Block/Item Model** over `src/main/resources/assets/dreamineer/models/item/cart/<name>.json`
and save the texture over `src/main/resources/assets/dreamineer/textures/item/cart/<name>.png`. Push the change and GitHub
rebuilds the jar.

Any item model works as a cart, including ones from your own resource pack: `/dreamineer set cart mypack:my_cart`.
Models face **north** (front toward -Z), and model height 8 is the bottom of the path block.

Custom sounds go in a resource pack as `.ogg` files; then use their ids in speakers, triggers and soundtracks.

## Not yet included

Auto-skinned track that follows the path, coupled multi-car trains, animated doors, turntables, the stretching room, and
GeckoLib animatronics. Display entities (`/summon item_display`) already work well for props in the meantime.

## For developers

- The command is `/dreamineer`; the old `/darkride` still works, so existing command blocks keep running.
- The mod's display name is Dreamineer Department, but its internal id is still `darkride` (block ids like
  `darkride:track`), so worlds built with earlier versions keep all their blocks.

- Java 25. `./gradlew build` makes `build/libs/dreamineer-department-<version>.jar`. `./gradlew runClient` opens a test game.
- `tools/generate_assets.py` regenerates textures, models, blockstates and the Blockbench files (needs Python + Pillow).
  It overwrites hand-edited assets, so remove an entry from it before re-running if you've customised that file.
- Code layout: `block/` blocks, `item/` the wrench, `ride/` the ride engine (`RideCar` moves one car, `RideManager`
  ticks them, `RideCommands` is `/dreamineer`). Effects and entity spawning go through vanilla commands (`ride/Cmd.java`)
  to keep the Minecraft-version-specific code small for future updates.
