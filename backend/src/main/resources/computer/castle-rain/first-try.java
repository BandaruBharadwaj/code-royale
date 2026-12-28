import java.util.*;

class Solution {

    int trappedWater(int[] walls) {
        int water = 0;
        for (int i = 1; i < walls.length - 1; i++) {
            int lower = Math.min(walls[i - 1], walls[i + 1]);
            if (lower > walls[i]) {
                water += lower - walls[i];
            }
        }
        return water;
    }
}
