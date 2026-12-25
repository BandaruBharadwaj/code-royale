import java.util.*;

class Solution {

    int longestStreak(int[] ratings) {
        int longest = 1;
        int current = 1;
        for (int i = 1; i < ratings.length; i++) {
            current = (ratings[i] >= ratings[i - 1]) ? current + 1 : 1;
            longest = Math.max(longest, current);
        }
        return longest;
    }
}
