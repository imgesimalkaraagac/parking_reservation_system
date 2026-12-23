package tr.edu.baskent.parking.client;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import tr.edu.baskent.parking.client.screen.LoginScreen;
import tr.edu.baskent.parking.client.screen.MainScreen;
import tr.edu.baskent.parking.client.screen.RegisterScreen;
import tr.edu.baskent.parking.common.exception.ParkingException;
import tr.edu.baskent.parking.common.model.User;

/** The JavaFX application: owns the window, the connection and the background threads. */
public class ParkingClientApp extends Application {

    /** Network calls run here, so the window never freezes while waiting for the server. */
    private final ExecutorService background = Executors.newFixedThreadPool(3, task -> {
        Thread thread = new Thread(task, "client-background");
        thread.setDaemon(true);
        return thread;
    });

    private Stage stage;
    private Scene scene;
    private ServerConnection connection;
    private User user;

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        stage.setTitle("Campus Parking");
        stage.setMinWidth(1000);
        stage.setMinHeight(680);
        showLogin("");
        stage.show();
    }

    // ---------------------------------------------------------------- navigation

    public void showLogin(String notice) {
        setRoot(new LoginScreen(this, notice).getRoot());
    }

    public void showRegister() {
        setRoot(new RegisterScreen(this).getRoot());
    }

    /** Called after a successful login. */
    public void openSession(ServerConnection newConnection, User newUser) {
        connection = newConnection;
        user = newUser;
        MainScreen main = new MainScreen(this);
        // Both listeners are called on the reader thread; runLater moves them to the JavaFX thread.
        connection.setChangeListener(() -> Platform.runLater(main::refresh));
        connection.setDisconnectListener(() -> Platform.runLater(() -> {
            if (connection == newConnection) {
                closeSession("The connection to the server was lost. Please log in again.");
            }
        }));
        setRoot(main.getRoot());
        main.refresh();
    }

    public void closeSession(String notice) {
        if (connection != null) {
            connection.close();
            connection = null;
        }
        user = null;
        showLogin(notice);
    }

    private void setRoot(Parent root) {
        if (scene == null) {
            scene = new Scene(root, 1120, 740);
            scene.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());
            stage.setScene(scene);
        } else {
            scene.setRoot(root);
        }
    }

    // ---------------------------------------------------------------- services for the screens

    public ServerConnection getConnection() {
        return connection;
    }

    public User getUser() {
        return user;
    }

    /**
     * Runs work on a background thread and hands the result, or the error text, back on the
     * JavaFX thread, which is the only thread allowed to touch controls.
     */
    public <T> void runInBackground(Callable<T> work, Consumer<T> onSuccess, Consumer<String> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(event -> onSuccess.accept(task.getValue()));
        task.setOnFailed(event -> {
            Throwable error = task.getException();
            if (error instanceof ParkingException) {
                onError.accept(error.getMessage());
            } else {
                error.printStackTrace();
                onError.accept("Unexpected error. See the console for details.");
            }
        });
        background.execute(task);
    }

    public void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setHeaderText(null);
        alert.initOwner(stage);
        alert.show();
    }

    @Override
    public void stop() {
        if (connection != null) {
            connection.close();
        }
        background.shutdownNow();
    }
}
