import java.util.*;

class Solution {

    long waysUp(int steps, int[] broken) {
        int[] ways = new int[steps + 1];
        ways[0] = 1;
        for (int step = 1; step <= steps; step++) {
            int now = step;
            if (Arrays.stream(broken).noneMatch(number -> number == now)) {
                ways[step] = ways[step - 1] + ((step > 1) ? ways[step - 2] : 0);
            }
        }
        return ways[steps];
    }
}
