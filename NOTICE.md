# Notice

Voxelyn Entity Models is a modified version of **Entity Model Features** by Traben
(source: https://github.com/Traben-0/Entity_Model_Features), used under the GNU Lesser General Public License,
version 3 or (at your option) any later version. This fork is its own, separate mod with its own name and mod id. It
is not Entity Model Features, is not endorsed by its author, and questions about it should not go to the original
mod's support channels.

Licence: `LICENSE` is copied unchanged from the upstream repository. It opens with "Copyright (c) 2022" (no name
given) and the standard "either version 3 of the License, or (at your option) any later version" grant, followed by
the LGPL v3 text. Upstream's README says "GNU Lesser Public License, version 3.0", its mod metadata `LGPL-3.0`, and
its Modrinth page `LGPL-3.0-only`; the licence file itself is the authority, so this fork is offered under LGPL
version 3 or later. The upstream source files carry no per-file copyright headers; copyright in the carried-over code
remains with Traben and the Entity Model Features contributors.

## What was taken

Forked from upstream commit `75b4e03` (2026-12-24), from `traben.entity_model_features.models`:

- `jem_objects/EMFJemData`, `EMFPartData`, `EMFBoxData` -> `jem/JemData`, `PartData`, `BoxData`
- the part name table of `EMFModelMappings` -> `jem/PartMappings` (the table is unchanged)
- `EMFCube` from `parts/EMFModelPartCustom` -> `model/JemCube`
- the rules of `parts/EMFModelPartRoot.addAndSetVariantOfJem`, `EMFModelPartVanilla` and `EMFModelPartCustom`
  -> `model/JemModelBuilder` (rewritten; each file's header says what it keeps)
- the names, defaults and meaning of animation functions and variables, and which parts of a file run in what order
  -> `anim/Formula`, `anim/Live`, `anim/Rig`, `anim/Rules` (written anew)
- `animation/state/EMFBipedPose` -> `anim/Limbs`; the names and meaning of `animation/EMFAttachment` -> `anim/Anchors`
- the file names of `EMFModel_ID` and `EMFModelHandler` -> `jem/ModelNames`

## What was changed

- Package `net.voxelyn.entitymodels`; mod id `entity_models`; name "Voxelyn Entity Models".
- Resolved for Minecraft 26.4 from upstream's multi-version source and adapted to 26.4.1 names.
- No Mixin. The game is reached through the Voxelyn mod API (`EntityModels.layerOverride`) and a two-line access
  widener (read access to `ModelPart.cubes` and `ModelPart.children`), which is a standard Voxelyn mod feature.
- Upstream builds `ModelPart` subclasses that can switch model variant and run animations every frame. This fork
  builds plain `ModelPart`s once when a layer is baked, and poses them after the game has.
- `JemCube` keeps its own faces and draws them itself instead of writing into vanilla's cube through a Mixin accessor.
- A model's depth, parts, boxes and `.jpm` files are limited (`jem/JemData`), so a pack can't describe an endless one.
- Everything else upstream has is not included yet (see README, "Not ported").
- No upstream art or language files are included. The test pack's models were written for this project.
