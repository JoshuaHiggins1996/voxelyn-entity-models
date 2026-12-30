package net.voxelyn.entitymodels.anim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class FormulaTest {
    private static final Map<String, Float> VALUES = Map.of("age", 10f, "limb_speed", 0.5f, "is_child", 0f,
            "is_hurt", 1f, "varb.21_2_plus", 3f, "head2:jaw.rx", 0.25f, "2nd.tx", 7f);

    private static float of(String formula) {
        return Formula.read(formula, name -> {
            Float value = VALUES.get(name);
            if (value == null) {
                throw new IllegalArgumentException(name);
            }
            return live -> value;
        }).get(null);
    }

    @Test
    void sums() {
        assertEquals(7, of("1 + 2 * 3"));
        assertEquals(9, of("(1+2)*3"));
        assertEquals(-4, of("2-3-3"));
        assertEquals(1, of("10 % 3"));
        assertEquals(2, of("-(-2)"));
        assertEquals(6, of("3--3"));
        assertEquals(-0.5f, of("-limb_speed"));
        assertEquals(0.5f, of(".5"));
    }

    @Test
    void namesWithDotsColonsAndDigits() {
        assertEquals(4, of("varb.21_2_plus+1"));
        assertEquals(0.5f, of("head2:jaw.rx*2"));
        assertEquals(7, of("2nd.tx"));
    }

    @Test
    void trueAndFalse() {
        assertEquals(1, of("!is_child && age >= 10"));
        assertEquals(0, of("is_child || age != 10"));
        // One level, left to right: (true || false) && false
        assertEquals(0, of("true || false && false"));
        assertEquals(1, of("true && 1 < 2"));
    }

    @Test
    void functions() {
        assertEquals(1, of("sin(pi/2)"), 1e-6);
        assertEquals(180, of("todeg(pi)"), 1e-3);
        assertEquals(2, of("clamp(5, 0, 2)"));
        assertEquals(0, of("clamp(-5, 0, 2)"));
        assertEquals(3, of("max(1, 3, 2)"));
        assertEquals(1, of("min(3, 1, 2)"));
        assertEquals(0, of("sqrt(-4)"));
        assertEquals(1, of("between(age, 10, 12)"));
        assertEquals(1, of("equals(age, 10.05, 0.1)"));
        assertEquals(1, of("in(age, 3, 10)"));
        assertEquals(15, of("lerp(0.5, 10, 20)"));
    }

    @Test
    void ifTakesSeveralPairs() {
        assertEquals(1, of("if(is_hurt, 1, 2)"));
        assertEquals(2, of("if(is_child, 1, is_hurt, 2, 3)"));
        assertEquals(3, of("if(is_child, 1, is_child, 2, 3)"));
        assertThrows(IllegalArgumentException.class, () -> of("if(is_child, 1, is_hurt, 2)"));
    }

    @Test
    void aSeedAlwaysGivesTheSameRandomNumber() {
        assertEquals(of("random(5)"), of("random(2+3)"));
        for (int i = 0; i < 1000; i++) {
            float value = Formula.random(i);
            assertTrue(value >= 0 && value <= 1, () -> value + "");
        }
    }

    @Test
    void brokenFormulasSayWhatIsWrong() {
        for (String bad : new String[]{"", "1 +", "sin(", "sin()", "(1", "1 2", "nothing(1)", "#", "clamp(1,2)", "unknown_name", "1 = 2"}) {
            assertThrows(IllegalArgumentException.class, () -> of(bad), bad);
        }
    }

    @Test
    void endlessFormulasAreRefusedAndLongOnesAreNot() {
        assertThrows(IllegalArgumentException.class, () -> of("(".repeat(5000) + "1" + ")".repeat(5000)));
        assertThrows(IllegalArgumentException.class, () -> of("1+".repeat(40_000) + "1"));
        assertEquals(1, of("-".repeat(20_000) + "1"));
        assertEquals(1, of("(".repeat(100) + "1" + ")".repeat(100)));
    }

    @Test
    void rememberedValues() {
        Memory memory = new Memory();
        int a = Memory.number("var.a"), b = Memory.number("var.b" + "x".repeat(3));
        assertEquals(0, memory.get(a));
        memory.set(a, 2);
        memory.set(b + 500, 3);
        assertEquals(2, memory.get(a));
        assertEquals(3, memory.get(b + 500));
        assertEquals(a, Memory.number("var.a"));
    }

    @Test
    void rulesByData() {
        CompoundTag data = new CompoundTag();
        data.putBoolean("Pumpkin", true);
        data.putBoolean("HasNectar", false);
        data.putString("Name", "Bob");
        assertTrue(Rules.fits(data, new String[]{"Pumpkin"}, "raw:1b"));
        assertTrue(Rules.fits(data, new String[]{"HasNectar"}, "0"));
        assertTrue(Rules.fits(data, new String[]{"Name"}, "Bob"));
        assertTrue(Rules.fits(data, new String[]{"sleeping_pos"}, "exists:false"));
        assertTrue(!Rules.fits(data, new String[]{"sleeping_pos"}, "exists:true"));
        assertTrue(!Rules.fits(data, new String[]{"Pumpkin", "deeper"}, "1"));
    }
}
