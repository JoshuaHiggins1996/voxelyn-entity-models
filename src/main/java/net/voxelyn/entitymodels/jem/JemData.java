package net.voxelyn.entitymodels.jem;

import com.google.gson.Gson;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedList;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.Nullable;

/**
 * A {@code .jem} file: an OptiFine format custom entity model (the field names are the file's keys).
 *
 * <p>From Entity Model Features' {@code EMFJemData} (LGPL-3.0, see NOTICE.md). The path rules for {@code .jpm}
 * references are upstream's (OptiFine's). Left out: model textures, shadow size, attachments, and collecting the
 * animations for the animation engine.
 */
@SuppressWarnings("CanBeFinal")
public class JemData {
    private static final Gson GSON = new Gson();
    // Far more than a real model has. A few .jpm files that refer to themselves or each other would otherwise
    // describe an endless one.
    private static final int MAX_DEPTH = 64;
    private static final int MAX_PARTS = 4096;
    private static final int MAX_BOXES = 50_000;
    private static final int MAX_FILES_READ = 512;

    public String texture = "";
    public int[] textureSize = null;
    public double shadow_size = 1.0;
    public LinkedList<PartData> models = new LinkedList<>();

    private transient ResourceManager resources;
    /** The folder the file is in, with a trailing slash, e.g. {@code optifine/cem/}. */
    private transient String folder;
    private transient String namespace;
    private transient int depth;
    private transient int parts;
    private transient int boxes;
    private transient int filesRead;

    /** Reads and prepares a {@code .jem} file, or returns null when there is none. Throws on a broken file. */
    public static @Nullable JemData read(ResourceManager resources, Identifier file, @Nullable Map<String, String> partNames) {
        Optional<Resource> resource = resources.getResource(file);
        if (resource.isEmpty()) {
            return null;
        }
        JemData jem;
        try (Reader reader = new java.io.InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            jem = GSON.fromJson(reader, JemData.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("can't read " + file + ": " + e.getMessage(), e);
        }
        if (jem == null) {
            throw new IllegalArgumentException(file + " is empty");
        }
        jem.resources = resources;
        jem.namespace = file.getNamespace();
        jem.folder = file.getPath().substring(0, file.getPath().lastIndexOf('/') + 1);
        jem.prepare(partNames);
        return jem;
    }

    private void prepare(@Nullable Map<String, String> partNames) {
        if (textureSize == null || textureSize.length != 2) {
            textureSize = new int[]{64, 32};
        }
        if (partNames != null) {
            for (PartData partData : models) {
                if (partData.part != null && partNames.containsKey(partData.part)) {
                    partData.originalPart = partData.part;
                    partData.part = partNames.get(partData.part);
                }
            }
        }
        for (PartData model : models) {
            model.prepare(textureSize, this);
        }
    }

    /** Called as each part starts to be prepared, before its submodels. Throws when the model is too big. */
    void enter() {
        if (++depth > MAX_DEPTH) {
            throw new IllegalArgumentException("submodels nested over " + MAX_DEPTH + " deep: does a .jpm file refer to itself?");
        }
        if (++parts > MAX_PARTS) {
            throw new IllegalArgumentException("over " + MAX_PARTS + " parts");
        }
    }

    void leave() {
        depth--;
    }

    void countBoxes(int count) {
        boxes += count;
        if (boxes > MAX_BOXES) {
            throw new IllegalArgumentException("over " + MAX_BOXES + " boxes");
        }
    }

    /** Reads a {@code .jpm} file a part names with {@code "model"}, or null when it is missing. */
    @Nullable PartData readPart(String pathIn) {
        Identifier file = resolve(pathIn, "jpm");
        if (file == null) {
            return null;
        }
        Optional<Resource> resource = resources.getResource(file);
        if (resource.isEmpty()) {
            return null;
        }
        if (++filesRead > MAX_FILES_READ) {
            throw new IllegalArgumentException("over " + MAX_FILES_READ + " uses of .jpm files");
        }
        try (Reader reader = new java.io.InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, PartData.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("can't read " + file + ": " + e.getMessage(), e);
        }
    }

    /*
     * OptiFine spec:
     *   "name" - (no '/' in name), look in current folder
     *   "./folder/name" - relative to current folder
     *   "~/folder/name" - relative to folder "assets/minecraft/optifine/"
     *   "folder/name" - relative to folder "assets/minecraft/"
     *   "mod:folder/name" - resolves as "assets/mod/folder/name"
     */
    private @Nullable Identifier resolve(String pathIn, String extension) {
        if (pathIn == null || pathIn.isBlank()) return null;
        String path = pathIn.trim();
        if (!path.endsWith('.' + extension)) path += '.' + extension;
        if (path.contains(":")) {
            return Identifier.tryParse(path);
        }
        if (!path.contains("/")) {
            path = folder + path;
        } else if (path.startsWith("./")) {
            path = folder + path.substring(2);
        } else if (path.startsWith("~/")) {
            path = "optifine/" + path.substring(2);
        }
        return Identifier.tryBuild(namespace, path);
    }
}
