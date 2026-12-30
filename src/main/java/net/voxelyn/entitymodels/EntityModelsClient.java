package net.voxelyn.entitymodels;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.voxelyn.api.client.ClientContext;
import net.voxelyn.api.client.ClientModInitializer;
import net.voxelyn.entitymodels.anim.Animator;
import net.voxelyn.entitymodels.anim.Mushrooms;
import net.voxelyn.entitymodels.jem.JemData;
import net.voxelyn.entitymodels.jem.ModelNames;
import net.voxelyn.entitymodels.model.JemModelBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entry point: replaces a model layer's parts with a resource pack's {@code .jem} model whenever the game
 * bakes that layer (at start and on every resource reload). Written for Voxelyn Entity Models; Entity Model
 * Features does the same from a Mixin into {@code EntityModelSet.bakeLayer}.
 */
public final class EntityModelsClient implements ClientModInitializer {
    public static final String MOD_ID = "entity_models";
    private static final Logger LOGGER = LoggerFactory.getLogger("Voxelyn Entity Models");
    /** Where a pack's models are looked for, first match wins. */
    private static final String[] FOLDERS = {"emf/cem/", "optifine/cem/"};
    private static final ModelNames NAMES = new ModelNames();
    private static final Set<String> FAILED = new HashSet<>();

    @Override
    public void onInitializeClient(ClientContext ctx) {
        ctx.entityModels().layerOverride(EntityModelsClient::bake);
        Animator.start(ctx);
    }

    private static ModelPart bake(ModelLayerLocation layer, ModelPart root) {
        if (!"minecraft".equals(layer.model().getNamespace())) {
            return null; // models of other mods are not looked up yet
        }
        String path = layer.model().getPath();
        String name = "main".equals(layer.layer()) ? path : path + "_" + layer.layer();
        Mushrooms.forget(); // models are baked again whenever the packs change
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        try {
            for (String fileName : NAMES.of(name)) {
                Map<String, String> partNames = ModelNames.parts(name, fileName);
                for (String folder : FOLDERS) {
                    Identifier file = Identifier.tryBuild("minecraft", folder + fileName + ".jem");
                    if (file == null) {
                        continue;
                    }
                    JemData jem = JemData.read(resources, file, partNames);
                    if (jem != null) {
                        Collection<String> optifineParts = partNames == null ? Set.of() : partNames.values();
                        JemModelBuilder.Built built = JemModelBuilder.build(root, jem, optifineParts);
                        Animator.animate(built.root(), jem, built.parts(), partNames, resources, file);
                        LOGGER.info("Custom model {} for {}{}", file, layer,
                                partNames == null ? " (no OptiFine part names known: parts are matched by vanilla name)" : "");
                        return built.root();
                    }
                }
            }
        } catch (RuntimeException e) {
            if (FAILED.add(name)) {
                LOGGER.error("Custom model for {} is broken, vanilla's is kept", layer, e);
            }
        }
        return null;
    }
}
