package dev.optium.update;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class AutoUpdaterHelper {
    private AutoUpdaterHelper() {
    }

    public static void main(String[] args) {
        if (args.length != 3) {
            return;
        }
        long processId;
        try {
            processId = Long.parseLong(args[0]);
        } catch (NumberFormatException e) {
            return;
        }
        Path staged = Path.of(args[1]);
        Path target = Path.of(args[2]);
        int attemptsAfterExit = 0;
        while (true) {
            try {
                if (ProcessHandle.of(processId).map(ProcessHandle::isAlive).orElse(false)) {
                    if (!sleep()) {
                        return;
                    }
                    continue;
                }
                try {
                    Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING);
                }
                return;
            } catch (IOException e) {
                boolean alive = ProcessHandle.of(processId).map(ProcessHandle::isAlive).orElse(false);
                if (!alive && ++attemptsAfterExit >= 60) {
                    return;
                }
                if (!sleep()) {
                    return;
                }
            }
        }
    }

    private static boolean sleep() {
        try {
            Thread.sleep(1000);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
