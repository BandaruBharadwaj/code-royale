import java.util.*;

class Solution {

    int shortestClip(String stream, String needed) {
        int shortest = 0;
        for (int start = 0; start < stream.length(); start++) {
            int found = 0;
            for (int end = start; end < stream.length() && found < needed.length(); end++) {
                if (stream.charAt(end) == needed.charAt(found)) {
                    found++;
                }
                if (found == needed.length()) {
                    int length = end - start + 1;
                    shortest = (shortest == 0) ? length : Math.min(shortest, length);
                }
            }
        }
        return shortest;
    }
}
