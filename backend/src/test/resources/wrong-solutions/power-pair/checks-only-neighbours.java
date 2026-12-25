import java.util.*;

class Solution {

    int[] findPair(int[] powers, int target) {
        for (int i = 1; i < powers.length; i++) {
            if (powers[i - 1] + powers[i] == target) {
                return new int[] { i - 1, i };
            }
        }
        return new int[0];
    }
}
