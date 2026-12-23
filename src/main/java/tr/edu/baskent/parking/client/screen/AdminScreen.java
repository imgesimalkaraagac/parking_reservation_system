package tr.edu.baskent.parking.client.screen;

import java.util.List;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import tr.edu.baskent.parking.client.ParkingClientApp;
import tr.edu.baskent.parking.common.model.ParkingReservation;
import tr.edu.baskent.parking.common.model.ParkingSpace;
import tr.edu.baskent.parking.common.model.SpaceStatus;

/** For administrators: everyone's reservations, and closing or reopening spaces. */
public class AdminScreen extends AbstractScreen {

    private record Data(List<ParkingReservation> reservations, List<SpaceStatus> spaces) {
    }

    private final TableView<ParkingReservation> table = newTable("No reservations yet.");
    private final ComboBox<ParkingSpace> space = new ComboBox<>();
    private final Button toggle = new Button("Close space");

    public AdminScreen(ParkingClientApp app) {
        super(app, "Administration");
        toggle.setOnAction(event -> toggleService(space.getValue()));
        space.setOnAction(event -> updateToggle());
        HBox service = new HBox(10, new Label("Space"), space, toggle);
        service.setAlignment(Pos.CENTER_LEFT);

        Label heading = new Label("Latest reservations of all users");
        heading.getStyleClass().add("section-title");
        addColumn(table, "User", ParkingReservation::getUsername);
        ReservationsScreen.addReservationColumns(table);
        VBox.setVgrow(table, Priority.ALWAYS);
        getRoot().getChildren().addAll(service, heading, table,
                ReservationsScreen.cancelButton(this, table));
    }

    @Override
    public void refresh() {
        load(() -> new Data(app.getConnection().listAllReservations(), app.getConnection().listSpaces()),
                data -> {
                    table.getItems().setAll(data.reservations());
                    int index = Math.max(0, space.getSelectionModel().getSelectedIndex());
                    space.getItems().clear();
                    data.spaces().forEach(status -> space.getItems().add(status.space()));
                    space.getSelectionModel().select(index);
                    updateToggle();
                });
    }

    private void updateToggle() {
        ParkingSpace selected = space.getValue();
        toggle.setText(selected == null || selected.isInService() ? "Close space" : "Reopen space");
    }

    private void toggleService(ParkingSpace selected) {
        if (selected == null) {
            return;
        }
        load(() -> {
            app.getConnection().setSpaceInService(selected.getId(), !selected.isInService());
            return null;
        }, done -> { });
    }
}
