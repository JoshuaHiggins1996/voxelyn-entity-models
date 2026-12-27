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
import net.voxelyn.entitymodels.jem.JemData;
import net.voxelyn.entitymodels.jem.PartMappings;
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
    private static final Set<String> FAILED = new HashSet<>();

    @Override
    public void onInitializeClient(ClientContext ctx) {
        ctx.entityModels().layerOverride(EntityModelsClient::bake);
    }

    private static ModelPart bake(ModelLayerLocation layer, ModelPart root) {
        if (!"minecraft".equals(layer.model().getNamespace())) {
            return null; // models of other mods are not looked up yet
        }
        String path = layer.model().getPath();
        String name = "main".equals(layer.layer()) ? path : path + "_" + layer.layer();
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        try {
            Map<String, String> partNames = partNames(name);
            for (String folder : FOLDERS) {
                Identifier file = Identifier.tryBuild("minecraft", folder + name + ".jem");
                if (file == null) {
                    continue;
                }
                JemData jem = JemData.read(resources, file, partNames);
                if (jem != null) {
                    Collection<String> optifineParts = partNames == null ? Set.of() : partNames.values();
                    ModelPart built = JemModelBuilder.build(root, jem, optifineParts);
                    LOGGER.info("Custom model {} for {}{}", file, layer,
                            partNames == null ? " (no OptiFine part names known: parts are matched by vanilla name)" : "");
                    return built;
                }
            }
        } catch (RuntimeException e) {
            if (FAILED.add(name)) {
                LOGGER.error("Custom model for {} is broken, vanilla's is kept", layer, e);
            }
        }
        return null;
    }

    /** OptiFine's part names for a model, trying the adult model's for a baby's. Null: not a model OptiFine knows. */
    private static Map<String, String> partNames(String name) {
        Map<String, String> names = PartMappings.of(name);
        if (names == null && name.contains("_baby")) {
            names = PartMappings.of(name.replace("_baby", ""));
        }
        return names;
    }
}
