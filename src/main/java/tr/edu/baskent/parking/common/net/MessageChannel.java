package tr.edu.baskent.parking.common.net;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

/** Sends and receives Message objects over a socket. Used by both the client and the server. */
public class MessageChannel implements Closeable {

    /**
     * Only our own classes and basic JDK types may be deserialized. Without such a filter,
     * Java deserialization lets a hostile peer instantiate any class on the classpath.
     */
    private static final ObjectInputFilter FILTER = ObjectInputFilter.Config.createFilter(
            "maxdepth=12;maxarray=10000;"
            + "tr.edu.baskent.parking.common.**;java.lang.*;java.util.*;java.time.*;!*");

    private final Socket socket;
    private final ObjectOutputStream out;
    private final ObjectInputStream in;

    public MessageChannel(Socket socket) throws IOException {
        this.socket = socket;
        socket.setTcpNoDelay(true);
        // The output side must come first: the ObjectInputStream constructor blocks until it has
        // read the header that the other side's ObjectOutputStream writes.
        out = new ObjectOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        out.flush();
        in = new ObjectInputStream(new BufferedInputStream(socket.getInputStream()));
        in.setObjectInputFilter(FILTER);
    }

    /** Synchronized, because a response and a broadcast may be sent by two threads at once. */
    public synchronized void send(Message message) throws IOException {
        out.writeObject(message);
        out.reset(); // forget sent objects, so memory does not grow on a long connection
        out.flush();
    }

    /** Blocks until the next message arrives. Only one thread may call this. */
    public Message receive() throws IOException {
        try {
            return (Message) in.readObject();
        } catch (ClassNotFoundException | ClassCastException e) {
            throw new IOException("Unexpected data received", e);
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
