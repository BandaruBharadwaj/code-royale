import java.util.*;

class Solution {

    int longestStreak(int[] ratings) {
        int start = 0;
        int longest = 1;
        for (int i = 1; i < ratings.length; i++) {
            if (ratings[i] <= ratings[i - 1]) {
                start = i;
            }
            longest = Math.max(longest, i - start + 1);
        }
        return longest;
    }
}
