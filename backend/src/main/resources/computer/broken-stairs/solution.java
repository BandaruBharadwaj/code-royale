import java.util.*;

class Solution {

    long waysUp(int steps, int[] broken) {
        // Broken steps stay at -1
        long[] ways = new long[steps + 1];
        for (int number : broken) {
            ways[number] = -1;
        }
        ways[0] = 1;
        for (int step = 1; step <= steps; step++) {
            if (ways[step] == 0) {
                ways[step] = Math.max(0, ways[step - 1]) + ((step > 1) ? Math.max(0, ways[step - 2]) : 0);
            }
        }
        return Math.max(0, ways[steps]);
    }
}
