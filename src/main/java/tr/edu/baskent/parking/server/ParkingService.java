package tr.edu.baskent.parking.server;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

import tr.edu.baskent.parking.common.exception.AccessDeniedException;
import tr.edu.baskent.parking.common.exception.AuthenticationException;
import tr.edu.baskent.parking.common.exception.ConflictException;
import tr.edu.baskent.parking.common.exception.NotFoundException;
import tr.edu.baskent.parking.common.exception.ParkingException;
import tr.edu.baskent.parking.common.exception.ValidationException;
import tr.edu.baskent.parking.common.model.ParkingReservation;
import tr.edu.baskent.parking.common.model.ParkingSpace;
import tr.edu.baskent.parking.common.model.ReservationStatus;
import tr.edu.baskent.parking.common.model.Role;
import tr.edu.baskent.parking.common.model.SpaceStatus;
import tr.edu.baskent.parking.common.model.User;
import tr.edu.baskent.parking.common.model.Vehicle;
import tr.edu.baskent.parking.common.model.VehicleType;
import tr.edu.baskent.parking.common.util.Validator;
import tr.edu.baskent.parking.server.repository.Database;
import tr.edu.baskent.parking.server.repository.ReservationRepository;
import tr.edu.baskent.parking.server.repository.SpaceRepository;
import tr.edu.baskent.parking.server.repository.UserRepository;
import tr.edu.baskent.parking.server.repository.VehicleRepository;
import tr.edu.baskent.parking.server.security.PasswordHasher;

/**
 * All business rules. Many client threads call this object at the same time.
 *
 * Every method that touches the database holds {@link #lock}. That makes "check that the space is
 * free" and "store the reservation" one indivisible step, so two users cannot both pass the check.
 */
public class ParkingService {

    private static final int HISTORY_LIMIT = 200;

    private final UserRepository users;
    private final VehicleRepository vehicles;
    private final SpaceRepository spaces;
    private final ReservationRepository reservations;
    private final Clock clock;
    private final ReentrantLock lock = new ReentrantLock(true); // fair: first come, first served

    private volatile Runnable changeListener = () -> { };

    /** @param clock source of the current time; tests pass one that they can move forward */
    public ParkingService(Database database, Clock clock) {
        this.users = new UserRepository(database);
        this.vehicles = new VehicleRepository(database);
        this.spaces = new SpaceRepository(database);
        this.reservations = new ReservationRepository(database);
        this.clock = clock;
    }

    /** The listener is called, without the lock held, after the state of any space has changed. */
    public void setChangeListener(Runnable listener) {
        this.changeListener = listener;
    }

    // ---------------------------------------------------------------- accounts

    public User login(String username, String password) throws ParkingException {
        String name = Validator.username(username);
        Optional<UserRepository.Credentials> credentials;
        lock.lock();
        try {
            credentials = users.findCredentials(name);
        } finally {
            lock.unlock();
        }
        // Hashing is slow on purpose, so it is done outside the lock.
        if (password == null || credentials.isEmpty()
                || !PasswordHasher.matches(password, credentials.get().passwordHash())) {
            throw new AuthenticationException("Wrong username or password.");
        }
        return credentials.get().user();
    }

    public User register(String username, String fullName, String password, Role role)
            throws ParkingException {
        String name = Validator.username(username);
        String displayName = Validator.text(fullName, "Full name", 60);
        Validator.password(password);
        if (role == Role.ADMIN) {
            throw new AccessDeniedException("Administrator accounts cannot be self-registered.");
        }
        String hash = PasswordHasher.hash(password);
        lock.lock();
        try {
            if (users.findByUsername(name).isPresent()) {
                throw new ConflictException("This username is already taken.");
            }
            return users.add(name, displayName, role, hash);
        } finally {
            lock.unlock();
        }
    }

    // ---------------------------------------------------------------- vehicles

    public List<Vehicle> listVehicles(User user) {
        lock.lock();
        try {
            return vehicles.findByOwner(user.getId());
        } finally {
            lock.unlock();
        }
    }

    public Vehicle addVehicle(User user, String plateInput, String brandInput, VehicleType type)
            throws ParkingException {
        String plate = Validator.plate(plateInput);
        String brand = Validator.text(brandInput, "Brand / model", 40);
        lock.lock();
        try {
            if (vehicles.findByPlate(plate).isPresent()) {
                throw new ConflictException("A vehicle with plate " + plate + " is already registered.");
            }
            return vehicles.add(user.getId(), plate, brand, type);
        } finally {
            lock.unlock();
        }
    }

    public void removeVehicle(User user, long vehicleId) throws ParkingException {
        lock.lock();
        try {
            reservations.completeExpired(clock.instant());
            Vehicle vehicle = ownVehicle(user, vehicleId);
            if (reservations.findActiveByPlate(vehicle.getPlate()).isPresent()) {
                throw new ConflictException("Cancel this vehicle's active reservation first.");
            }
            vehicles.delete(vehicleId);
        } finally {
            lock.unlock();
        }
    }

    // ---------------------------------------------------------------- spaces and reservations

