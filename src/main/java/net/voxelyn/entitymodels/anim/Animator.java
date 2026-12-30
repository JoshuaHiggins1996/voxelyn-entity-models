package net.voxelyn.entitymodels.anim;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.voxelyn.api.client.ClientContext;
import net.voxelyn.api.client.render.RenderStateKey;
import net.voxelyn.api.client.render.WorldRenderEvents;
import net.voxelyn.api.client.render.entity.EntityRenderEvents;
import net.voxelyn.api.client.render.entity.ModelPoseEvents;
import net.voxelyn.entitymodels.jem.JemData;
import net.voxelyn.entitymodels.jem.PartData;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Runs the animations of resource packs' models as the game draws them. */
public final class Animator {
    private static final Logger LOGGER = LoggerFactory.getLogger("Voxelyn Entity Models");
    static int frame;
    private static RenderStateKey<Live> live;

    private Animator() {}

    /** A model part's children, with the animations of the model. The part itself can't carry anything more. */
    public static final class Carrier extends HashMap<String, ModelPart> {
        private transient @Nullable Rig rig;
        /** The game's parts that the pack put its own shapes in place of. */
        private transient Set<ModelPart> replaced = Set.of();
    }

    public static void start(ClientContext ctx) {
        live = ctx.entityRendering().renderStateKey(Identifier.fromNamespaceAndPath("entity_models", "live"));
        ctx.entityRendering().renderStateData(live, Entity.class, Live::new);
        ctx.events().listen(ModelPoseEvents.Posed.class, Animator::posed);
        ctx.events().listen(EntityRenderEvents.Extract.class, Mushrooms::extracted);
        ctx.events().listen(EntityRenderEvents.Post.class, e -> {
            Live entity = live.get(e.state());
            if (entity != null && entity.after != null) {
                entity.after.run();
                entity.after = null;
            }
        });
        ctx.events().listen(WorldRenderEvents.Extract.class, e -> {
            if (++frame % 1000 == 0) {
                Memory.forgetUnseen();
            }
        });
    }

    /**
     * Gives a built model its pack's animations. Throws {@link IllegalArgumentException}
     * when they can't be read.
     */
    public static void animate(ModelPart root, JemData jem, Map<PartData, ModelPart> built,
            @Nullable Map<String, String> partNames, ResourceManager resources, Identifier file) {
        Set<ModelPart> replaced = Collections.newSetFromMap(new IdentityHashMap<>());
        root.getAllParts().forEach(part -> {
            for (PartData data : jem.models) {
                if (!data.attach && part.children.containsValue(built.get(data))) {
                    replaced.add(part);
                }
            }
        });
        ((Carrier) root.children).replaced = replaced;
        String path = file.getPath();
        Identifier properties = Identifier.tryBuild(file.getNamespace(), path.substring(0, path.lastIndexOf('.')) + ".properties");
        Rig rig = new Rig(root, jem, built, partNames, properties == null ? null : Rules.read(resources, properties));
        if (!rig.missing.isEmpty()) {
            LOGGER.info("{}: not known, so taken as 0 or left out: {}", file, rig.missing);
        }
        if (rig.isEmpty()) {
            return;
        }
        carry(root, rig);
        ModelPart inner = root.children.get("root");
        if (inner != null) {
            carry(inner, rig);
        }
        LOGGER.info("{}: {} animations", file, rig.lines());
    }

    private static void carry(ModelPart part, Rig rig) {
        ((Carrier) part.children).rig = rig;
    }

    private static void posed(ModelPoseEvents.Posed event) {
        ModelPart root = event.model().root();
        Live entity = event.state() instanceof EntityRenderState state ? live.get(state) : null;
        if (!(root.children instanceof Carrier carrier) || carrier.rig == null) {
            if (entity != null && entity.limbs != null && event.model() instanceof HumanoidModel<?> armour) {
                entity.limbs.apply(armour, root.children instanceof Carrier custom ? custom.replaced : Set.of());
            }
            return;
        }
        Rig rig = carrier.rig;
        boolean submitting = entity != null && !entity.done.containsKey(rig);
        rig.pose(entity != null ? entity : new Live(null, 0), event.state());
        rig.passOn(root);
        if (submitting) {
            if (entity.limbs == null && event.model() instanceof HumanoidModel<?> humanoid) {
                entity.limbs = Limbs.of(humanoid);
            }
            Runnable after = rig.anchors.place(event.model(), event.state());
            if (after != null) {
                entity.after = after;
            }
        }
    }
}
