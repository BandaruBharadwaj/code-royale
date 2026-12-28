import java.util.*;

class Solution {

    int roomsNeeded(int[][] battles) {
        List<int[]> events = new ArrayList<>();
        for (int[] battle : battles) {
            events.add(new int[] { battle[0], 1 });
            events.add(new int[] { battle[1], -1 });
        }
        events.sort((a, b) -> (a[0] != b[0]) ? a[0] - b[0] : b[1] - a[1]);
        int rooms = 0;
        int most = 0;
        for (int[] event : events) {
            rooms += event[1];
            most = Math.max(most, rooms);
        }
        return most;
    }
}
