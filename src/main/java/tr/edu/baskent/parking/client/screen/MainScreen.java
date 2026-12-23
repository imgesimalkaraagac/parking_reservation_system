package tr.edu.baskent.parking.client.screen;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import tr.edu.baskent.parking.client.ParkingClientApp;

/** The window after login: a menu on the left and the chosen page in the centre. */
public class MainScreen implements Screen {

    private final BorderPane root = new BorderPane();
    private Screen current;

    public MainScreen(ParkingClientApp app) {
        List<Screen> pages = new ArrayList<>(List.of(
                new SpacesScreen(app),
                new VehiclesScreen(app),
                new ReservationsScreen(app),
                new OccupancyScreen(app)));
        if (app.getUser().canManageParking()) {
            pages.add(new AdminScreen(app));
        }

        Label name = new Label(app.getUser().getFullName());
        name.getStyleClass().add("menu-name");
        Label role = new Label(AbstractScreen.label(app.getUser().getRole()));
        role.getStyleClass().add("menu-role");
        VBox menu = new VBox(4, name, role);
        menu.getStyleClass().add("menu");

        ToggleGroup group = new ToggleGroup();
        for (Screen page : pages) {
            ToggleButton button = new ToggleButton(page.getTitle());
            button.setToggleGroup(group);
            button.setMaxWidth(Double.MAX_VALUE);
            button.getStyleClass().add("menu-item");
            button.setOnAction(event -> {
                button.setSelected(true); // clicking the open page again must not deselect it
                show(page);
                page.refresh();
            });
            menu.getChildren().add(button);
        }
        group.getToggles().get(0).setSelected(true);

        Region space = new Region();
        VBox.setVgrow(space, Priority.ALWAYS);
        Button logout = new Button("Log out");
        logout.setMaxWidth(Double.MAX_VALUE);
        logout.getStyleClass().add("menu-item");
        logout.setOnAction(event -> app.closeSession(""));
        menu.getChildren().addAll(space, logout);

        root.setLeft(menu);
        show(pages.get(0));
    }

    private void show(Screen page) {
        current = page;
        root.setCenter(page.getRoot());
    }

    @Override
    public String getTitle() {
        return "Campus Parking";
    }

    @Override
    public Parent getRoot() {
        return root;
    }

    /** Refreshes only the visible page; the others reload when they are opened. */
    @Override
    public void refresh() {
        current.refresh();
    }
}
