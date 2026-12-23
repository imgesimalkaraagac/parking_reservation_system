package tr.edu.baskent.parking.client.screen;

import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import tr.edu.baskent.parking.client.ParkingClientApp;
import tr.edu.baskent.parking.client.ServerConnection;
import tr.edu.baskent.parking.common.exception.ValidationException;
import tr.edu.baskent.parking.common.model.Role;
import tr.edu.baskent.parking.common.model.User;

public class RegisterScreen implements Screen {

    private final ParkingClientApp app;
    private final StackPane root;
    private final TextField fullName = new TextField();
    private final TextField username = new TextField();
    private final PasswordField password = new PasswordField();
    private final PasswordField repeat = new PasswordField();
    private final ComboBox<Role> role = new ComboBox<>();
    private final Label message = new Label();
    private final Button create = new Button("Create account");

    public RegisterScreen(ParkingClientApp app) {
        this.app = app;
        Label heading = new Label("Create an account");
        heading.getStyleClass().add("page-title");
        role.getItems().addAll(Role.STUDENT, Role.STAFF);
        role.setValue(Role.STUDENT);
        role.setMaxWidth(Double.MAX_VALUE);
        message.getStyleClass().add("error-text");
        message.setWrapText(true);

        create.getStyleClass().add("primary");
        create.setDefaultButton(true);
        create.setOnAction(event -> register());
        Button back = new Button("Back");
        back.setCancelButton(true);
        back.setOnAction(event -> app.showLogin(""));

        VBox card = new VBox(8, heading,
                new Label("Full name"), fullName,
                new Label("Username"), username,
                new Label("Password (at least 6 characters)"), password,
                new Label("Repeat password"), repeat,
                new Label("I am a"), role,
                message, new HBox(8, create, back));
        card.getStyleClass().add("card");
        card.setMaxSize(380, VBox.USE_PREF_SIZE);
        root = new StackPane(card);
        root.getStyleClass().add("login-background");
    }

    @Override
    public String getTitle() {
        return "Create an account";
    }

    @Override
    public Parent getRoot() {
        return root;
    }

    private void register() {
        String name = username.getText();
        String display = fullName.getText();
        String secret = password.getText();
        String secondSecret = repeat.getText();
        Role chosenRole = role.getValue();
        create.setDisable(true);
        message.setText("");
        app.<User>runInBackground(() -> {
            if (!secret.equals(secondSecret)) {
                throw new ValidationException("The two passwords are different.");
            }
            try (ServerConnection connection = LoginScreen.connect(LoginScreen.lastAddress())) {
                return connection.register(name, display, secret, chosenRole);
            }
        }, user -> app.showLogin("Account created. You can log in as " + user.getUsername() + "."),
        error -> {
            message.setText(error);
            create.setDisable(false);
        });
    }
}
