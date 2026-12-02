package io.github.vivoremotemode;
import org.junit.Test;
import static org.junit.Assert.*;
public class MenuPatchTest {
    @Test public void insertPreservesAllOriginalCommands() {
        String[] original = {"finish_remote_control", "gesture_guide", "file_transfer"};
        assertArrayEquals(new String[]{"finish_remote_control", "touch_mode", "gesture_guide", "file_transfer"}, MenuPatch.restore(original));
        assertArrayEquals(new String[]{"finish_remote_control", "gesture_guide", "file_transfer"}, original);
    }
    @Test public void noDuplicate() {
        String[] original = {"touch_mode", "gesture_guide"};
        assertSame(original, MenuPatch.restore(original));
    }
    @Test public void appendWithoutGuide() { assertArrayEquals(new String[]{"a", "touch_mode"}, MenuPatch.restore(new String[]{"a"})); }
    @Test public void nullUnchanged() { assertNull(MenuPatch.restore(null)); }
}
