import java.util.*;

class Solution {

    int trappedWater(int[] walls) {
        int[] highestLeft = new int[walls.length];
        for (int i = 1; i < walls.length; i++) {
            highestLeft[i] = Math.max(highestLeft[i - 1], walls[i - 1]);
        }
        int water = 0;
        int highestRight = 0;
        for (int i = walls.length - 1; i >= 0; i--) {
            water += Math.max(0, Math.min(highestLeft[i], highestRight) - walls[i]);
            highestRight = Math.max(highestRight, walls[i]);
        }
        return water;
    }
}
