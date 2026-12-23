package nl.linkedtoday.pixellight.core;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OtherControllerTest {
    @Test
    public void recognisesUpstreamButNotPixelightOrAnUnrelatedArgument() {
        assertTrue(isUpstream("com.hilight.studio:hilight"));
        assertTrue(isUpstream("/system/bin/app_process64", "/", "com.hilight.core.AdbHelper"));
        assertFalse(isUpstream("nl.linkedtoday.pixellight:pixelight"));
        assertFalse(isUpstream("app_process", "/", "nl.linkedtoday.pixellight.core.AdbHelper"));
        assertFalse(isUpstream("sh", "-c", "com.hilight.core.AdbHelper"));
        assertFalse(isUpstream("com.hilight.studio:hilight_other"));
    }

    private static boolean isUpstream(String... parts) {
        return OtherController.isUpstreamRenderer(String.join("\u0000", parts).getBytes(StandardCharsets.UTF_8));
    }
}
