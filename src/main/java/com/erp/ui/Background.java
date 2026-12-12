package com.erp.ui;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javafx.application.Platform;

public final class Background {

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "erp-background");
        t.setDaemon(true);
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
