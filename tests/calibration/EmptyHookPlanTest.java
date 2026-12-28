package com.hndl.ui.activity;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class EmptyHookPlanTest {
    private static final List<Integer> NONE = Collections.emptyList();

    public static void main(String[] args) {
        for (int arm : new int[]{5, 6}) {
            assert EmptyHookPlan.acceptsArm(0, arm);
            assert EmptyHookPlan.acceptsArm(arm, arm);
            assert !EmptyHookPlan.acceptsArm(arm, 11 - arm);
            assert !EmptyHookPlan.acceptsArm(arm, 0);
        }
        assert !EmptyHookPlan.acceptsArm(0, 0);
        float[][] old = {
            {5, 15, 40, 1}, {5, 15, 40, 3}, {6, 15, 40, 1},
            {5, 8.8f, 40, 0}, {5, 8.8f, 40, 1}, {6, 21.3f, 60, 3},
            {6, 27.5f, 75, 1}, {5, 33.8f, 76, 1}, {6, 15, 35, 2}
        };
        float[][] rows = EmptyHookPlan.expand(old);
        assert rows.length == 13;
        for (int i = 0; i < old.length; ++i) assert rows[i] == old[i];
        for (int i = old.length; i < rows.length; ++i) assert rows[i][3] == 0;
        assert Arrays.deepEquals(rows, EmptyHookPlan.expand(rows));
        assert EmptyHookPlan.indices(rows, 5, NONE).equals(Arrays.asList(3, 9));
        assert EmptyHookPlan.indices(rows, 6, NONE).equals(Arrays.asList(12, 10, 11));
        assert EmptyHookPlan.indices(rows, 6, Arrays.asList(3, 10)).equals(Arrays.asList(12, 11));
        assert EmptyHookPlan.indices(rows, 5, Arrays.asList(3, 9)).isEmpty();
        // The unfiltered table keeps the original positions for deletion and undo.
        assert EmptyHookPlan.indices(rows, 0, Arrays.asList(3, 10)).get(10) == 10;
        assert EmptyHookPlan.supported(rows[11]);
        assert !CalibrationFit.supported(6, 2130, 6000);
        assert CalibrationFit.supported(6, 2128, 6000);
        assert !EmptyHookPlan.supported(new float[]{6, 21.29f, 60, 0});
        assert !EmptyHookPlan.supported(new float[]{5, 8.69f, 60, 0});
        assert EmptyHookPlan.supported(new float[]{5, 33.8f, 75, 0});
        assert !EmptyHookPlan.supported(new float[]{6, 15, 80.1f, 0});

        float[][] imported = new float[600][];
        for (int i = 0; i < imported.length; ++i)
            imported[i] = new float[]{6, (900 + i) / 100f, 40, 1};
        float[][] expanded = EmptyHookPlan.expand(imported);
        assert expanded.length == 1200;
        assert EmptyHookPlan.indices(expanded, 5, NONE).isEmpty();
        assert EmptyHookPlan.indices(expanded, 6, NONE).get(599) == 1199;
        System.out.println("EmptyHookPlan PASS");
    }
}
