import java.util.*;

class Solution {

    int roomsNeeded(int[][] battles) {
        // How many rooms more or less are in use from this minute on
        Map<Integer, Integer> changes = new TreeMap<>();
        for (int[] battle : battles) {
            changes.merge(battle[0], 1, Integer::sum);
            changes.merge(battle[1], -1, Integer::sum);
        }
        int rooms = 0;
        int most = 0;
        for (int change : changes.values()) {
            rooms += change;
            most = Math.max(most, rooms);
        }
        return most;
    }
}
