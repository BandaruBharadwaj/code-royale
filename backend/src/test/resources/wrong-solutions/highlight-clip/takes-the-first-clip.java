import java.util.*;

class Solution {

    int shortestClip(String stream, String needed) {
        List<Character> open = new ArrayList<>();
        for (char event : needed.toCharArray()) {
            open.add(event);
        }
        int start = -1;
        for (int end = 0; end < stream.length(); end++) {
            if (open.remove((Character) stream.charAt(end)) && start < 0) {
                start = end;
            }
            if (open.isEmpty()) {
                return end - start + 1;
            }
        }
        return 0;
    }
}
