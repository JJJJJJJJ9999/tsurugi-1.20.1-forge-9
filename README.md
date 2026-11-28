# Tsurugi (Muramasa-style power armor) – Forge 1.20.1 + NeoForge 1.21.1

Two sibling projects with identical gameplay:

- `tsurugi-forge-1.20.1/` – Forge 47.3.0, Java 17, ForgeGradle 6
- `tsurugi-neoforge-1.21.1/` – NeoForge 21.1.172, Java 21, ModDevGradle

## Build

```
cd tsurugi-forge-1.20.1      # or tsurugi-neoforge-1.21.1
gradle wrapper --gradle-version 8.8   # once, if you have no wrapper
./gradlew build               # jar ends up in build/libs/
./gradlew runClient           # to test
```

**Not compiled yet.** I had no network access, so neither project has been built or run.
Expect to fix a few API mismatches. The plugin versions (`net.neoforged.moddev` 1.0.21,
NeoForge 21.1.172) may also need bumping to current ones.

## Gameplay

**Crafting**
- **Tsurugi Core**: 4 iron ingots (corners), 4 redstone (edges), 1 diamond (center).
- **Tsurugi Briefcase (Mass-Produced)**: the core surrounded by 8 leather. The briefcase is the item you carry and use.

**Carrying the briefcase** (anywhere in the inventory) turns on the sensors, range 40 blocks (64 when piloting).
Flagged entities get a see-through outline box, plus an action-bar summary and a chime for new threats:

| Colour | Meaning |
|---|---|
| Orange | Hostile (`Enemy` or MONSTER category, so modded mobs are included) |
| Red | Any mob targeting a player, or aggressive |
| Yellow | Acting: swinging its arm (mining/attacking, including other players and modded miners), a player who just broke a block, an Enderman carrying a block |
| Magenta | Danger: fusing creeper, lit TNT |
| Purple | Any living entity added by another mod (not `minecraft:`), hostile or not. Turns **red** if it is targeting a player or flagged aggressive |

Your own pets, team members and player-made iron golems are ignored.

**Keys**: `B` open Tsurugi storage, `V` call/dismiss the Tsurugi, `R` hold for flight and thrusters, `G` toggle sensor ESP (through walls on/off; default on), `X` hold to fire the arm cannons.

**Boarding**: right-click the briefcase, or press `V`. You get the four armor pieces and the Type-00 blade.
Displaced armor goes back to your inventory. Disengage the same way. Suit pieces cannot be dropped, and the
suit dissolves if you lose the briefcase.

**Size and camera**: a piloted player is 20% bigger (model, hitbox and camera height), so you stand taller than normal and need to crouch through 2-high gaps.

**Movement**: +50% speed, a jump of about 5.6 blocks (clears 5), and 2 blocks of step height. All of it needs power.

**Boosters**:  and four booster pods sit on the back. Whenever you are flying (gliding or thrusting), they shoot flame and smoke.

**Armor**: 24 armor points, 4 toughness, 0.2 knockback resistance, unbreakable. Fall damage is cut heavily
(first 20 blocks free, then 25%). Elytra-style wall crashes do 25% damage. The chest frame is an elytra, so
jump in the air to glide.

**Flight and thrusters**: hold `R`. On the ground you launch upward; once airborne you enter elytra flight and the thrusters accelerate you in the direction you look (releasing `R` keeps you gliding). Flame, smoke and sound effects play.

**Arm cannons**: hold `X` to auto-fire energy rounds (4 shots per second, 20 damage each (one-shots a zombie), 64 block range, large fast projectiles at 200 blocks/s with a tracer streak) from alternating arms (bright golden tracers). Ammo is free, but every shot costs 0.15 exhaustion on top of the normal drain, about 11 extra hunger points per minute of continuous fire.

