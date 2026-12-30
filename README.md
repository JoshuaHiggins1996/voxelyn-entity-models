# Voxelyn Entity Models

Custom entity models from resource packs on [Voxelyn](https://voxelyn.net), in the OptiFine CEM format: `.jem` model
files and the `.jpm` part files they refer to, in `assets/minecraft/optifine/cem/` (or `emf/cem/`).

A pack's model replaces or adds to the vanilla model's parts, and the pack's own animations move them: walking, looking
around, blinking and so on. Checked with Fresh Animations 1.11.3, which you download from its own page.

It is a client-side mod; servers do not need it. It does not need Voxelyn Entity Textures, and works alongside it.

## Credit and licence

This is a fork of **[Entity Model Features](https://github.com/Traben-0/Entity_Model_Features) by Traben**, being
ported from a Mixin mod for Fabric, Forge and NeoForge to a native Voxelyn mod. The file format handling, the part
name table and the model building rules are Traben's work. This fork is a separate mod: it is not Entity Model
Features, is not endorsed by its author, and problems with it belong in this project, not the original's issue
tracker or Discord.

Licensed under the GNU Lesser General Public License, version 3 or later (`LICENSE`), as the original. `NOTICE.md`
lists what was taken from upstream and what was changed.

## What works

| Feature | State |
| --- | --- |
| `.jem` files for vanilla model layers: `<model>.jem` for a main layer, `<model>_<layer>.jem` for others | Checked in game for `creeper.jem` |
| OptiFine part names (`headwear`, `left_arm`...) mapped to vanilla parts, for every model in upstream's table | Ported (table unchanged); creeper checked |
| Replace a part, or add to it with `"attach": true` | Checked in game |
| Boxes with box UV (`textureOffset`), per-face UV (`uvNorth`...), `sizeAdd`, `mirrorTexture` | Box and per-face UV checked in game; mirroring ported, not checked |
| `submodels` / `submodel`, `translate`, `rotate`, `scale`, `invertAxis` | Checked in game (scale not checked) |
| `.jpm` part files (`"model": "x.jpm"`), with OptiFine's path rules | Checked in game |
| Animations: every OptiFine function and operator, `var.`, `varb.` and `global_var.` variables, `this`, `part` and parts by name, `visible` and `visible_boxes` | All 216 animated models of Fresh Animations load with nothing unknown; about 80 mobs, babies included, looked at in game |
| `rule_index` from a `.properties` file: `blocks.n` and `nbt.n.*` (`raw:`, `exists:`) | Ported; rules with other conditions never fit |
| Armour follows a mob the pack animates, and the pack's own armour models (`zombie_baby_helmet`, or `helmet` for all) | Checked in game, babies too; the shared files only by unit test |
| Attachment points `right_handheld_item`, `left_handheld_item` (mobs with arms and legs) and `fox_item` | Checked in game |
| An empty `red_mushroom.png` or `brown_mushroom.png` hides the mooshroom's own mushrooms | Checked in game |
| Cold, warm and baby mobs, horse and wolf armour, saddles, collars, mob heads | Names mapped; most checked in game |
| Reloading resource packs (F3+T) rebuilds the models | By design (models are built at bake); not checked separately |

## Not ported

- **Model variants**: `creeper2.jem`, `creeper.properties` rules and switching model per entity (upstream shares
  Entity Texture Features' rule engine for this).
- **Model textures**: a `.jem` or part `texture` is ignored; the model is drawn with the entity's normal texture.
- `shadow_size`, `baseId`, where a leash is tied (`render.leash_*`), and the other attachment points (`head_item`,
  `villager_item`, `witch_item`, `panda_item`, `dolphin_item`, `enderman_block`, parrots on shoulders): the game puts
  those things where it always does.
- Upstream's special cases for block entity models that need a hint about which block is being baked (chests, signs,
  beds, banners), boats, player models and arms in first person.
- Models from other mods' namespaces, and working out part names for a model that is not in the table (parts are
  matched by their vanilla names then).
- The model exporter, config screens, debug tools, level-of-detail and culling options, and compatibility code for
  other mods (Sodium, Iris, physics mods).

## How it hooks the game

Entity Model Features uses about seventy Mixin classes. This mod uses:

- `ctx.entityModels().layerOverride((layer, root) -> newRoot)` (Voxelyn mod API, `net.voxelyn.api.client.render.entity`,
  added to Voxelyn alongside this port): called every time the game bakes a `ModelLayerLocation`. The mod looks for
  the layer's `.jem` and returns a rebuilt part tree. Every vanilla part keeps its name, position in the tree and
  pose, so vanilla's model classes and animation code work unchanged.
- An access widener (`entity_models.accesswidener`) to read a baked part's boxes and children.
- `ModelPoseEvents.Posed`, which fires after every `setupAnim` in both render phases: the animations run there. What was
  worked out when a mob is submitted is used again when it is drawn, so both come out the same.

## Building and testing

Needs a Voxelyn checkout (`voxelynDir` in `gradle.properties`) and JDK 25.

    gradlew build          # build/libs/voxelyn-entity-models-<version>.jar

The build runs unit tests for the formulas and for the limits on a model's size, as a server can send a resource pack: parts nested over 64
deep (a `.jpm` file that refers to itself), over 4,096 parts, 50,000 boxes or 512 uses of `.jpm` files. Such a model is
reported in the log and vanilla's is kept.

`testpack/voxelyn-entity-models-test` is a small resource pack written for this project: creepers get horns and a
brow on the head (submodels, rotation, per-face UV) and a tail attached to the body from a `.jpm` file.
`testpack/world-check.txt` sets the scene up in Voxelyn's dev client and takes screenshots.

## Screenshots

From `testpack/world-check.txt` (in `screenshots/`), run together with Voxelyn Entity Textures and its test pack:

- `emf-creepers.png`: three creepers (back, side, front) drawn from `creeper.jem`: horns and a brow on the head, a
  tail on the body. The orange pattern is the other mod's emissive overlay, which follows the custom model.
- `emf-creepers-dark.png`: the same at midnight without night vision.
