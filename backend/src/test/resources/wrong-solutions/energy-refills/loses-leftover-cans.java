import java.util.*;

class Solution {

    int countDrinks(int full, int exchange) {
        int drinks = 0;
        while (full > 0) {
            drinks += full;
            full = full / exchange;
        }
        return drinks;
    }
}