**Blade, left click**: a long slash that follows your flick. Flick the mouse horizontally, vertically or
diagonally just before clicking and the cut takes that orientation (snapped to 0/45/90/135 degrees; with no flick
it's the diagonal downward cut).
- Cuts a line about 9 blocks long, 2 blocks deep, following the surface.
- Cuts almost everything: dirt, wood, stone, deepslate, concrete, glass. It will not touch bedrock and other unbreakables, obsidian-class blocks (hardness 50 or more), ores, ancient debris, or block entities (chests, furnaces, spawners). Cut blocks drop their items.
- Breaks go through `destroyBlock`, so claim and protection mods can veto them.
- Hits every living thing in the blade's plane within about 8.5 blocks.
- Damage is 20 at a standstill and rises with your speed, +20 per block/tick (sprinting is about +6; boosting or gliding reaches the 40 cap). The cap is 40, and the action bar shows the number ("Impact 31").
- The blade is 20 attack power as a plain weapon (out of power), with +4.5 reach.
- 0.6 s cooldown after hitting something; only 0.05 s when the swing hits nothing but air or blocks.

**Tsurugi storage**: while wearing the suit, a **Tsurugi Storage** button appears above the top-right of your inventory
screen (or press `B`). It opens a private 54-slot inventory (`ROWS` in `TsurugiStorage`). Free: no hunger cost. Contents are saved with
the player, survive logout/respawn, and drop on death unless `keepInventory` is on. It closes when the suit comes off; suit pieces
can't be stored in it.

**Diagnosis**: type `run diagnosis` in chat while suited. The Tsurugi scans for every harmful effect (blindness, poison, slowness, wither,
hunger, nausea, weakness, mining fatigue, levitation, darkness, unluck, plus harmful modded effects), removes them at once and reports in
chat what it found and what it cleared. Free: no hunger cost. Neutral effects such as Bad Omen are left alone.

**Names and player boxes**: every ESP box shows the entity's name on top, drawn over blocks. While you carry the briefcase, every other player on screen also gets a continuous blue box (plus the usual flag colour inside it if they are doing something).

**Locate**: type `locate X Y` in chat while suited (no slash). `X` is `feature`, `jigsaw`, `template` or `structure` (as in `/place`), `Y` is an id of that kind, vanilla or modded, e.g. `locate structure minecraft:stronghold`. Free: no hunger cost. Click the coordinates in the reply to copy them.
- `structure`: the real nearest one (same search as `/locate structure`, 100 chunks).
- `jigsaw`: nearest structure that uses that template pool, directly or through its jigsaw connections.
- `template`: nearest structure that can contain that template (via the pools it is in, or the structure named by its folder).
- `feature`: nearest biome that can generate it (features have no stored positions). Accepts configured or placed feature ids.
- The pool/template index is built the first time a jigsaw or template lookup runs, so that first one can pause briefly on big modpacks.

**Chat autocomplete**: after typing `locate ` a box above the chat bar lists the kinds, and after the kind it lists matching ids (modded ones too). `Tab` completes the highlighted entry, `Up`/`Down` move the highlight. Only active while you carry the briefcase.

**Power**: runs on your hunger bar.
- Wearing the suit: 0.002 exhaustion per tick, which is about 0.6 hunger per minute.
- Gliding: 0.15 exhaustion per second.
- Slash: free (no hunger cost, including the blocks it cuts).
- Storage, diagnosis and locate: free.
- Arm cannons: 0.15 exhaustion per shot.
- Thruster: 0.02 exhaustion per tick (about 6 hunger per minute of continuous boosting).
- Below 5 hunger points, the thruster, slash and flight shut down. This protects you from starving.
  Armor stays on, and the blade behaves as a normal heavy sword.
- Creative mode is free.

Balance constants are at the top of `TsurugiSuit` and `SlashHandler`.

## Known limitations

- Cannon tracers and booster exhaust ignore the Particles video setting (they show on Minimal). Exhaust within 3.5 blocks of the camera is culled so it never fills the screen.
- Textures are generated placeholders: pixel-art icons and a procedural armor skin.
- Wings: the vanilla elytra wings show while the suit is powered, because the chest frame counts as an elytra.
- Armor you were wearing is returned to the inventory on boarding, but is not re-equipped on disengage.
- Slash direction comes from client mouse movement and is trusted by the server.
- Config uses constants, not config files.
