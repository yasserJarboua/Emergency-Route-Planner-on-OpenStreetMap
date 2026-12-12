package com.erp.ui;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javafx.application.Platform;

/**
 * Runs slow work (downloads, imports, address searches) away from the screen.
 *
 * JavaFX draws and reacts to the mouse on ONE thread. If a download ran on that
 * thread the window would freeze. So the work runs on a background thread and the
 * result comes back to the JavaFX thread with Platform.runLater, the only thread
 * that is allowed to touch the screen.
 */
public final class Background {

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "erp-background");
        t.setDaemon(true);                // does not keep the application alive when the window closes
        return t;
    });

    private Background() {}

    public static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<String> onError) {
        POOL.submit(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (Exception e) {
                String message = e.getMessage() == null ? e.toString() : e.getMessage();
                Platform.runLater(() -> onError.accept(message));
            }
        });
    }
}
