import java.util.*;

class Solution {

    int countDrinks(int full, int exchange) {
        return full + full / exchange;
    }
}
