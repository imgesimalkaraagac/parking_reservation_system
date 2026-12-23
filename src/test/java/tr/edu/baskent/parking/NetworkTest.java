package tr.edu.baskent.parking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tr.edu.baskent.parking.client.ServerConnection;
import tr.edu.baskent.parking.common.exception.ErrorCode;
import tr.edu.baskent.parking.common.exception.ParkingException;
import tr.edu.baskent.parking.common.model.Role;
import tr.edu.baskent.parking.common.model.SpaceStatus;
import tr.edu.baskent.parking.common.model.Vehicle;
import tr.edu.baskent.parking.common.model.VehicleType;
import tr.edu.baskent.parking.server.ParkingServer;
import tr.edu.baskent.parking.server.ParkingService;
import tr.edu.baskent.parking.server.repository.Database;

/** Real sockets, a real server and several clients, all inside one process. */
class NetworkTest {

    private Database database;
    private ParkingServer server;
    private final List<ServerConnection> connections = new ArrayList<>();

    @BeforeEach
    void startServer() throws Exception {
        database = new Database(":memory:");
        server = new ParkingServer(0, new ParkingService(database, Clock.systemUTC()));
        server.start();
    }

    @AfterEach
    void stopServer() throws Exception {
        connections.forEach(ServerConnection::close);
        server.close();
        database.close();
    }

    private ServerConnection connect() throws ParkingException {
        ServerConnection connection = new ServerConnection("localhost", server.getPort());
        connections.add(connection);
        return connection;
    }

    private static ErrorCode codeOf(org.junit.jupiter.api.function.Executable action) {
        return assertThrows(ParkingException.class, action).getCode();
    }

    @Test
    void requestsNeedALogin() throws ParkingException {
        ServerConnection client = connect();
        assertEquals(ErrorCode.AUTHENTICATION, codeOf(client::listSpaces));
        client.login("student", "student123");
        assertEquals(32, client.listSpaces().size());
        client.logout();
        assertEquals(ErrorCode.AUTHENTICATION, codeOf(client::listSpaces));
    }

    @Test
    void otherClientsAreNotifiedAndSeeTheChange() throws Exception {
        ServerConnection student = connect();
        ServerConnection staff = connect();
        student.login("student", "student123");
        staff.login("staff", "staff123");
        CountDownLatch notified = new CountDownLatch(1);
        staff.setChangeListener(notified::countDown);

        Vehicle car = student.addVehicle("06ABC123", "Fiat", VehicleType.CAR);
        long reservation = student.reserve(1, car.getId(), 1).getId();

        assertTrue(notified.await(3, TimeUnit.SECONDS), "staff client must receive the event");
        SpaceStatus seenByStaff = staff.listSpaces().get(0);
        assertTrue(seenByStaff.occupied());
        assertFalse(seenByStaff.isMine());
        assertEquals(ErrorCode.FORBIDDEN, codeOf(() -> staff.cancelReservation(reservation)));
        assertEquals(ErrorCode.FORBIDDEN, codeOf(staff::listAllReservations));
    }

    @Test
    void twentyClientsCompeteForOneSpace() throws Exception {
        int clients = 20;
        List<ServerConnection> all = new ArrayList<>();
        List<Vehicle> cars = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            ServerConnection client = connect();
            client.register("client" + i, "Client " + i, "secret1", Role.STUDENT);
            client.login("client" + i, "secret1");
            all.add(client);
            cars.add(client.addVehicle(String.format("06AB%03d", i), "Car", VehicleType.CAR));
        }
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(clients);
        List<Future<ErrorCode>> results = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            int number = i;
            results.add(pool.submit(() -> {
                start.await();
                try {
                    all.get(number).reserve(1, cars.get(number).getId(), 1);
                    return null;
                } catch (ParkingException e) {
                    return e.getCode();
                }
            }));
        }
        start.countDown();
        int successes = 0;
        for (Future<ErrorCode> result : results) {
            ErrorCode error = result.get();
            if (error == null) {
                successes++;
            } else {
                assertEquals(ErrorCode.CONFLICT, error);
            }
        }
        pool.shutdown();
        assertEquals(1, successes);
    }

    @Test
    void stoppingTheServerIsReportedToTheClient() throws Exception {
        ServerConnection client = connect();
        client.login("student", "student123");
        CountDownLatch disconnected = new CountDownLatch(1);
        client.setDisconnectListener(disconnected::countDown);
        server.close();
        assertTrue(disconnected.await(3, TimeUnit.SECONDS));
        assertEquals(ErrorCode.CONNECTION, codeOf(client::listSpaces));
    }

    @Test
    void foreignObjectsAreRefusedAndTheServerKeepsRunning() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(new java.io.File("anything")); // not on the allow-list
        }
        try (Socket socket = new Socket("localhost", server.getPort())) {
            socket.setSoTimeout(3000);
            socket.getOutputStream().write(bytes.toByteArray());
            assertTrue(isClosedByServer(socket), "server must close the connection");
        }
        assertEquals(32, loginAndCount());
    }

    /** A closed connection shows up either as end of stream or as a reset. */
    private static boolean isClosedByServer(Socket socket) throws IOException {
        try {
            socket.getInputStream().readNBytes(4); // the server's stream header
            return socket.getInputStream().read() == -1;
        } catch (SocketException e) {
            return true;
        }
    }

    private int loginAndCount() throws ParkingException {
        ServerConnection client = connect();
        client.login("student", "student123");
        return client.listSpaces().size();
    }
}
