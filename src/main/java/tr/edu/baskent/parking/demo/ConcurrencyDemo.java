package tr.edu.baskent.parking.demo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import tr.edu.baskent.parking.client.ServerConnection;
import tr.edu.baskent.parking.common.exception.ParkingException;
import tr.edu.baskent.parking.common.model.ParkingReservation;
import tr.edu.baskent.parking.common.model.Role;
import tr.edu.baskent.parking.common.model.SpaceStatus;
import tr.edu.baskent.parking.common.model.Vehicle;
import tr.edu.baskent.parking.common.model.VehicleType;

/**
 * Presentation demo. Start ServerMain first, then run this: 10 clients, each with its own
 * connection, try to reserve the SAME space at the same moment. Exactly one succeeds.
 * Its reservation is cancelled at the end, but the demo users stay in the database.
 */
public final class ConcurrencyDemo {

    private static final int CLIENTS = 10;

    private ConcurrencyDemo() {
    }

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 5050;

        // Each run needs new usernames and plates; the last digits of the clock provide them.
        int run = (int) (System.currentTimeMillis() / 1000 % 1000);
        List<ServerConnection> connections = new ArrayList<>();
        List<Vehicle> vehicles = new ArrayList<>();
        for (int i = 0; i < CLIENTS; i++) {
            ServerConnection connection = new ServerConnection(host, port);
            String username = "demo" + System.currentTimeMillis() + "." + i;
            connection.register(username, "Demo User " + i, "demo123", Role.STUDENT);
            connection.login(username, "demo123");
            connections.add(connection);
            String plate = String.format("06D%c%03d%d", 'A' + i, run, i);
            vehicles.add(connection.addVehicle(plate, "Demo car", VehicleType.CAR));
        }
        SpaceStatus target = connections.get(0).listSpaces().stream()
                .filter(SpaceStatus::isAvailable).findFirst().orElseThrow();
        System.out.println(CLIENTS + " clients are about to reserve " + target.space().getCode());

        AtomicInteger successes = new AtomicInteger();
        CountDownLatch startSignal = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < CLIENTS; i++) {
            int number = i;
            Thread thread = new Thread(() -> {
                ServerConnection connection = connections.get(number);
                try {
                    startSignal.await();
                    connection.reserve(target.space().getId(), vehicles.get(number).getId(), 1);
                    successes.incrementAndGet();
                    System.out.println("Client " + number + ": RESERVED");
                } catch (ParkingException e) {
                    System.out.println("Client " + number + ": refused - " + e.getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads.add(thread);
            thread.start();
        }
        startSignal.countDown(); // releases all threads together
        for (Thread thread : threads) {
            thread.join();
        }
        System.out.println("Successful reservations: " + successes.get() + " (expected: 1)");

        for (ServerConnection connection : connections) {
            for (ParkingReservation reservation : connection.listMyReservations()) {
                connection.cancelReservation(reservation.getId());
            }
            connection.close();
        }
    }
}
