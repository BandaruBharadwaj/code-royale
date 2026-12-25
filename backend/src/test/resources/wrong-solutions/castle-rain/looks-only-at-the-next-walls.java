import java.util.*;

class Solution {

    int trappedWater(int[] walls) {
        int water = 0;
        for (int i = 1; i < walls.length - 1; i++) {
            water += Math.max(0, Math.min(walls[i - 1], walls[i + 1]) - walls[i]);
        }
        return water;
    }
}
