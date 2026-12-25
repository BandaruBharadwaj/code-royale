import java.util.*;

class Solution {

    int roomsNeeded(int[][] battles) {
        int most = 0;
        for (int[] one : battles) {
            int rooms = 0;
            for (int[] other : battles) {
                if (one[0] < other[1] && other[0] < one[1]) {
                    rooms++;
                }
            }
            most = Math.max(most, rooms);
        }
        return most;
    }
}
