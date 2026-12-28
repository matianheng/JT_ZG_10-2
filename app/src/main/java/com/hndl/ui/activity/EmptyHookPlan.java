package com.hndl.ui.activity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** Keep storage and CSV row numbers stable. Sorting only applies to the empty-hook view. */
final class EmptyHookPlan {
    private EmptyHookPlan() {}

    static boolean acceptsArm(int filter, int actual) {
        return (actual == 5 || actual == 6) && (filter == 0 || filter == actual);
    }

    static boolean supported(float[] row) {
        int cm = Math.round(row[1] * 100);
        // The nominal 21.3 m row accepts 21.28 m. Snapshot limits are checked separately.
        if (row[0] == 6 && cm == 2130) cm = 2128;
        return CalibrationFit.supported((int) row[0], cm, Math.round(row[2] * 100));
    }

    private static String pose(float[] row) {
        return (int) row[0] + "_" + Math.round(row[1] * 100) + "_" + Math.round(row[2] * 100);
    }

    static float[][] expand(float[][] source) {
        ArrayList<float[]> rows = new ArrayList<>(Arrays.asList(source));
        HashSet<String> seen = new HashSet<>();
        for (float[] row : source) if (row[3] == 0) seen.add(pose(row));
        for (float[] row : source) {
            if (supported(row) && seen.add(pose(row))) {
                rows.add(new float[] {row[0], row[1], row[2], 0});
            }
        }
        return rows.toArray(new float[0][]);
    }

    static List<Integer> indices(float[][] rows, int arm, List<Integer> deleted) {
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            float[] r = rows[i];
            if (arm == 0 || (r[0] == arm && r[3] == 0 && supported(r) && !deleted.contains(i))) {
                result.add(i);
            }
        }
        if (arm != 0) result.sort((i, j) -> {
            int length = Float.compare(rows[i][1], rows[j][1]);
            return length != 0 ? length : Float.compare(rows[i][2], rows[j][2]);
        });
        return result;
    }
}
