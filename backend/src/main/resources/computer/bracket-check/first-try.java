import java.util.*;

class Solution {

    boolean isBalanced(String code) {
        String open = "([{";
        String close = ")]}";
        Deque<Integer> kinds = new ArrayDeque<>();
        for (char sign : code.toCharArray()) {
            if (open.indexOf(sign) >= 0) {
                kinds.push(open.indexOf(sign));
            }
            else if (close.indexOf(sign) >= 0) {
                if (kinds.isEmpty() || kinds.pop() != close.indexOf(sign)) {
                    return false;
                }
            }
        }
        return true;
    }
}
