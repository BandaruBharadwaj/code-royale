import java.util.*;

class Solution {

    boolean isMirror(String tag) {
        String letters = tag.replaceAll("[^A-Za-z]", "").toLowerCase();
        return new StringBuilder(letters).reverse().toString().equals(letters);
    }
}
