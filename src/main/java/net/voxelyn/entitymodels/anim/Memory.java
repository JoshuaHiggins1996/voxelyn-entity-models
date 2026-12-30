package net.voxelyn.entitymodels.anim;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * What one entity's animations remember from frame to frame: a pack's {@code var.} and {@code varb.} values. They go
 * by name and are shared by all the models of the entity, so a sheep's wool can follow what its body worked out.
 */
final class Memory {
    /** Frames an entity can go undrawn before it is forgotten. */
    private static final int KEEP_FRAMES = 2000;
    private static final int PAGE = 64;

    // Each name gets a number when a pack is read. A mob's names come together, so its values fill only a few pages.
    private static final Map<String, Integer> NUMBERS = new HashMap<>();
    private static final Map<UUID, Memory> ENTITIES = new HashMap<>();
    /** The {@code global_var.} values, shared by every entity. */
    static final Memory GLOBAL = new Memory();

    private float[][] pages = new float[0][];
    private int lastFrame;
    /** The entity's age in ticks when its animations last ran, for {@code frame_time}. */
    double lastAge = Double.NaN;
    int rule;
    int ruleTick = Integer.MIN_VALUE;

    static int number(String name) {
        synchronized (NUMBERS) {
            return NUMBERS.computeIfAbsent(name, k -> NUMBERS.size());
        }
    }

    static Memory of(UUID entity) {
        Memory memory = ENTITIES.computeIfAbsent(entity, k -> new Memory());
        memory.lastFrame = Animator.frame;
        return memory;
    }

    static void forgetUnseen() {
        for (Iterator<Memory> all = ENTITIES.values().iterator(); all.hasNext(); ) {
            if (Animator.frame - all.next().lastFrame > KEEP_FRAMES) {
                all.remove();
            }
        }
    }

    float get(int number) {
        int page = number / PAGE;
        return page < pages.length && pages[page] != null ? pages[page][number % PAGE] : 0;
    }

    void set(int number, float value) {
        int page = number / PAGE;
        if (page >= pages.length) {
            pages = java.util.Arrays.copyOf(pages, page + 1);
        }
        if (pages[page] == null) {
            pages[page] = new float[PAGE];
        }
        pages[page][number % PAGE] = value;
    }
}
