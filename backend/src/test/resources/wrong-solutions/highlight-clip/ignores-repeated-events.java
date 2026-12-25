import java.util.*;

class Solution {

    int shortestClip(String stream, String needed) {
        int shortest = 0;
        for (int start = 0; start < stream.length(); start++) {
            Set<Character> open = new HashSet<>();
            for (char event : needed.toCharArray()) {
                open.add(event);
            }
            for (int end = start; end < stream.length(); end++) {
                open.remove(stream.charAt(end));
                if (open.isEmpty()) {
                    int length = end - start + 1;
                    shortest = (shortest == 0) ? length : Math.min(shortest, length);
                    break;
                }
            }
        }
        return shortest;
    }
}
