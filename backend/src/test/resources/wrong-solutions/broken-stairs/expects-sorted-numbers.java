import java.util.*;

class Solution {

    long waysUp(int steps, int[] broken) {
        long[] ways = new long[steps + 1];
        ways[0] = 1;
        int next = 0;
        for (int step = 1; step <= steps; step++) {
            if (next < broken.length && broken[next] == step) {
                next++;
                continue;
            }
            ways[step] = ways[step - 1] + ((step > 1) ? ways[step - 2] : 0);
        }
        return ways[steps];
    }
}
