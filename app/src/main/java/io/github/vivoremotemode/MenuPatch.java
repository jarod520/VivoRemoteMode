package io.github.vivoremotemode;

final class MenuPatch {
    static final String COMMAND = "touch_mode";

    static String[] restore(String[] original) {
        if (original == null) return null;
        int insertAt = original.length;
        for (int i = 0; i < original.length; i++) {
            if (COMMAND.equals(original[i])) return original;
            if ("gesture_guide".equals(original[i]) && insertAt == original.length) insertAt = i;
        }
        String[] result = new String[original.length + 1];
        System.arraycopy(original, 0, result, 0, insertAt);
        result[insertAt] = COMMAND;
        System.arraycopy(original, insertAt, result, insertAt + 1, original.length - insertAt);
        return result;
    }
}
