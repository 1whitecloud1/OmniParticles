package com.whitecloud233.modid.omniparticles.form;

import java.util.ArrayList;
import java.util.List;

/** The immutable numbered lattice shared by the appearance layer and future claim ports. */
public final class GrainBodyLayout {
    public static final int SIZE = 1728;

    public enum Part {
        LEFT_LEG(4, 12, 4), RIGHT_LEG(4, 12, 4), BODY(8, 14, 4),
        LEFT_ARM(4, 12, 4), RIGHT_ARM(4, 12, 4), HEAD(8, 8, 8);

        private final int x;
        private final int y;
        private final int z;

        Part(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public int columns() { return x; }
        public int rows() { return y; }
        public int layers() { return z; }
    }

    public record Cell(int id, Part part, int x, int y, int z) {
        public float u() { return (x + .5f) / part.columns(); }
        public float v() { return (y + .5f) / part.rows(); }
        public float w() { return (z + .5f) / part.layers(); }
    }

    private static final List<List<Cell>> CELLS;
    static {
        var body = new ArrayList<List<Cell>>();
        int index = 0;
        for (Part part : Part.values()) {
            var cells = new ArrayList<Cell>(part.columns() * part.rows() * part.layers());
            // The source grains number y from feet toward the head, keeping the same ID in each pose.
            for (int y = part.rows()-1; y >= 0; y--) {
                for (int z = 0; z < part.layers(); z++) {
                    for (int x = 0; x < part.columns(); x++) {
                        cells.add(new Cell(index++, part, x, y, z));
                    }
                }
            }
            body.add(List.copyOf(cells));
        }
        if (index != SIZE) {
            throw new IllegalStateException("OmniParticles body lattice must partition 1,728 grains");
        }
        CELLS = List.copyOf(body);
    }

    private GrainBodyLayout() {}

    public static List<Cell> cells(Part part) {
        return CELLS.get(part.ordinal());
    }
}
