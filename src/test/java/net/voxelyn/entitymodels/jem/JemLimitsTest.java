package net.voxelyn.entitymodels.jem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.junit.jupiter.api.Test;

/**
 * A few small files in a resource pack, which a server can send, must not be able to describe an endless model. A
 * refused one throws IllegalArgumentException, which the client answers by keeping vanilla's model.
 */
class JemLimitsTest {
    private final Map<String, String> files = new HashMap<>();

    @Test
    void ordinaryModelsStillLoad() {
        jem("{'part': 'head', 'model': 'horn', 'translate': [1, 2, 3]}, {'part': 'body', 'model': 'horn'}, {'part': 'leg', 'model': 'missing'}");
        file("horn.jpm", "{'boxes': [{'textureOffset': [0, 0], 'coordinates': [0, 0, 0, 1, 1, 1]}], 'submodels': [{'model': 'tip'}]}");
        file("tip.jpm", "{'submodel': {'id': 'point'}}");
        JemData jem = read();
        assertEquals(3, jem.models.size());
        for (int i = 0; i < 2; i++) {
            PartData horn = jem.models.get(i);
            assertEquals(1, horn.boxes.length);
            assertEquals("EMF_point", horn.submodels.getFirst().submodels.getFirst().id);
        }
        assertEquals(2, jem.models.getFirst().translate[1]);
    }

    @Test
    void aFileThatRefersToItselfIsRefused() {
        jem("{'part': 'head', 'model': 'a'}");
        file("a.jpm", "{'submodels': [{'model': 'a'}]}");
        refused();
    }

    @Test
    void filesThatReferToEachOtherAreRefused() {
        jem("{'part': 'head', 'model': 'a'}");
        file("a.jpm", "{'submodel': {'model': 'b'}}");
        file("b.jpm", "{'submodel': {'model': 'a'}}");
        refused();
    }

    @Test
    void filesThatMultiplyAreRefused() {
        jem("{'part': 'head', 'model': 'f0'}");
        for (int i = 0; i < 20; i++) {
            String next = "{'model': 'f" + (i + 1) + "'}";
            file("f" + i + ".jpm", "{'submodels': [" + next + ", " + next + ", " + next + ", " + next + "]}");
        }
        refused();
    }

    @Test
    void manyUsesOfABigFileAreRefused() {
        jem(repeat("{'part': 'head', 'model': 'big'}", 200));
        file("big.jpm", "{'boxes': [" + repeat("{'textureOffset': [0, 0], 'coordinates': [0, 0, 0, 1, 1, 1]}", 2000) + "]}");
        refused();
    }

    private static String repeat(String what, int times) {
        return (what + ",").repeat(times - 1) + what;
    }

    private void refused() {
        assertThrows(IllegalArgumentException.class, () -> assertTimeoutPreemptively(Duration.ofSeconds(2), this::read));
    }

    private void jem(String models) {
        file("creeper.jem", "{'models': [" + models + "]}");
    }

    private void file(String name, String json) {
        files.put("minecraft:optifine/cem/" + name, json.replace('\'', '"'));
    }

    private JemData read() {
        ResourceManager resources = (ResourceManager) Proxy.newProxyInstance(ResourceManager.class.getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("getResource")) {
                        throw new UnsupportedOperationException(method.getName());
                    }
                    String json = files.get(args[0].toString());
                    return json == null ? Optional.empty() : Optional.of(new Resource(null,
                            () -> new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))));
                });
        return JemData.read(resources, Identifier.parse("minecraft:optifine/cem/creeper.jem"), null);
    }
}
