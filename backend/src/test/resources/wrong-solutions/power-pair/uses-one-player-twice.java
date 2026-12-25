import java.util.*;

class Solution {

    int[] findPair(int[] powers, int target) {
        for (int i = 0; i < powers.length; i++) {
            for (int j = i; j < powers.length; j++) {
                if (powers[i] + powers[j] == target) {
                    return new int[] { i, j };
                }
            }
        }
        return new int[0];
    }
}
