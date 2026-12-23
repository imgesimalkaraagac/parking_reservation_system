package tr.edu.baskent.parking.server;

import java.io.EOFException;
import java.io.IOException;
import java.io.Serializable;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import tr.edu.baskent.parking.common.exception.AuthenticationException;
import tr.edu.baskent.parking.common.exception.ErrorCode;
import tr.edu.baskent.parking.common.exception.ParkingException;
import tr.edu.baskent.parking.common.model.Role;
import tr.edu.baskent.parking.common.model.User;
import tr.edu.baskent.parking.common.model.VehicleType;
import tr.edu.baskent.parking.common.net.Message;
import tr.edu.baskent.parking.common.net.MessageChannel;
import tr.edu.baskent.parking.common.net.Request;
import tr.edu.baskent.parking.common.net.Response;
import tr.edu.baskent.parking.common.net.ServerEvent;
import tr.edu.baskent.parking.common.util.Validator;

/** Serves one connected client. Each handler runs on its own thread. */
class ClientHandler implements Runnable {

    private static final Logger LOG = Logger.getLogger(ClientHandler.class.getName());

    private final Socket socket;
    private final ParkingServer server;
    private final ParkingService service;

    private volatile MessageChannel channel;
    /** Who is logged in on this connection. Requests never say who they come from. */
    private volatile User user;

    ClientHandler(Socket socket, ParkingServer server, ParkingService service) {
        this.socket = socket;
        this.server = server;
        this.service = service;
    }

    @Override
    public void run() {
        try (MessageChannel opened = new MessageChannel(socket)) {
            channel = opened;
            while (true) {
                Message message = opened.receive();
                if (message instanceof Request request) {
                    opened.send(handle(request));
                }
            }
        } catch (EOFException | SocketException e) {
            LOG.fine("Client disconnected");
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Connection closed: {0}", e.toString());
        } finally {
            close();
            server.remove(this);
        }
    }

    /** Turns every outcome, including failures, into a Response, so one bad request harms nobody. */
    private Response handle(Request request) {
        try {
            return Response.ok(request.id(), execute(request));
        } catch (ParkingException e) {
            return Response.failure(request.id(), e.getCode(), e.getMessage());
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Request failed: " + request.type(), e);
            return Response.failure(request.id(), ErrorCode.SERVER_ERROR, "Unexpected server error.");
        }
    }

    private Serializable execute(Request request) throws ParkingException {
        Map<String, String> p = request.params();
        switch (request.type()) {
            case LOGIN:
                user = service.login(p.get("username"), p.get("password"));
                return user;
            case REGISTER:
                return service.register(p.get("username"), p.get("fullName"), p.get("password"),
                        Validator.choice(Role.class, p.get("role"), "Role"));
            case LOGOUT:
                user = null;
                return null;
            case LIST_SPACES:
                return new ArrayList<>(service.listSpaces(currentUser()));
            case LIST_VEHICLES:
                return new ArrayList<>(service.listVehicles(currentUser()));
            case ADD_VEHICLE:
                return service.addVehicle(currentUser(), p.get("plate"), p.get("brand"),
                        Validator.choice(VehicleType.class, p.get("type"), "Vehicle type"));
            case REMOVE_VEHICLE:
                service.removeVehicle(currentUser(), Validator.number(p.get("vehicleId"), "Vehicle"));
                return null;
            case LIST_MY_RESERVATIONS:
                return new ArrayList<>(service.listReservations(currentUser()));
            case RESERVE:
                return service.reserve(currentUser(), Validator.number(p.get("spaceId"), "Space"),
                        Validator.number(p.get("vehicleId"), "Vehicle"),
                        Validator.number(p.get("hours"), "Duration"));
            case CANCEL_RESERVATION:
                service.cancel(currentUser(), Validator.number(p.get("reservationId"), "Reservation"));
                return null;
            case LIST_ALL_RESERVATIONS:
                return new ArrayList<>(service.listAllReservations(currentUser()));
            case SET_SPACE_SERVICE:
                service.setSpaceInService(currentUser(), Validator.number(p.get("spaceId"), "Space"),
                        Boolean.parseBoolean(p.get("inService")));
                return null;
            default:
                throw new IllegalStateException("Unhandled request type: " + request.type());
        }
    }

    private User currentUser() throws AuthenticationException {
        User current = user;
        if (current == null) {
            throw new AuthenticationException("Please log in first.");
        }
        return current;
    }

    /** Pushes an event to this client if someone is logged in. */
    void notifyClient(ServerEvent event) {
        MessageChannel current = channel;
        if (current == null || user == null) {
            return;
        }
        try {
            current.send(event);
        } catch (IOException e) {
            close(); // the reading thread then ends and removes this handler
        }
    }

    void close() {
        try {
            socket.close();
        } catch (IOException e) {
            LOG.log(Level.FINE, "Could not close the socket", e);
        }
    }
}
