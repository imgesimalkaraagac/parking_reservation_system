package tr.edu.baskent.parking.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import tr.edu.baskent.parking.common.net.ServerEvent;

/**
 * Accepts connections and owns all server threads:
 * one that accepts clients, one per client, one that pushes events and one that ends expired
 * reservations.
 */
public class ParkingServer implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(ParkingServer.class.getName());
    private static final int EXPIRY_CHECK_SECONDS = 10;

    private final ServerSocket serverSocket;
    private final ParkingService service;
    private final Set<ClientHandler> handlers = ConcurrentHashMap.newKeySet();

    private final ExecutorService clientThreads = Executors.newCachedThreadPool();
    private final ExecutorService eventThread = Executors.newSingleThreadExecutor();
    private final ScheduledExecutorService expiryThread = Executors.newSingleThreadScheduledExecutor();

    /** @param port the port to listen on; 0 picks any free port */
    public ParkingServer(int port, ParkingService service) throws IOException {
        this.serverSocket = new ServerSocket(port);
        this.service = service;
    }

    public int getPort() {
        return serverSocket.getLocalPort();
    }

    /** Starts the background threads and returns immediately. */
    public void start() {
        service.setChangeListener(this::broadcastChange);
        new Thread(this::acceptClients, "accept-clients").start();
        expiryThread.scheduleWithFixedDelay(this::endExpiredReservations,
                EXPIRY_CHECK_SECONDS, EXPIRY_CHECK_SECONDS, TimeUnit.SECONDS);
        LOG.log(Level.INFO, "Server is listening on port {0}", String.valueOf(getPort()));
    }

    private void acceptClients() {
        while (!serverSocket.isClosed()) {
            try {
                Socket socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(socket, this, service);
                handlers.add(handler);
                clientThreads.execute(handler);
            } catch (IOException e) {
                if (!serverSocket.isClosed()) {
                    LOG.log(Level.WARNING, "Could not accept a client", e);
                }
            }
        }
    }

    private void endExpiredReservations() {
        try {
            service.completeExpired();
        } catch (RuntimeException e) {
            // An exception that escaped would silently cancel all later runs of the task.
            LOG.log(Level.SEVERE, "Expiry check failed", e);
        }
    }

    /** Sending happens on its own thread, so the user who made the change does not wait for it. */
    private void broadcastChange() {
        eventThread.execute(() -> {
            ServerEvent event = new ServerEvent(ServerEvent.Type.PARKING_CHANGED);
            handlers.forEach(handler -> handler.notifyClient(event));
        });
    }

    void remove(ClientHandler handler) {
        handlers.remove(handler);
    }

    @Override
    public void close() throws IOException {
        service.setChangeListener(() -> { });
        serverSocket.close();
        expiryThread.shutdown();
        eventThread.shutdown();
        handlers.forEach(ClientHandler::close);
        clientThreads.shutdown();
        try {
            // Let running requests finish before the caller closes the database.
            clientThreads.awaitTermination(5, TimeUnit.SECONDS);
            expiryThread.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
