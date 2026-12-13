package com.erp.ui.dispatch;

import com.erp.api.NominatimClient;
import com.erp.core.RoadGraph;
import com.erp.dispatch.DirectionsBuilder;
import com.erp.dispatch.DispatchDecision;
import com.erp.dispatch.DispatchService;
import com.erp.dispatch.SimulatedClock;
import com.erp.ui.Cards;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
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
    private final Label summaryTitle = new Label("No incident yet.");
    private final Label summary = new Label("Click the map in \"report an incident\" mode, or search an address.");
    private final VBox summaryCard;
    private final DirectionsList directionsList = new DirectionsList();
    private BiFunction<Double, Double, String> districtOf = (lat, lon) -> "Unknown";

    public DispatchPanel(RoadGraph graph, DispatchService service, SimulatedClock clock,
                         RouteLayer routeLayer, Runnable redraw) {
        super(12);
        this.graph = Objects.requireNonNull(graph);
        this.service = Objects.requireNonNull(service);
        this.clock = Objects.requireNonNull(clock);
        this.routeLayer = Objects.requireNonNull(routeLayer);
        this.redraw = Objects.requireNonNull(redraw);
        this.directions = new DirectionsBuilder(graph);

        summaryTitle.getStyleClass().add("summary-title");
        summaryTitle.setWrapText(true);
        summaryTitle.setMinHeight(Region.USE_PREF_SIZE);
        summary.getStyleClass().add("summary-details");
        summary.setWrapText(true);
        summary.setMinHeight(Region.USE_PREF_SIZE);
        Button plusOne = new Button("+1 min");
        Button plusTen = new Button("+10 min");
        plusOne.setOnAction(e -> advance(Duration.ofMinutes(1)));
        plusTen.setOnAction(e -> advance(Duration.ofMinutes(10)));
        HBox.setHgrow(plusOne, Priority.ALWAYS);
        HBox.setHgrow(plusTen, Priority.ALWAYS);
        clockLabel.getStyleClass().add("clock");
        updateClock();

        HBox clockRow = new HBox(10, clockLabel, plusOne, plusTen);
        clockRow.setAlignment(Pos.CENTER_LEFT);
        VBox clockCard = Cards.card("Simulated clock", clockRow,
                Cards.caption("Move time forward so busy ambulances finish their job and become free again."));
        summaryCard = Cards.card(null, Cards.caption("LAST DISPATCH"), summaryTitle, summary);
        summaryCard.getStyleClass().add("summary-card");
        VBox directionsCard = Cards.card(null, directionsList);
        VBox.setVgrow(directionsList, Priority.ALWAYS);
        VBox.setVgrow(directionsCard, Priority.ALWAYS);
        directionsCard.setMinHeight(220);
        getChildren().addAll(clockCard, summaryCard, directionsCard);
    }

    public void enableAddressSearch(NominatimClient nominatim, NominatimClient.Bounds bounds) {
        getChildren().add(0, Cards.card("Incident address", new AddressSearchBox(nominatim, bounds,
                place -> dispatchAt(place.lat(), place.lon(), place.displayName()))));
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
            List<String> lines = summaryLines(d);
            summaryTitle.setText(lines.get(0));
            summary.setText(String.join("\n", lines.subList(1, lines.size())));
            markSummary("summary-ok");
            directionsList.show(directions.build(d.toPatient()),
                    d.hasHospital() ? directions.build(d.toHospital()) : List.of());
        } else {
            routeLayer.showIncident(lat, lon);
            summaryTitle.setText("No free ambulance");
            summary.setText("No free ambulance can reach this incident. It has been logged.");
            markSummary("summary-alert");
            directionsList.clear();
        }
        redraw.run();
        return decision;
    }

    private void markSummary(String style) {
        summaryCard.getStyleClass().removeAll("summary-ok", "summary-alert");
        summaryCard.getStyleClass().add(style);
    }

    private void advance(Duration duration) {
        clock.advance(duration);
        updateClock();
        redraw.run();
    }

    private void updateClock() {
        clockLabel.setText(CLOCK_FORMAT.format(clock.now()));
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
