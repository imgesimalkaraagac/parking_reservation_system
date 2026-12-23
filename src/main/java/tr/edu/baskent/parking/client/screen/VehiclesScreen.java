package tr.edu.baskent.parking.client.screen;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import tr.edu.baskent.parking.client.ParkingClientApp;
import tr.edu.baskent.parking.common.model.Vehicle;
import tr.edu.baskent.parking.common.model.VehicleType;

/** Lists, adds and removes the user's own vehicles. */
public class VehiclesScreen extends AbstractScreen {

    private final TableView<Vehicle> table = newTable("You have not registered a vehicle yet.");
    private final TextField plate = new TextField();
    private final TextField brand = new TextField();
    private final ComboBox<VehicleType> type = new ComboBox<>();

    public VehiclesScreen(ParkingClientApp app) {
        super(app, "My vehicles");
        addColumn(table, "Plate", Vehicle::getPlate);
        addColumn(table, "Brand / model", Vehicle::getBrand);
        addColumn(table, "Type", vehicle -> label(vehicle.getType()));
        VBox.setVgrow(table, Priority.ALWAYS);

        plate.setPromptText("Plate, e.g. 06 ABC 123");
        brand.setPromptText("Brand / model");
        type.getItems().addAll(VehicleType.values());
        type.setValue(VehicleType.CAR);
        Button add = new Button("Add vehicle");
        add.getStyleClass().add("primary");
        add.setOnAction(event -> addVehicle());
        HBox form = new HBox(10, plate, brand, type, add);
        form.setAlignment(Pos.CENTER_LEFT);

        Button remove = new Button("Remove selected");
        remove.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        remove.setOnAction(event -> removeVehicle(table.getSelectionModel().getSelectedItem()));
        getRoot().getChildren().addAll(form, table, remove);
    }

    @Override
    public void refresh() {
        load(() -> app.getConnection().listVehicles(), vehicles -> table.getItems().setAll(vehicles));
    }

    private void addVehicle() {
        String plateText = plate.getText();
        String brandText = brand.getText();
        VehicleType chosenType = type.getValue();
        load(() -> app.getConnection().addVehicle(plateText, brandText, chosenType), vehicle -> {
            plate.clear();
            brand.clear();
            refresh();
        });
    }

    private void removeVehicle(Vehicle vehicle) {
        load(() -> {
            app.getConnection().removeVehicle(vehicle.getId());
            return null;
        }, done -> refresh());
    }
}
