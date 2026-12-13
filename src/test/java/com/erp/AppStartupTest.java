package com.erp;

import static org.junit.jupiter.api.Assertions.*;

import com.erp.api.AreaDownloadService;
import com.erp.api.OverpassClient;
import com.erp.core.HttpFetcher;
import com.erp.db.Database;
import com.erp.db.JdbcAreaDao;
import com.erp.db.JdbcPoiDao;
import com.erp.ui.map.MapView;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

@Tag("ui")
@ExtendWith(ApplicationExtension.class)
class AppStartupTest {
    private App app;
    private String expectedStatus;

    @Start
    void start(Stage stage) throws Exception {
        Path directory = Files.createTempDirectory("erp-app-startup");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", output);
        byte[] png = output.toByteArray();
        HttpFetcher offline = new HttpFetcher() {
            public byte[] get(URI uri) { return png; }
            public byte[] postForm(URI uri, String body) { throw new AssertionError("Startup must reload SQLite"); }
        };
        try (Database database = Database.open(directory.resolve("erp.db"))) {
            AreaDownloadService service = new AreaDownloadService(
                    new OverpassClient(offline, URI.create("http://127.0.0.1/unused")),
                    new JdbcAreaDao(database), new JdbcPoiDao(database));
            var area = service.importFile("Offline sample", Path.of("data", "district.osm"));
            expectedStatus = "Offline sample: " + area.graph().nodeCount() + " nodes";
        }
        app = new App(directory, offline);
        app.start(stage);
    }

    @AfterEach
    void closeDatabase() {
        if (app != null) app.stop();
    }

    private static boolean someLabelContains(FxRobot robot, String text) {
        AtomicBoolean found = new AtomicBoolean();
        robot.interact(() -> found.set(robot.lookup(".label").queryAllAs(Label.class).stream()
                .anyMatch(label -> label.getText() != null && label.getText().contains(text))));
        return found.get();
    }

    @Test
    void dispatchClosureAndReportsWorkFromTheCityMap(FxRobot robot) throws Exception {
        WaitForAsyncUtils.waitFor(15, TimeUnit.SECONDS, () -> someLabelContains(robot, expectedStatus));
        MapView map = robot.lookup("#city-map").queryAs(MapView.class);

        robot.clickOn(map);
        WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, () -> someLabelContains(robot, "Ambulance #"));

        robot.interact(() -> robot.lookup("#mode-close").queryAs(RadioButton.class).setSelected(true));
        robot.clickOn(map);
        WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, () -> someLabelContains(robot, "Closed "));
        AtomicReference<String> status = new AtomicReference<>();
        robot.interact(() -> status.set(robot.lookup("#tool-status").queryAs(Label.class).getText()));
        assertTrue(status.get().contains("ETA to the patient") || status.get().contains("no longer reach"),
                status.get());

        robot.interact(() -> robot.lookup("#undo-change").queryAs(Button.class).fire());
        WaitForAsyncUtils.waitFor(10, TimeUnit.SECONDS, () -> someLabelContains(robot, "Undone: Closed "));

        AtomicReference<String> report = new AtomicReference<>();
        robot.interact(() -> {
            TabPane tabs = robot.lookup(".tab-pane").queryAs(TabPane.class);
            tabs.getSelectionModel().select(tabs.getTabs().stream()
                    .filter(tab -> tab.getText().equals("Reports")).findFirst().orElseThrow());
            report.set(robot.lookup("#report-text").queryAs(TextArea.class).getText());
        });
        assertTrue(report.get().contains("1 dispatches"), report.get());
    }

    @Test
    void applicationReopensTheSavedCityAndPaintsHospitals(FxRobot robot) throws Exception {
        WaitForAsyncUtils.waitFor(15, TimeUnit.SECONDS, () -> someLabelContains(robot, expectedStatus));
        AtomicReference<WritableImage> image = new AtomicReference<>();
        robot.interact(() -> {
            MapView map = robot.lookup("#city-map").queryAs(MapView.class);
            assertTrue(map.viewport().width() > 0);
            image.set(map.canvas().snapshot(null, null));
        });
        assertNotNull(image.get());
        boolean hospitalPainted = false;
        for (int y = 0; y < (int) image.get().getHeight() && !hospitalPainted; y++) {
            for (int x = 0; x < (int) image.get().getWidth(); x++) {
                int argb = image.get().getPixelReader().getArgb(x, y);
                if (((argb >> 16) & 255) > 130 && ((argb >> 8) & 255) < 100 && (argb & 255) < 100) {
                    hospitalPainted = true;
                    break;
                }
            }
        }
        assertTrue(hospitalPainted, "the city canvas should show the red hospital markers");
    }
}
