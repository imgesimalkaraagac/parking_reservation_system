package tr.edu.baskent.parking.client.screen;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.StackedBarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import tr.edu.baskent.parking.client.ParkingClientApp;
import tr.edu.baskent.parking.common.model.SpaceStatus;

/** Live totals and a chart of available, occupied and closed spaces in each zone. */
public class OccupancyScreen extends AbstractScreen {

    private final Label available = number();
    private final Label occupied = number();
    private final Label closed = number();
    private final StackedBarChart<String, Number> chart;

    public OccupancyScreen(ParkingClientApp app) {
        super(app, "Occupancy");
        NumberAxis count = new NumberAxis();
        count.setLabel("Spaces");
        count.setMinorTickVisible(false);
        chart = new StackedBarChart<>(new CategoryAxis(), count);
        chart.setAnimated(false);
        chart.setCategoryGap(60);
        VBox.setVgrow(chart, Priority.ALWAYS);

        HBox totals = new HBox(16, tile("Available", available), tile("Occupied", occupied),
                tile("Out of service", closed));
        getRoot().getChildren().addAll(totals, chart);
    }

    @Override
    public void refresh() {
        load(() -> app.getConnection().listSpaces(), this::draw);
    }

    private void draw(List<SpaceStatus> spaces) {
        // For each zone: how many spaces are available, occupied and closed.
        Map<String, int[]> zones = new TreeMap<>();
        int[] totals = new int[3];
        for (SpaceStatus status : spaces) {
            int state = !status.space().isInService() ? 2 : status.occupied() ? 1 : 0;
            zones.computeIfAbsent("Zone " + status.space().getZone(), zone -> new int[3])[state]++;
            totals[state]++;
        }
        available.setText(String.valueOf(totals[0]));
        occupied.setText(String.valueOf(totals[1]));
        closed.setText(String.valueOf(totals[2]));

        String[] names = {"Available", "Occupied", "Out of service"};
        chart.getData().clear();
        for (int state = 0; state < names.length; state++) {
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            series.setName(names[state]);
            for (Map.Entry<String, int[]> zone : zones.entrySet()) {
                series.getData().add(new XYChart.Data<>(zone.getKey(), zone.getValue()[state]));
            }
            chart.getData().add(series);
        }
    }

    private static Label number() {
        Label label = new Label("0");
        label.getStyleClass().add("big-number");
        return label;
    }

    private static VBox tile(String caption, Label number) {
        VBox tile = new VBox(2, number, new Label(caption));
        tile.getStyleClass().add("card");
        HBox.setHgrow(tile, Priority.ALWAYS);
        tile.setMaxWidth(Double.MAX_VALUE);
        return tile;
    }
}
