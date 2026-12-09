package com.erp.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javax.imageio.ImageIO;

/** Helpers shared by the tests that need a real JavaFX toolkit (tag "ui"). */
final class FxTestSupport {

    static final Path SNAPSHOTS = Path.of("src", "test", "resources", "snapshots");
    static final Path DIFFS = Path.of("target", "visual-diff");
    /** Two colour values closer than this are "the same" (anti-aliasing differs a little between machines). */
    static final int CHANNEL_TOLERANCE = 24;
    /** At most this share of the pixels may differ. */
    static final double MAX_DIFFERENT_SHARE = 0.005;

    private FxTestSupport() {}

    /** Runs the code on the JavaFX thread and waits for its result. */
    static <T> T onFxThread(Callable<T> work) throws Exception {
        CompletableFuture<T> future = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                future.complete(work.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        return future.get(20, TimeUnit.SECONDS);
    }

    static BufferedImage toBufferedImage(WritableImage image) {
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        PixelReader reader = image.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                result.setRGB(x, y, reader.getArgb(x, y));
            }
        }
        return result;
    }

    /**
     * Compares the picture with src/test/resources/snapshots/NAME.png.
     *
     * With -Dsnapshots.update=true the stored picture is (re)written instead.
     * On a mismatch, the picture obtained and a picture of the differences (in red)
     * are written to target/visual-diff/, which the pipeline publishes.
     */
    static void assertMatchesSnapshot(WritableImage image, String name) throws IOException {
        BufferedImage actual = toBufferedImage(image);
        Path stored = SNAPSHOTS.resolve(name + ".png");
        if (Boolean.getBoolean("snapshots.update")) {
            Files.createDirectories(SNAPSHOTS);
            ImageIO.write(actual, "png", stored.toFile());
            System.out.println("[snapshot] wrote " + stored.toAbsolutePath());
            return;
        }
        assertTrue(Files.exists(stored), "Snapshot " + stored + " is missing. Create it with: "
                + "mvn test -Pui -Dsnapshots.update=true   then commit the PNG files.");
        BufferedImage expected = ImageIO.read(stored.toFile());
        assertEquals(expected.getWidth(), actual.getWidth());
        assertEquals(expected.getHeight(), actual.getHeight());

        BufferedImage diff = new BufferedImage(actual.getWidth(), actual.getHeight(), BufferedImage.TYPE_INT_ARGB);
        int different = 0;
        for (int y = 0; y < actual.getHeight(); y++) {
            for (int x = 0; x < actual.getWidth(); x++) {
                int a = actual.getRGB(x, y);
                int e = expected.getRGB(x, y);
                boolean same = Math.abs(((a >> 16) & 255) - ((e >> 16) & 255)) <= CHANNEL_TOLERANCE
                        && Math.abs(((a >> 8) & 255) - ((e >> 8) & 255)) <= CHANNEL_TOLERANCE
                        && Math.abs((a & 255) - (e & 255)) <= CHANNEL_TOLERANCE;
                diff.setRGB(x, y, same ? 0xFFFFFFFF : 0xFFFF0000);
                if (!same) {
                    different++;
                }
            }
        }
        double share = different / (double) (actual.getWidth() * actual.getHeight());
        if (share > MAX_DIFFERENT_SHARE) {
            Files.createDirectories(DIFFS);
            ImageIO.write(actual, "png", DIFFS.resolve(name + "-actual.png").toFile());
            ImageIO.write(expected, "png", DIFFS.resolve(name + "-expected.png").toFile());
            ImageIO.write(diff, "png", DIFFS.resolve(name + "-diff.png").toFile());
        }
        assertTrue(share <= MAX_DIFFERENT_SHARE, String.format(
                "%s differs from its snapshot on %.2f %% of the pixels (see target/visual-diff/)", name, share * 100));
    }
}
