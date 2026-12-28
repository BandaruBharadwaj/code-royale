import java.util.*;

class Solution {

    long waysUp(int steps, int[] broken) {
        int[] ways = new int[steps + 1];
        ways[0] = 1;
        for (int step = 1; step <= steps; step++) {
            ways[step] = ways[step - 1] + ((step > 1) ? ways[step - 2] : 0);
            for (int number : broken) {
                if (number == step) {
                    ways[step] = 0;
                }
            }
        }
        return ways[steps];
    }
}
