import java.util.*;

class Solution {

    boolean isMirror(String tag) {
        String signs = tag.replaceAll("[^A-Za-z0-9]", "");
        return new StringBuilder(signs).reverse().toString().equals(signs);
    }
}
