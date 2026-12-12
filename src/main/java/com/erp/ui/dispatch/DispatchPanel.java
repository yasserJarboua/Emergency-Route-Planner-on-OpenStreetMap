package com.erp.ui.dispatch;

import com.erp.api.NominatimClient;
import com.erp.core.RoadGraph;
import com.erp.dispatch.DirectionsBuilder;
import com.erp.dispatch.DispatchDecision;
import com.erp.dispatch.DispatchService;
import com.erp.dispatch.SimulatedClock;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.Duration;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;

public final class DispatchPanel extends VBox {
    private static final DateTimeFormatter CLOCK_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC);

    private final RoadGraph graph;
    private final DispatchService service;
    private final SimulatedClock clock;
    private final RouteLayer routeLayer;
    private final Runnable redraw;
    private final DirectionsBuilder directions;
    private final Label clockLabel = new Label();
    private final Label summary = new Label("No incident yet.");
    private final DirectionsList directionsList = new DirectionsList();
    private BiFunction<Double, Double, String> districtOf = (lat, lon) -> "Unknown";

    public DispatchPanel(RoadGraph graph, DispatchService service, SimulatedClock clock,
                         RouteLayer routeLayer, Runnable redraw) {
        super(8);
        this.graph = Objects.requireNonNull(graph);
        this.service = Objects.requireNonNull(service);
        this.clock = Objects.requireNonNull(clock);
        this.routeLayer = Objects.requireNonNull(routeLayer);
        this.redraw = Objects.requireNonNull(redraw);
        this.directions = new DirectionsBuilder(graph);

        summary.setWrapText(true);
        Button plusOne = new Button("+1 min");
        Button plusTen = new Button("+10 min");
        plusOne.setOnAction(e -> advance(Duration.ofMinutes(1)));
        plusTen.setOnAction(e -> advance(Duration.ofMinutes(10)));
        updateClock();

        VBox.setVgrow(directionsList, Priority.ALWAYS);
        getChildren().addAll(new HBox(6, clockLabel, plusOne, plusTen), new Separator(), summary, directionsList);
        setPrefWidth(340);
        setStyle("-fx-padding: 8;");
    }

    public void enableAddressSearch(NominatimClient nominatim, NominatimClient.Bounds bounds) {
        getChildren().add(0, new AddressSearchBox(nominatim, bounds,
                place -> dispatchAt(place.lat(), place.lon(), place.displayName())));
    }

    public void setDistrictResolver(BiFunction<Double, Double, String> districtOf) {
        this.districtOf = Objects.requireNonNull(districtOf);
    }

    public Optional<DispatchDecision> dispatchAt(double lat, double lon) {
        return dispatchAt(lat, lon, "");
    }

    private Optional<DispatchDecision> dispatchAt(double lat, double lon, String address) {
        int node = graph.nearestNode(lat, lon);
        Optional<DispatchDecision> decision = service.report(node, lat, lon, address, districtOf.apply(lat, lon));
        if (decision.isPresent()) {
            DispatchDecision d = decision.get();
            routeLayer.show(d);
            summary.setText(String.join("\n", summaryLines(d)));
            directionsList.show(directions.build(d.toPatient()),
                    d.hasHospital() ? directions.build(d.toHospital()) : List.of());
        } else {
            routeLayer.showIncident(lat, lon);
            summary.setText("No free ambulance can reach this incident. It has been logged.");
            directionsList.clear();
        }
        redraw.run();
        return decision;
    }

    private void advance(Duration duration) {
        clock.advance(duration);
        updateClock();
        redraw.run();
    }

    private void updateClock() {
        clockLabel.setText("Clock " + CLOCK_FORMAT.format(clock.now()));
    }

    public static String minutes(double seconds) {
        if (Double.isInfinite(seconds) || Double.isNaN(seconds)) {
            return "unreachable";
        }
        return String.format(Locale.ROOT, "%.1f min", seconds / 60.0);
    }

    static List<String> summaryLines(DispatchDecision d) {
        List<String> lines = new ArrayList<>();
        lines.add("Ambulance #" + d.ambulance().id() + " (station " + d.ambulance().stationId() + ")");
        lines.add("ETA to patient: " + minutes(d.responseSeconds()));
        if (d.hasHospital()) {
            lines.add("Hospital: " + d.hospital().name() + " (" + minutes(d.toHospital().totalSeconds()) + ")");
        } else {
            lines.add("Hospital: none reachable");
        }
        lines.add("Total driving: " + minutes(d.drivingSeconds()));
        lines.add("Ambulance free again at " + CLOCK_FORMAT.format(d.freeAt()));
        return lines;
    }
}
