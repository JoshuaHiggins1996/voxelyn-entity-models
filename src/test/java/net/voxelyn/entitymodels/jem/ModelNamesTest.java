package net.voxelyn.entitymodels.jem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ModelNamesTest {
    @Test
    void armourUsesTheWearersFileThenTheSharedOne() {
        assertEquals(List.of("zombie_baby_helmet", "helmet"), new ModelNames().of("zombie_baby_helmet"));
    }

    /** Fresh Animations draws a baby's helmet on "headwear", the game's "hat". Unknown, the helmet vanished. */
    @Test
    void armourPartsHaveOptifineNames() {
        for (String name : List.of("zombie_baby_helmet", "piglin_baby_chestplate", "husk_baby_leggings", "drowned_baby_boots")) {
            Map<String, String> parts = ModelNames.parts(name, name);
            assertNotNull(parts, name);
            assertEquals("hat", parts.get("headwear"), name);
        }
    }

    @Test
    void horseArmourIsNotAPieceOfArmour() {
        assertEquals(List.of("horse_armor"), new ModelNames().of("horse_armor"));
    }
}
