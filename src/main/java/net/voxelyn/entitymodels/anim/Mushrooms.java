package net.voxelyn.entitymodels.anim;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.MushroomCowRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.voxelyn.api.client.render.entity.EntityRenderEvents;

/**
 * Leaves out the mushrooms the game puts on a mooshroom when a pack asks for it with an empty
 * {@code textures/entity/cow/red_mushroom.png} (or brown), as a pack whose model has mushrooms of its own does.
 */
public final class Mushrooms {
    private static final Map<MushroomCow.Variant, Boolean> HIDDEN = new EnumMap<>(MushroomCow.Variant.class);

    private Mushrooms() {}

    /** The resource packs may have changed. */
    public static void forget() {
        HIDDEN.clear();
    }

    static void extracted(EntityRenderEvents.Extract event) {
        if (event.state() instanceof MushroomCowRenderState cow && HIDDEN.computeIfAbsent(cow.variant, Mushrooms::hidden)) {
            cow.mushroomModel.clear();
        }
    }

    private static boolean hidden(MushroomCow.Variant variant) {
        Identifier file = Identifier.withDefaultNamespace("textures/entity/cow/" + variant.getSerializedName() + "_mushroom.png");
        var texture = Minecraft.getInstance().getResourceManager().getResource(file);
        if (texture.isEmpty()) {
            return false;
        }
        try (InputStream in = texture.get().open(); NativeImage image = NativeImage.read(in)) {
            for (int pixel : image.getPixels()) {
                if (pixel >>> 24 != 0) {
                    return false;
                }
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
