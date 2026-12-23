package tr.edu.baskent.parking.client;

import javafx.application.Application;

/**
 * Run this class from the IDE. Java refuses to start a class that extends Application when JavaFX is
 * on the classpath instead of the module path; starting from a plain class avoids that error.
 */
public final class ClientMain {

    private ClientMain() {
    }

    public static void main(String[] args) {
        Application.launch(ParkingClientApp.class, args);
    }
}
