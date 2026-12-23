package tr.edu.baskent.parking.server;

import java.io.IOException;
import java.time.Clock;

import tr.edu.baskent.parking.server.repository.Database;

/** Starts the server. Optional arguments: port (default 5050) and database file (parking.db). */
public final class ServerMain {

    private ServerMain() {
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 5050;
        String file = args.length > 1 ? args[1] : "parking.db";

        Database database = new Database(file);
        ParkingServer server = new ParkingServer(port, new ParkingService(database, Clock.systemUTC()));
        server.start();

        // Runs on Ctrl+C or when the IDE stops the program.
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                server.close();
            } catch (IOException e) {
                System.err.println("Could not stop cleanly: " + e.getMessage());
            }
            database.close();
        }));
    }
}
