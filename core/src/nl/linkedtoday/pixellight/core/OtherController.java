package nl.linkedtoday.pixellight.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Recognises the pinned upstream's renderer processes without sending them signals. */
public final class OtherController {
    private OtherController() {}

    public static void refuseKnownUpstreamRenderer() throws IOException {
        File[] processes = new File("/proc").listFiles();
        if (processes == null) throw new IOException("Cannot inspect active renderer processes");
        for (File process : processes) {
            if (!process.getName().matches("[0-9]+")) continue;
            byte[] commandLine;
            try (FileInputStream input = new FileInputStream(new File(process, "cmdline"))) {
                commandLine = input.readNBytes(4096);
            } catch (IOException goneOrInaccessible) {
                // Android can restrict visibility of another UID, and a process can exit mid-scan.
                // ADB and root still contend for the shared renderer lock.
                continue;
            }
            if (isUpstreamRenderer(commandLine)) {
                throw new IOException("Stop the HiLight Studio renderer before using PixeLight");
            }
        }
    }

    static boolean isUpstreamRenderer(byte[] commandLine) {
        String[] parts = new String(commandLine, StandardCharsets.UTF_8).split("\u0000", -1);
        if ("com.hilight.studio:hilight".equals(parts[0])) return true;
        if (parts.length < 3 || !"/".equals(parts[1])) return false;
        String executable = new File(parts[0]).getName();
        return ("app_process".equals(executable) || "app_process32".equals(executable)
                || "app_process64".equals(executable))
                && "com.hilight.core.AdbHelper".equals(parts[2]);
    }
}
