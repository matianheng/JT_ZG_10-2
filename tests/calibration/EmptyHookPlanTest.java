package com.hndl.ui.activity;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class EmptyHookPlanTest {
    private static final List<Integer> NONE = Collections.emptyList();

    public static void main(String[] args) {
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
        List<Integer> order = EmptyHookPlan.order(rows);
        assert order.equals(Arrays.asList(3, 9, 4, 0, 7, 1, 12, 10, 11, 2, 6, 8, 5));
        assert EmptyHookPlan.visible(order, Arrays.asList(3, 10)).equals(
                Arrays.asList(9, 4, 0, 7, 1, 12, 11, 2, 6, 8, 5));
        assert EmptyHookPlan.visible(order, order).isEmpty();
        assert EmptyHookPlan.visible(order, NONE).size() == rows.length;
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
        List<Integer> large = EmptyHookPlan.order(expanded);
        assert large.get(599) == 1199 && large.get(600) == 0 && large.get(1199) == 599;
        System.out.println("EmptyHookPlan PASS");
    }
}
