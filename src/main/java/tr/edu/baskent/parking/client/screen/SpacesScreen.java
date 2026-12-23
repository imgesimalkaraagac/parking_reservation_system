package tr.edu.baskent.parking.client.screen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import tr.edu.baskent.parking.client.ParkingClientApp;
import tr.edu.baskent.parking.common.model.SpaceStatus;
import tr.edu.baskent.parking.common.model.SpaceType;
import tr.edu.baskent.parking.common.model.Vehicle;

/** The parking map. The user picks a space on the left and reserves it on the right. */
public class SpacesScreen extends AbstractScreen {

    /** Spaces and the user's vehicles, loaded together in one background task. */
    private record Data(List<SpaceStatus> spaces, List<Vehicle> vehicles) {
    }

    private final VBox map = new VBox(18);
    private final VBox details = new VBox(10);
    private final ComboBox<String> typeFilter = new ComboBox<>();
    private final CheckBox availableOnly = new CheckBox("Available only");
    private final Label summary = new Label();

    private Data data = new Data(List.of(), List.of());
    private long selectedSpaceId;

    public SpacesScreen(ParkingClientApp app) {
        super(app, "Parking spaces");
        typeFilter.getItems().addAll("All spaces", "Car", "Motorcycle");
        typeFilter.setValue("All spaces");
        typeFilter.setOnAction(event -> drawMap());
        availableOnly.setOnAction(event -> drawMap());

        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox toolbar = new HBox(12, typeFilter, availableOnly, gap, summary);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        HBox legend = new HBox(16, legend("Available", "available"), legend("Yours", "mine"),
                legend("Occupied", "occupied"), legend("Out of service", "closed"));

        ScrollPane scroll = new ScrollPane(map);
        scroll.setFitToWidth(true);
        map.getStyleClass().add("asphalt");
        HBox.setHgrow(scroll, Priority.ALWAYS);

        details.getStyleClass().add("card");
        details.setMinWidth(270);
        details.setPrefWidth(270);
        HBox body = new HBox(16, scroll, details);
        VBox.setVgrow(body, Priority.ALWAYS);
        getRoot().getChildren().addAll(toolbar, legend, body);
    }

    @Override
    public void refresh() {
        load(() -> new Data(app.getConnection().listSpaces(), app.getConnection().listVehicles()),
                loaded -> {
                    data = loaded;
                    drawMap();
                    drawDetails();
                });
    }

    private void drawMap() {
        long free = data.spaces().stream().filter(SpaceStatus::isAvailable).count();
        summary.setText(free + " of " + data.spaces().size() + " spaces available");

        Map<String, List<SpaceStatus>> zones = new LinkedHashMap<>();
        for (SpaceStatus status : data.spaces()) {
            if (matchesFilter(status)) {
                zones.computeIfAbsent(status.space().getZone(), zone -> new ArrayList<>()).add(status);
            }
        }
        map.getChildren().clear();
        zones.forEach((zone, spaces) -> {
            Label heading = new Label("Zone " + zone);
            heading.getStyleClass().add("zone-title");
            FlowPane bays = new FlowPane(0, 14);
            spaces.forEach(status -> bays.getChildren().add(bay(status)));
            map.getChildren().addAll(heading, bays);
        });
        if (zones.isEmpty()) {
            Label empty = new Label("No space matches the filter.");
            empty.getStyleClass().add("zone-title");
            map.getChildren().add(empty);
        }
    }

    private boolean matchesFilter(SpaceStatus status) {
        if (availableOnly.isSelected() && !status.isAvailable()) {
            return false;
        }
        switch (typeFilter.getValue()) {
            case "Car":        return status.space().getType() == SpaceType.CAR;
            case "Motorcycle": return status.space().getType() == SpaceType.MOTORCYCLE;
            default:           return true;
        }
    }

    private Button bay(SpaceStatus status) {
        Button bay = new Button(status.space().getCode() + "\n" + shortState(status));
        bay.setId("bay-" + status.space().getCode());
        bay.getStyleClass().addAll("bay", styleOf(status));
        if (status.space().getType() == SpaceType.MOTORCYCLE) {
            bay.getStyleClass().add("small-bay");
        }
        if (status.space().getId() == selectedSpaceId) {
            bay.getStyleClass().add("selected");
        }
        bay.setOnAction(event -> {
            selectedSpaceId = status.space().getId();
            drawMap();
            drawDetails();
        });
        return bay;
    }

