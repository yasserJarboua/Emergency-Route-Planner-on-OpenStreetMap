package com.erp.ui.map;

import com.erp.api.AreaDownloadService;
import com.erp.core.Area;
import com.erp.ui.Background;
import com.erp.ui.Cards;
import java.io.File;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

public final class AreaChooserScreen extends VBox {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());
    private static final double MAX_DEGREES = 0.12;

    private final AreaDownloadService service;
    private final MapView map;
    private final Consumer<AreaDownloadService.LoadedArea> onLoaded;
    private final Consumer<String> onError;

    private final TextField name = new TextField();
    private final Label status = new Label("No area loaded.");
    private final ListView<String> savedList = new ListView<>();
    private final Button download = new Button("Download the visible area");
    private List<Area> saved = List.of();

    public AreaChooserScreen(AreaDownloadService service, MapView map,
                             Consumer<AreaDownloadService.LoadedArea> onLoaded, Consumer<String> onError) {
        this.service = service;
        this.map = map;
        this.onLoaded = onLoaded;
        this.onError = onError;
        getStyleClass().add("card");

        name.setPromptText("Name, for example Maarif");
        Cards.primary(download);
        download.setOnAction(e -> downloadVisibleArea());
        Button importFile = new Button("Import an OSM file (sample district)...");
        importFile.setOnAction(e -> importFile());
        Button load = new Button("Load selected");
        load.setOnAction(e -> loadSelected());
        Button delete = new Button("Delete selected");
        delete.getStyleClass().add("danger");
        delete.setOnAction(e -> deleteSelected());
        HBox.setHgrow(load, Priority.ALWAYS);
        HBox.setHgrow(delete, Priority.ALWAYS);
        savedList.setPrefHeight(140);
        savedList.setPlaceholder(Cards.placeholder("No stored area yet."));
        savedList.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                loadSelected();
            }
        });
        Cards.status(status);

        getChildren().addAll(
                Cards.title("Area"),
                Cards.caption("Move the map to a district and zoom until it fills the map, then download it. "
                        + "Or import the sample district from the data folder."),
                name, download, importFile,
                Cards.title("Stored areas"),
                Cards.caption("They work offline. Double-click one to open it."),
                savedList, new HBox(8, load, delete), status);
        refreshList();
    }

    public List<Area> savedAreas() {
        return saved;
    }

    public void load(Area area) {
        info("Loading " + area.name() + "...");
        setDisable(true);
        Background.run(() -> service.load(area), this::loaded, this::failed);
    }

    private void downloadVisibleArea() {
        MercatorViewport vp = map.viewport();
        double north = vp.toLat(0, 0);
        double west = vp.toLon(0, 0);
        double south = vp.toLat(vp.width(), vp.height());
        double east = vp.toLon(vp.width(), vp.height());
        if (north - south > MAX_DEGREES || east - west > MAX_DEGREES) {
            failed("This area is too large. Zoom in until the map shows one district (about 10 km at most).");
            return;
        }
        String areaName = name.getText() == null || name.getText().isBlank() ? "Area" : name.getText().trim();
        info("Downloading " + areaName + " from Overpass. This can take a minute...");
        download.setDisable(true);
        setDisable(true);
        Background.run(() -> service.download(areaName, south, west, north, east), this::loaded, this::failed);
    }

    private void importFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose an OSM XML file");
        File data = new File("data");
        if (data.isDirectory()) {
            chooser.setInitialDirectory(data);
        }
        File file = chooser.showOpenDialog(getScene().getWindow());
        if (file == null) {
            return;
        }
        String areaName = name.getText() == null || name.getText().isBlank()
                ? file.getName().replace(".osm", "") : name.getText().trim();
        info("Importing " + file.getName() + "...");
        setDisable(true);
        Background.run(() -> service.importFile(areaName, file.toPath()), this::loaded, this::failed);
    }

    private void loadSelected() {
        int index = savedList.getSelectionModel().getSelectedIndex();
        if (index >= 0 && index < saved.size()) {
            load(saved.get(index));
        }
    }

    private void deleteSelected() {
        int index = savedList.getSelectionModel().getSelectedIndex();
        if (index >= 0 && index < saved.size()) {
            Area selected = saved.get(index);
            setDisable(true);
            Background.run(() -> {
                service.delete(selected);
                return selected;
            }, deleted -> {
                refreshList();
                info("Deleted " + deleted.name() + ".");
                setDisable(false);
            }, this::failed);
        }
    }

    private void loaded(AreaDownloadService.LoadedArea area) {
        setDisable(false);
        download.setDisable(false);
        info(area.area().name() + ": " + area.graph().nodeCount() + " nodes, "
                + area.graph().edgeCount() + " road segments, " + area.hospitals().size() + " hospitals, "
                + area.stations().size() + " ambulance stations. Downloaded "
                + DATE.format(area.area().downloadedAt()) + ".");
        refreshList();
        onLoaded.accept(area);
    }

    private void info(String message) {
        status.getStyleClass().remove("status-error");
        status.setText(message);
    }

    private void failed(String message) {
        setDisable(false);
        download.setDisable(false);
        if (!status.getStyleClass().contains("status-error")) {
            status.getStyleClass().add("status-error");
        }
        status.setText(message);
        onError.accept(message);
    }

    private void refreshList() {
        saved = service.savedAreas();
        savedList.getItems().clear();
        for (Area a : saved) {
            savedList.getItems().add(a.name() + "  (downloaded " + DATE.format(a.downloadedAt()) + ")");
        }
    }
}
