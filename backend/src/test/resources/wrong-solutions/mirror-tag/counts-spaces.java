import java.util.*;

class Solution {

    boolean isMirror(String tag) {
        String signs = tag.toLowerCase();
        return new StringBuilder(signs).reverse().toString().equals(signs);
    }
}
