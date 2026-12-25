package com.nevruz.system.ota;

import android.os.RemoteException;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

public final class CommandUserService extends ICommandService.Stub {
    @Override
    public int runCommand(String command, long timeoutSeconds, String[] output) throws RemoteException {
        Process process = null;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        Thread reader = null;
        try {
            process = new ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start();
            final InputStream stream = process.getInputStream();
            reader = new Thread(() -> {
                try (InputStream in = stream) {
                    byte[] data = new byte[4096];
                    int count;
                    while ((count = in.read(data)) != -1) buffer.write(data, 0, count);
                } catch (Exception ignored) { }
            }, "FastOTA-Shizuku-Output");
            reader.setDaemon(true);
            reader.start();

            if (!process.waitFor(Math.max(1L, timeoutSeconds), TimeUnit.SECONDS)) {
                process.destroy();
                if (!process.waitFor(500, TimeUnit.MILLISECONDS)) process.destroyForcibly();
                if (reader != null) reader.join(500);
                setOutput(output, buffer.toString("UTF-8"));
                return 124;
            }
            if (reader != null) reader.join(1500);
            setOutput(output, buffer.toString("UTF-8"));
            return process.exitValue();
        } catch (Exception error) {
            setOutput(output, error.getMessage() == null ? "Command execution failed." : error.getMessage());
            return 127;
        } finally {
            if (process != null) process.destroy();
        }
    }

    private static void setOutput(String[] output, String value) {
        if (output != null && output.length > 0) output[0] = value;
    }

    @Override
    public void destroy() {
        System.exit(0);
    }
}
