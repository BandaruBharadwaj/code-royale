import java.util.*;

class Solution {

    int[] findPair(int[] powers, int target) {
        Integer[] positions = new Integer[powers.length];
        for (int i = 0; i < powers.length; i++) {
            positions[i] = i;
        }
        Arrays.sort(positions, Comparator.comparingInt(i -> powers[i]));
        int weak = 0;
        int strong = powers.length - 1;
        while (weak < strong) {
            int sum = powers[positions[weak]] + powers[positions[strong]];
            if (sum == target) {
                return new int[] { Math.min(positions[weak], positions[strong]),
                        Math.max(positions[weak], positions[strong]) };
            }
            if (sum < target) {
                weak++;
            }
            else {
                strong--;
            }
        }
        return new int[0];
    }
}
