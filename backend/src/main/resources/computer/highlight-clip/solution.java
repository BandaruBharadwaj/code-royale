import java.util.*;

class Solution {

    int shortestClip(String stream, String needed) {
        Map<Character, Integer> missing = new HashMap<>();
        for (char event : needed.toCharArray()) {
            missing.merge(event, 1, Integer::sum);
        }
        int open = missing.size();
        int start = 0;
        int shortest = Integer.MAX_VALUE;
        for (int end = 0; end < stream.length(); end++) {
            if (missing.containsKey(stream.charAt(end)) && missing.merge(stream.charAt(end), -1, (a, b) -> a + b) == 0) {
                open--;
            }
            // The clip has everything, so cut off its beginning as long as that is still true
            while (open == 0) {
                shortest = Math.min(shortest, end - start + 1);
                char first = stream.charAt(start++);
                if (missing.containsKey(first) && missing.merge(first, 1, (a, b) -> a + b) == 1) {
                    open++;
                }
            }
        }
        return (shortest == Integer.MAX_VALUE) ? 0 : shortest;
    }
}
