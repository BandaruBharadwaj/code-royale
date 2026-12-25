import java.util.*;

class Solution {

    int[] findPair(int[] powers, int target) {
        for (int i = 0; i < powers.length; i++) {
            if (powers[i] > target) {
                continue;
            }
            for (int j = i + 1; j < powers.length; j++) {
                if (powers[i] + powers[j] == target) {
                    return new int[] { i, j };
                }
            }
        }
        return new int[0];
    }
}
