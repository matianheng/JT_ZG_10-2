package com.hndl.ui.activity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** Keep storage and CSV row numbers stable. Sort by arm and payload without moving stored samples. */
final class EmptyHookPlan {
    private EmptyHookPlan() {}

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

    static List<Integer> order(float[][] rows) {
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) result.add(i);
        result.sort((i, j) -> {
            int arm = Float.compare(rows[i][0], rows[j][0]);
            if (arm != 0) return arm;
            int load = Float.compare(rows[i][3], rows[j][3]);
            if (load != 0) return load;
            int length = Float.compare(rows[i][1], rows[j][1]);
            return length != 0 ? length : Float.compare(rows[i][2], rows[j][2]);
        });
        return result;
    }

    static List<Integer> visible(List<Integer> order, List<Integer> deleted) {
        List<Integer> result = new ArrayList<>(order);
        result.removeAll(new HashSet<>(deleted));
        return result;
    }
}
