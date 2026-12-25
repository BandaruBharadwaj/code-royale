import java.util.*;

class Solution {

    int trappedWater(int[] walls) {
        int water = 0;
        for (int i = 0; i < walls.length; i++) {
            int highestLeft = Arrays.stream(walls, 0, i + 1).max().getAsInt();
            int highestRight = Arrays.stream(walls, i, walls.length).max().getAsInt();
            water += Math.max(highestLeft, highestRight) - walls[i];
        }
        return water;
    }
}
