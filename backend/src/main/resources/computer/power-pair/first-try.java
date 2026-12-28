import java.util.*;

class Solution {

    int[] findPair(int[] powers, int target) {
        Map<Integer, Integer> positions = new HashMap<>();
        for (int i = 0; i < powers.length; i++) {
            positions.put(powers[i], i);
        }
        for (int i = 0; i < powers.length; i++) {
            Integer partner = positions.get(target - powers[i]);
            if (partner != null) {
                return new int[] { Math.min(i, partner), Math.max(i, partner) };
            }
        }
        return new int[0];
    }
}
