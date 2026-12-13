package com.erp.ui.reports;

import com.erp.core.ResponseReports;
import com.erp.core.ResponseReports.DistrictAverage;
import com.erp.core.ResponseReports.HourAverage;
import com.erp.ui.Cards;
import com.erp.ui.dispatch.DispatchPanel;
import java.util.List;
import java.util.Locale;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

public final class ReportsView extends VBox {
    private static final double MAX_BAR_WIDTH = 70;
    private static final String NO_AREA = "Load an area first.";

    private final ResponseReports reports;
    private final TextArea reportText = new TextArea();
    private final Label dispatchCount = new Label("-");
    private final Label averageResponse = new Label("-");
    private final Label districtCount = new Label("-");
    private final BarChart<String, Number> districtChart = barChart();
    private final BarChart<String, Number> hourChart = barChart();
    private long areaId = -1;

    public ReportsView(ResponseReports reports) {
        super(12);
        this.reports = reports;
        reportText.setId("report-text");
        reportText.setEditable(false);
        reportText.getStyleClass().add("report-text");
        reportText.setPrefRowCount(8);
        reportText.setText(NO_AREA);

        HBox tiles = new HBox(12, tile("Dispatches", dispatchCount), tile("Average response", averageResponse),
                tile("Districts with incidents", districtCount));
        HBox charts = new HBox(12, chartCard("Average response per district", districtChart),
                chartCard("Average response per hour", hourChart));
        getChildren().addAll(top(), tiles, charts, Cards.card("Details", reportText));
        VBox.setVgrow(charts, Priority.ALWAYS);
        setPadding(new Insets(16));
    }

    public void showArea(long areaId) {
        this.areaId = areaId;
    }

    public void refresh() {
        districtChart.getData().clear();
        hourChart.getData().clear();
        if (areaId < 0) {
            reportText.setText(NO_AREA);
            dispatchCount.setText("-");
            averageResponse.setText("-");
            districtCount.setText("-");
            return;
        }
        List<DistrictAverage> districts = reports.averageResponseByDistrict(areaId);
        List<HourAverage> hours = reports.averageResponseByHour(areaId);
        reportText.setText(text(districts, hours));
        showCharts(districts, hours);
        showTotals(districts);
    }

    private HBox top() {
        Button refresh = Cards.primary(new Button("Refresh"));
        refresh.setMaxWidth(Region.USE_PREF_SIZE);
        refresh.setOnAction(e -> refresh());
        Label title = new Label("Response-time reports");
        title.getStyleClass().add("page-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(12, new VBox(2, title,
                Cards.caption("Time from the call until the ambulance reaches the patient, on the simulated clock (UTC).")),
                spacer, refresh);
        top.setAlignment(Pos.CENTER_LEFT);
        return top;
    }

    private void showCharts(List<DistrictAverage> districts, List<HourAverage> hours) {
        XYChart.Series<String, Number> perDistrict = new XYChart.Series<>();
        for (DistrictAverage row : districts) {
            perDistrict.getData().add(new XYChart.Data<>(row.district(), row.averageSeconds() / 60));
        }
        XYChart.Series<String, Number> perHour = new XYChart.Series<>();
        for (HourAverage row : hours) {
            perHour.getData().add(new XYChart.Data<>(String.format(Locale.ROOT, "%02d:00", row.hour()),
                    row.averageSeconds() / 60));
        }
        districtChart.getData().add(perDistrict);
        hourChart.getData().add(perHour);
        fitBars(districtChart);
        fitBars(hourChart);
    }

    private void showTotals(List<DistrictAverage> districts) {
        int total = 0;
        double totalSeconds = 0;
        for (DistrictAverage row : districts) {
            total += row.dispatches();
            totalSeconds += row.averageSeconds() * row.dispatches();
        }
        dispatchCount.setText(String.valueOf(total));
        averageResponse.setText(total == 0 ? "-" : DispatchPanel.minutes(totalSeconds / total));
        districtCount.setText(String.valueOf(districts.size()));
    }

    private static String text(List<DistrictAverage> districts, List<HourAverage> hours) {
        StringBuilder text = new StringBuilder("Average response time per district\n");
        for (DistrictAverage row : districts) {
            text.append(String.format(Locale.ROOT, "%-30s %4d dispatches %7.1f min%n",
                    row.district(), row.dispatches(), row.averageSeconds() / 60));
        }
        text.append("\nAverage response time per hour (simulated clock, UTC)\n");
        for (HourAverage row : hours) {
            text.append(String.format(Locale.ROOT, "%02d:00 %4d dispatches %7.1f min%n",
                    row.hour(), row.dispatches(), row.averageSeconds() / 60));
        }
        return text.toString();
    }

    private static VBox tile(String name, Label value) {
        value.getStyleClass().add("tile-value");
        VBox tile = new VBox(Cards.caption(name), value);
        tile.getStyleClass().add("tile");
        HBox.setHgrow(tile, Priority.ALWAYS);
        tile.setMaxWidth(Double.MAX_VALUE);
        return tile;
    }

    private static BarChart<String, Number> barChart() {
        NumberAxis minutes = new NumberAxis();
        minutes.setLabel("minutes");
        minutes.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number value) {
                return String.format(Locale.ROOT, "%.1f", value.doubleValue());
            }

            @Override
            public Number fromString(String text) {
                return Double.parseDouble(text);
            }
        });
        BarChart<String, Number> chart = new BarChart<>(new CategoryAxis(), minutes);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setMinHeight(200);
        chart.setPrefHeight(260);
        chart.setBarGap(0);
        chart.widthProperty().addListener((property, before, after) -> fitBars(chart));
        return chart;
    }

    private static void fitBars(BarChart<String, Number> chart) {
        int categories = chart.getData().isEmpty() ? 1 : Math.max(1, chart.getData().get(0).getData().size());
        double plotWidth = Math.max(0, chart.getWidth() - 90);
        chart.setCategoryGap(Math.max(10, plotWidth / categories - MAX_BAR_WIDTH));
    }

    private static VBox chartCard(String title, BarChart<String, Number> chart) {
        VBox card = Cards.card(title, chart);
        VBox.setVgrow(chart, Priority.ALWAYS);
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        card.setPrefWidth(400);
        return card;
    }
}