    /** The state is written out as well as coloured, for users who cannot tell the colours apart. */
    private static String shortState(SpaceStatus status) {
        if (!status.space().isInService()) {
            return "Closed";
        }
        if (status.occupied()) {
            return (status.isMine() ? "Yours" : "Taken") + "\n" + time(status.occupiedUntil());
        }
        return "Free";
    }

    private static String styleOf(SpaceStatus status) {
        if (!status.space().isInService()) {
            return "closed";
        }
        if (status.occupied()) {
            return status.isMine() ? "mine" : "occupied";
        }
        return "available";
    }

    private void drawDetails() {
        details.getChildren().clear();
        SpaceStatus selected = data.spaces().stream()
                .filter(status -> status.space().getId() == selectedSpaceId)
                .findFirst().orElse(null);
        if (selected == null) {
            addDetail("Select a space", "section-title");
            addDetail("Click a space on the map to reserve it or see until when it is taken.", "muted");
            return;
        }
        addDetail("Space " + selected.space().getCode(), "section-title");
        addDetail(label(selected.space().getType()) + " space, zone " + selected.space().getZone(), "muted");

        if (!selected.space().isInService()) {
            addDetail("This space is out of service.", "body-text");
        } else if (selected.isMine()) {
            addDetail("Reserved by you until " + dateTime(selected.occupiedUntil()) + ".", "body-text");
            Button cancel = new Button("Cancel reservation");
            cancel.setId("cancel");
            cancel.getStyleClass().add("danger");
            cancel.setOnAction(event -> cancel(cancel, selected));
            details.getChildren().add(cancel);
        } else if (selected.occupied()) {
            addDetail("Taken until " + dateTime(selected.occupiedUntil()) + ".", "body-text");
        } else {
            drawReservationForm(selected);
        }
    }

    private void drawReservationForm(SpaceStatus selected) {
        ComboBox<Vehicle> vehicle = new ComboBox<>();
        for (Vehicle candidate : data.vehicles()) {
            if (candidate.canParkIn(selected.space().getType())) {
                vehicle.getItems().add(candidate);
            }
        }
        if (vehicle.getItems().isEmpty()) {
            addDetail("You have no registered vehicle that fits this space. "
                    + "Add one on the My vehicles page.", "body-text");
            return;
        }
        vehicle.getSelectionModel().selectFirst();
        vehicle.setMaxWidth(Double.MAX_VALUE);
        int maxHours = app.getUser().getMaxHours();
        Spinner<Integer> hours = new Spinner<>(1, maxHours, 2);
        hours.setMaxWidth(Double.MAX_VALUE);
        Button reserve = new Button("Reserve");
        reserve.setId("reserve");
        reserve.getStyleClass().add("primary");
        reserve.setMaxWidth(Double.MAX_VALUE);
        reserve.setOnAction(event -> reserve(reserve, selected, vehicle.getValue(), hours.getValue()));
        details.getChildren().addAll(new Label("Vehicle"), vehicle,
                new Label("Hours, starting now (at most " + maxHours + ")"), hours, reserve);
    }

    private void reserve(Button button, SpaceStatus selected, Vehicle vehicle, int hours) {
        button.setDisable(true);
        // On success nothing is drawn here: the server's change event refreshes every client.
        app.runInBackground(
                () -> app.getConnection().reserve(selected.space().getId(), vehicle.getId(), hours),
                reservation -> { },
                this::showErrorAndRefresh);
    }

    private void cancel(Button button, SpaceStatus selected) {
        button.setDisable(true);
        app.runInBackground(() -> {
            app.getConnection().cancelReservation(selected.reservationId());
            return null;
        }, done -> { }, this::showErrorAndRefresh);
    }

    private void showErrorAndRefresh(String message) {
        app.showError(message);
        if (app.getConnection() != null) {
            refresh();
        }
    }

    private void addDetail(String text, String styleClass) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add(styleClass);
        details.getChildren().add(label);
    }

    private static HBox legend(String text, String styleClass) {
        Region swatch = new Region();
        swatch.getStyleClass().addAll("swatch", styleClass);
        HBox box = new HBox(6, swatch, new Label(text));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }
}
