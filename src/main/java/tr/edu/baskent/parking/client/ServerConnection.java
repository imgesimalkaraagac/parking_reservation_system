package tr.edu.baskent.parking.client;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

import tr.edu.baskent.parking.common.exception.ConnectionException;
import tr.edu.baskent.parking.common.exception.ParkingException;
import tr.edu.baskent.parking.common.model.ParkingReservation;
import tr.edu.baskent.parking.common.model.Role;
import tr.edu.baskent.parking.common.model.SpaceStatus;
import tr.edu.baskent.parking.common.model.User;
import tr.edu.baskent.parking.common.model.Vehicle;
import tr.edu.baskent.parking.common.model.VehicleType;
import tr.edu.baskent.parking.common.net.Message;
import tr.edu.baskent.parking.common.net.MessageChannel;
import tr.edu.baskent.parking.common.net.Request;
import tr.edu.baskent.parking.common.net.RequestType;
import tr.edu.baskent.parking.common.net.Response;
import tr.edu.baskent.parking.common.net.ServerEvent;

/**
 * The client's end of the socket. It contains no JavaFX code, so tests and the console demo use it too.
 *
 * A reader thread receives everything. Responses are matched to the waiting caller by request id;
 * events go to the event listener. All request methods block, so never call them on the JavaFX thread.
 */
public class ServerConnection implements AutoCloseable {

    private static final int CONNECT_TIMEOUT_MS = 4_000;
    private static final int RESPONSE_TIMEOUT_SECONDS = 10;

    private final MessageChannel channel;
    private final AtomicLong nextId = new AtomicLong(1);
    private final Map<Long, CompletableFuture<Response>> waiting = new ConcurrentHashMap<>();

    private volatile boolean closed;
    private volatile Runnable changeListener = () -> { };
    private volatile Runnable disconnectListener = () -> { };

    public ServerConnection(String host, int port) throws ConnectionException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            channel = new MessageChannel(socket);
        } catch (IOException e) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // nothing more can be done
            }
            throw new ConnectionException("Cannot reach the server at " + host + ":" + port + ".");
        }
        Thread reader = new Thread(this::readMessages, "server-reader");
        reader.setDaemon(true);
        reader.start();
    }

    /** Called on the reader thread whenever the server reports a change of parking spaces. */
    public void setChangeListener(Runnable listener) {
        this.changeListener = listener;
    }

    /** Called on the reader thread when the connection is lost (not when close() was called). */
    public void setDisconnectListener(Runnable listener) {
        this.disconnectListener = listener;
    }

    // ---------------------------------------------------------------- operations

    public User login(String username, String password) throws ParkingException {
        return (User) call(RequestType.LOGIN, "username", username, "password", password);
    }

    public User register(String username, String fullName, String password, Role role)
            throws ParkingException {
        return (User) call(RequestType.REGISTER, "username", username, "fullName", fullName,
                "password", password, "role", role.name());
    }

    public void logout() throws ParkingException {
        call(RequestType.LOGOUT);
    }

    @SuppressWarnings("unchecked")
    public List<SpaceStatus> listSpaces() throws ParkingException {
        return (List<SpaceStatus>) call(RequestType.LIST_SPACES);
    }

    @SuppressWarnings("unchecked")
    public List<Vehicle> listVehicles() throws ParkingException {
        return (List<Vehicle>) call(RequestType.LIST_VEHICLES);
    }

    public Vehicle addVehicle(String plate, String brand, VehicleType type) throws ParkingException {
        return (Vehicle) call(RequestType.ADD_VEHICLE, "plate", plate, "brand", brand,
                "type", type.name());
    }

    public void removeVehicle(long vehicleId) throws ParkingException {
        call(RequestType.REMOVE_VEHICLE, "vehicleId", String.valueOf(vehicleId));
    }

    @SuppressWarnings("unchecked")
    public List<ParkingReservation> listMyReservations() throws ParkingException {
        return (List<ParkingReservation>) call(RequestType.LIST_MY_RESERVATIONS);
    }

    public ParkingReservation reserve(long spaceId, long vehicleId, int hours) throws ParkingException {
        return (ParkingReservation) call(RequestType.RESERVE, "spaceId", String.valueOf(spaceId),
                "vehicleId", String.valueOf(vehicleId), "hours", String.valueOf(hours));
    }

    public void cancelReservation(long reservationId) throws ParkingException {
        call(RequestType.CANCEL_RESERVATION, "reservationId", String.valueOf(reservationId));
    }

    @SuppressWarnings("unchecked")
    public List<ParkingReservation> listAllReservations() throws ParkingException {
        return (List<ParkingReservation>) call(RequestType.LIST_ALL_RESERVATIONS);
    }

    public void setSpaceInService(long spaceId, boolean inService) throws ParkingException {
        call(RequestType.SET_SPACE_SERVICE, "spaceId", String.valueOf(spaceId),
                "inService", String.valueOf(inService));
    }

    // ---------------------------------------------------------------- plumbing

    /** Sends one request and waits for its response. Parameters are name, value, name, value... */
    private Object call(RequestType type, String... namesAndValues) throws ParkingException {
        Map<String, String> params = new HashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            params.put(namesAndValues[i], namesAndValues[i + 1]);
        }
        long id = nextId.getAndIncrement();
        CompletableFuture<Response> future = new CompletableFuture<>();
        waiting.put(id, future);
        try {
            if (closed) {
                throw new ConnectionException("The connection to the server is closed.");
            }
            channel.send(new Request(id, type, params));
            Response response = future.get(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!response.isOk()) {
                throw new ParkingException(response.error(), response.message());
            }
            return response.data();
        } catch (IOException | ExecutionException e) {
            throw new ConnectionException("The connection to the server was lost.");
        } catch (TimeoutException e) {
            throw new ConnectionException("The server did not answer in time.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ConnectionException("The request was interrupted.");
        } finally {
            waiting.remove(id);
        }
    }

    private void readMessages() {
        try {
            while (true) {
                Message message = channel.receive();
                if (message instanceof Response response) {
                    CompletableFuture<Response> future = waiting.get(response.requestId());
                    if (future != null) {
                        future.complete(response);
                    }
                } else if (message instanceof ServerEvent) {
                    changeListener.run();
                }
            }
        } catch (IOException e) {
            boolean expected = closed;
            closed = true;
            waiting.values().forEach(future -> future.completeExceptionally(e));
            if (!expected) {
                disconnectListener.run();
            }
        }
    }

    @Override
    public void close() {
        closed = true;
        try {
            channel.close();
        } catch (IOException e) {
            // the socket is unusable either way
        }
    }
}
