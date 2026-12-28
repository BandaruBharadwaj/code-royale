import java.util.*;

class Solution {

    int countDrinks(int full, int exchange) {
        // Every exchange costs one can less than it takes, because the new can comes back empty.
        // The last can never brings a new one alone.
        return full + (full - 1) / (exchange - 1);
    }
}
