import java.util.*;

class Solution {

    int shortestClip(String stream, String needed) {
        int[] lastSeen = new int[128];
        Arrays.fill(lastSeen, -1);
        int shortest = 0;
        for (int end = 0; end < stream.length(); end++) {
            lastSeen[stream.charAt(end)] = end;
            int start = end;
            for (char event : needed.toCharArray()) {
                start = Math.min(start, lastSeen[event]);
            }
            if (start >= 0 && (shortest == 0 || end - start + 1 < shortest)) {
                shortest = end - start + 1;
            }
        }
        return shortest;
    }
}
