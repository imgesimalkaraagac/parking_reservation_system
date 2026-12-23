package tr.edu.baskent.parking.client.screen;

import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import tr.edu.baskent.parking.client.ParkingClientApp;
import tr.edu.baskent.parking.client.ServerConnection;
import tr.edu.baskent.parking.common.exception.ConnectionException;
import tr.edu.baskent.parking.common.exception.ParkingException;
import tr.edu.baskent.parking.common.exception.ValidationException;
import tr.edu.baskent.parking.common.model.User;
import tr.edu.baskent.parking.common.util.Validator;

public class LoginScreen implements Screen {

    /** The server address is remembered while the program runs. */
    private static String lastAddress = "localhost:5050";

    private record Session(ServerConnection connection, User user) {
    }

    private final ParkingClientApp app;
    private final StackPane root;
    private final TextField address = new TextField(lastAddress);
    private final TextField username = new TextField();
    private final PasswordField password = new PasswordField();
    private final Label message = new Label();
    private final Button loginButton = new Button("Log in");

    public LoginScreen(ParkingClientApp app, String notice) {
        this.app = app;
        Label heading = new Label("Campus Parking");
        heading.getStyleClass().add("page-title");
        Label subtitle = new Label("Log in to find and reserve a space.");
        subtitle.getStyleClass().add("muted");
        message.setText(notice);
        message.setWrapText(true);

        username.setId("username");
        password.setId("password");
        loginButton.setId("login");
        loginButton.getStyleClass().add("primary");
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setDefaultButton(true);
        loginButton.setOnAction(event -> login());
        Hyperlink register = new Hyperlink("Create an account");
        register.setId("register");
        register.setOnAction(event -> app.showRegister());

        VBox card = new VBox(8, heading, subtitle,
                new Label("Username"), username,
                new Label("Password"), password,
                new Label("Server"), address,
                message, loginButton, centered(register));
        card.getStyleClass().add("card");
        card.setMaxSize(380, VBox.USE_PREF_SIZE);
        root = new StackPane(card);
        root.getStyleClass().add("login-background");
    }

    @Override
    public String getTitle() {
        return "Log in";
    }

    @Override
    public Parent getRoot() {
        return root;
    }

    private void login() {
        String server = address.getText();
        String name = username.getText();
        String secret = password.getText();
        lastAddress = server;
        loginButton.setDisable(true);
        message.setText("");
        app.runInBackground(() -> openSession(server, name, secret),
                session -> app.openSession(session.connection(), session.user()),
                error -> {
                    message.getStyleClass().add("error-text");
                    message.setText(error);
                    loginButton.setDisable(false);
                });
    }

    private static Session openSession(String server, String name, String secret) throws ParkingException {
        ServerConnection connection = connect(server);
        try {
            return new Session(connection, connection.login(name, secret));
        } catch (ParkingException e) {
            connection.close();
            throw e;
        }
    }

    /** Connects to the address typed on the login screen, in the form host:port. */
    static ServerConnection connect(String address) throws ValidationException, ConnectionException {
        String[] parts = address.trim().split(":");
        if (parts.length != 2 || parts[0].isBlank()) {
            throw new ValidationException("Server must look like localhost:5050.");
        }
        long port = Validator.number(parts[1], "Port");
        if (port < 1 || port > 65535) {
            throw new ValidationException("Port must be between 1 and 65535.");
        }
        return new ServerConnection(parts[0], (int) port);
    }

    static String lastAddress() {
        return lastAddress;
    }

    private static HBox centered(Hyperlink link) {
        HBox box = new HBox(link);
        box.setAlignment(Pos.CENTER);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }
}
