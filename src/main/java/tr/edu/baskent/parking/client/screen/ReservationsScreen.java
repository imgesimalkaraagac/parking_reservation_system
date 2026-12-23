package tr.edu.baskent.parking.client.screen;

import javafx.beans.binding.Bindings;
import javafx.scene.control.Button;
import javafx.scene.control.TableView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import tr.edu.baskent.parking.client.ParkingClientApp;
import tr.edu.baskent.parking.common.model.ParkingReservation;

/** The user's active and past reservations. */
public class ReservationsScreen extends AbstractScreen {

    private final TableView<ParkingReservation> table = newTable("You have no reservations yet.");

    public ReservationsScreen(ParkingClientApp app) {
        super(app, "My reservations");
        addReservationColumns(table);
        VBox.setVgrow(table, Priority.ALWAYS);
        getRoot().getChildren().addAll(table, cancelButton(this, table));
    }

    @Override
    public void refresh() {
        load(() -> app.getConnection().listMyReservations(), list -> table.getItems().setAll(list));
    }

    static void addReservationColumns(TableView<ParkingReservation> table) {
        addColumn(table, "Space", ParkingReservation::getSpaceCode);
        addColumn(table, "Plate", ParkingReservation::getPlate);
        addColumn(table, "From", reservation -> dateTime(reservation.getStart()));
        addColumn(table, "Until", reservation -> dateTime(reservation.getEnd()));
        addColumn(table, "Status", reservation -> label(reservation.getStatus()));
    }

    /** A button that cancels the selected reservation. It is enabled only for active ones. */
    static Button cancelButton(AbstractScreen screen, TableView<ParkingReservation> table) {
        Button cancel = new Button("Cancel selected reservation");
        cancel.getStyleClass().add("danger");
        cancel.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            ParkingReservation selected = table.getSelectionModel().getSelectedItem();
            return selected == null || !selected.isActive();
        }, table.getSelectionModel().selectedItemProperty()));
        cancel.setOnAction(event -> {
            long id = table.getSelectionModel().getSelectedItem().getId();
            // The server's change event then refreshes the table.
            screen.load(() -> {
                screen.app.getConnection().cancelReservation(id);
                return null;
            }, done -> { });
        });
        return cancel;
    }
}
