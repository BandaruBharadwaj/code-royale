import java.util.*;

class Solution {

    int roomsNeeded(int[][] battles) {
        int[] starts = Arrays.stream(battles).mapToInt(battle -> battle[0]).sorted().toArray();
        int[] ends = Arrays.stream(battles).mapToInt(battle -> battle[1]).sorted().toArray();
        int finished = 0;
        int most = 0;
        for (int started = 0; started < starts.length; started++) {
            while (ends[finished] < starts[started]) {
                finished++;
            }
            most = Math.max(most, started - finished + 1);
        }
        return most;
    }
}