    /** The state of every space, as the given user may see it. */
    public List<SpaceStatus> listSpaces(User user) {
        lock.lock();
        try {
            Instant now = clock.instant();
            Map<Long, ParkingReservation> activeBySpace = new HashMap<>();
            for (ParkingReservation reservation : reservations.findActive()) {
                if (reservation.getEnd().isAfter(now)) {
                    activeBySpace.put(reservation.getSpaceId(), reservation);
                }
            }
            List<SpaceStatus> result = new ArrayList<>();
            for (ParkingSpace space : spaces.findAll()) {
                ParkingReservation active = activeBySpace.get(space.getId());
                if (active == null) {
                    result.add(new SpaceStatus(space, false, 0, null));
                } else {
                    long ownId = active.belongsTo(user) ? active.getId() : 0;
                    result.add(new SpaceStatus(space, true, ownId, active.getEnd()));
                }
            }
            return result;
        } finally {
            lock.unlock();
        }
    }

    /** Reserves a space from now on. Exactly one of several simultaneous callers can succeed. */
    public ParkingReservation reserve(User user, long spaceId, long vehicleId, long hours)
            throws ParkingException {
        if (hours < 1 || hours > user.getMaxHours()) {
            throw new ValidationException("Duration must be 1-" + user.getMaxHours() + " hours.");
        }
        ParkingReservation reservation;
        lock.lock();
        try {
            Instant now = clock.instant();
            reservations.completeExpired(now); // do not wait for the background task

            ParkingSpace space = findSpace(spaceId);
            Vehicle vehicle = ownVehicle(user, vehicleId);
            if (!space.isInService()) {
                throw new ConflictException("Space " + space.getCode() + " is out of service.");
            }
            if (!vehicle.canParkIn(space.getType())) {
                throw new ValidationException("This vehicle cannot use space " + space.getCode() + ".");
            }
            if (reservations.findActiveBySpace(spaceId).isPresent()) {
                throw new ConflictException(
                        "Space " + space.getCode() + " has just been reserved by someone else.");
            }
            if (reservations.findActiveByPlate(vehicle.getPlate()).isPresent()) {
                throw new ConflictException("This vehicle already has an active reservation.");
            }
            if (reservations.countActiveByUser(user.getId()) >= user.getMaxActiveReservations()) {
                throw new ConflictException("You have reached your limit of "
                        + user.getMaxActiveReservations() + " active reservation(s).");
            }
            reservation = reservations.add(space, user, vehicle.getPlate(),
                    now, now.plus(Duration.ofHours(hours)));
        } finally {
            lock.unlock();
        }
        changeListener.run();
        return reservation;
    }

    /** Cancels a reservation. Users may cancel their own; administrators may cancel any. */
    public void cancel(User user, long reservationId) throws ParkingException {
        lock.lock();
        try {
            reservations.completeExpired(clock.instant());
            ParkingReservation reservation = reservations.findById(reservationId)
                    .orElseThrow(() -> new NotFoundException("Reservation not found."));
            if (!reservation.belongsTo(user) && !user.canManageParking()) {
                throw new AccessDeniedException("This reservation belongs to another user.");
            }
            if (!reservation.isActive()) {
                throw new ConflictException("This reservation is no longer active.");
            }
            reservations.setStatus(reservationId, ReservationStatus.CANCELLED);
        } finally {
            lock.unlock();
        }
        changeListener.run();
    }

    public List<ParkingReservation> listReservations(User user) {
        lock.lock();
        try {
            reservations.completeExpired(clock.instant());
            return reservations.findByUser(user.getId());
        } finally {
            lock.unlock();
        }
    }

    /** Called periodically by the server's background thread. */
    public void completeExpired() {
        int completed;
        lock.lock();
        try {
            completed = reservations.completeExpired(clock.instant());
        } finally {
            lock.unlock();
        }
        if (completed > 0) {
            changeListener.run();
        }
    }

    // ---------------------------------------------------------------- administration

    public List<ParkingReservation> listAllReservations(User user) throws ParkingException {
        requireManager(user);
        lock.lock();
        try {
            reservations.completeExpired(clock.instant());
            return reservations.findLatest(HISTORY_LIMIT);
        } finally {
            lock.unlock();
        }
    }

    public void setSpaceInService(User user, long spaceId, boolean inService) throws ParkingException {
        requireManager(user);
        lock.lock();
        try {
            reservations.completeExpired(clock.instant());
            ParkingSpace space = findSpace(spaceId);
            if (!inService && reservations.findActiveBySpace(spaceId).isPresent()) {
                throw new ConflictException(
                        "Space " + space.getCode() + " is reserved. Cancel the reservation first.");
            }
            spaces.setInService(spaceId, inService);
        } finally {
            lock.unlock();
        }
        changeListener.run();
    }

    // ---------------------------------------------------------------- helpers

    private static void requireManager(User user) throws AccessDeniedException {
        if (!user.canManageParking()) {
            throw new AccessDeniedException("Only administrators can do this.");
        }
    }

    private ParkingSpace findSpace(long spaceId) throws NotFoundException {
        return spaces.findById(spaceId)
                .orElseThrow(() -> new NotFoundException("Parking space not found."));
    }

    /** Someone else's vehicle is reported as "not found", so ids cannot be probed. */
    private Vehicle ownVehicle(User user, long vehicleId) throws NotFoundException {
        return vehicles.findById(vehicleId)
                .filter(vehicle -> vehicle.getOwnerId() == user.getId())
                .orElseThrow(() -> new NotFoundException("Vehicle not found."));
    }
}
