package tr.edu.baskent.parking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tr.edu.baskent.parking.common.exception.AccessDeniedException;
import tr.edu.baskent.parking.common.exception.AuthenticationException;
import tr.edu.baskent.parking.common.exception.ConflictException;
import tr.edu.baskent.parking.common.exception.NotFoundException;
import tr.edu.baskent.parking.common.exception.ParkingException;
import tr.edu.baskent.parking.common.exception.ValidationException;
import tr.edu.baskent.parking.common.model.ParkingReservation;
import tr.edu.baskent.parking.common.model.ReservationStatus;
import tr.edu.baskent.parking.common.model.Role;
import tr.edu.baskent.parking.common.model.SpaceStatus;
import tr.edu.baskent.parking.common.model.SpaceType;
import tr.edu.baskent.parking.common.model.User;
import tr.edu.baskent.parking.common.model.Vehicle;
import tr.edu.baskent.parking.common.model.VehicleType;
import tr.edu.baskent.parking.server.ParkingService;
import tr.edu.baskent.parking.server.repository.DataAccessException;
import tr.edu.baskent.parking.server.repository.Database;
import tr.edu.baskent.parking.server.repository.ReservationRepository;
import tr.edu.baskent.parking.server.repository.SpaceRepository;

class ParkingServiceTest {

    /** A clock that only moves when a test tells it to. */
    private static class ManualClock extends Clock {
        private Instant now = Instant.parse("2026-12-18T08:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    @TempDir
    Path folder;

    private final ManualClock clock = new ManualClock();
    private Database database;
    private ParkingService service;
    private User student;
    private User staff;
    private User admin;

    @BeforeEach
    void setUp() throws ParkingException {
        database = new Database(folder.resolve("test.db").toString());
        service = new ParkingService(database, clock);
        student = service.login("student", "student123");
        staff = service.login("staff", "staff123");
        admin = service.login("admin", "admin123");
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    private SpaceStatus space(User viewer, String code) {
        return service.listSpaces(viewer).stream()
                .filter(status -> status.space().getCode().equals(code)).findFirst().orElseThrow();
    }

    private long id(String code) {
        return space(admin, code).space().getId();
    }

    // ------------------------------------------------------------ accounts

    @Test
    void wrongPasswordAndUnknownUserGiveTheSameError() {
        ParkingException wrong = assertThrows(AuthenticationException.class,
                () -> service.login("student", "nope"));
        ParkingException unknown = assertThrows(AuthenticationException.class,
                () -> service.login("nobody", "nope"));
        assertEquals(wrong.getMessage(), unknown.getMessage());
    }

    @Test
    void registrationRejectsDuplicatesAndAdministrators() throws ParkingException {
        service.register("ayse", "Ayşe Yılmaz", "secret1", Role.STUDENT);
        assertEquals("Ayşe Yılmaz", service.login("AYSE", "secret1").getFullName());
        assertThrows(ConflictException.class,
                () -> service.register("ayse", "Other", "secret1", Role.STAFF));
        assertThrows(AccessDeniedException.class,
                () -> service.register("boss", "Boss", "secret1", Role.ADMIN));
    }

    // ------------------------------------------------------------ reserving

    @Test
    void reservedSpaceIsOccupiedForEveryoneButMineOnlyForTheOwner() throws ParkingException {
        Vehicle car = service.addVehicle(student, "06 abc 123", "Fiat Egea", VehicleType.CAR);
        ParkingReservation reservation = service.reserve(student, id("A-01"), car.getId(), 2);

        assertEquals(clock.instant().plus(Duration.ofHours(2)), reservation.getEnd());
        assertTrue(space(student, "A-01").isMine());
        assertTrue(space(staff, "A-01").occupied());
        assertFalse(space(staff, "A-01").isMine());
        assertTrue(space(staff, "A-02").isAvailable());
    }

    @Test
    void secondUserCannotReserveTheSameSpace() throws ParkingException {
        Vehicle first = service.addVehicle(student, "06ABC123", "Fiat", VehicleType.CAR);
        Vehicle second = service.addVehicle(staff, "06XYZ789", "Renault", VehicleType.CAR);
        service.reserve(student, id("A-01"), first.getId(), 1);
        assertThrows(ConflictException.class,
                () -> service.reserve(staff, id("A-01"), second.getId(), 1));
    }

    /**
     * One round can pass by luck even in code without a lock, so the race is repeated many times.
     * The barrier makes all threads call reserve() at the same moment.
     */
    @Test
    void simultaneousAttemptsAlwaysGiveExactlyOneReservation() throws Exception {
        int threads = 16;
        int rounds = 50;
        long spaceId = id("A-01");
        List<User> users = new ArrayList<>();
        List<Vehicle> cars = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            User user = service.register("user" + i, "User " + i, "secret1", Role.STUDENT);
            users.add(user);
            cars.add(service.addVehicle(user, String.format("06AB%03d", i), "Car", VehicleType.CAR));
        }
        CyclicBarrier barrier = new CyclicBarrier(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        for (int round = 0; round < rounds; round++) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                int number = i;
                results.add(pool.submit(() -> {
                    barrier.await();
                    try {
                        service.reserve(users.get(number), spaceId, cars.get(number).getId(), 1);
                        return true;
                    } catch (ConflictException e) {
                        return false;
                    }
                }));
            }
            int successes = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) {
                    successes++;
                }
            }
            assertEquals(1, successes, "round " + round);
            service.cancel(admin, service.listAllReservations(admin).get(0).getId());
        }
        pool.shutdown();
        assertEquals(rounds, service.listAllReservations(admin).size());
    }

    @Test
    void databaseItselfRefusesASecondActiveReservation() {
        ReservationRepository repository = new ReservationRepository(database);
        var space = new SpaceRepository(database).findById(1).orElseThrow();
        Instant now = clock.instant();
        repository.add(space, student, "06ABC123", now, now.plusSeconds(60));
        assertThrows(DataAccessException.class,
                () -> repository.add(space, staff, "06XYZ789", now, now.plusSeconds(60)));
    }

    @Test
    void limitsAndVehicleRulesAreEnforced() throws ParkingException {
        Vehicle car = service.addVehicle(student, "06ABC123", "Fiat", VehicleType.CAR);
        Vehicle otherCar = service.addVehicle(student, "06ABC124", "Fiat", VehicleType.CAR);
        Vehicle staffCar = service.addVehicle(staff, "06XYZ789", "Renault", VehicleType.CAR);

        assertThrows(ValidationException.class, () -> service.reserve(student, id("A-01"), car.getId(), 0));
        assertThrows(ValidationException.class, () -> service.reserve(student, id("A-01"), car.getId(), 9));
        assertThrows(ValidationException.class, () -> service.reserve(student, id("M-01"), car.getId(), 1));
        assertThrows(NotFoundException.class, () -> service.reserve(student, id("A-01"), staffCar.getId(), 1));
        assertThrows(NotFoundException.class, () -> service.reserve(student, 9999, car.getId(), 1));

        service.reserve(student, id("A-01"), car.getId(), 1);
        assertThrows(ConflictException.class,
                () -> service.reserve(student, id("A-02"), otherCar.getId(), 1), "student limit is one");

        service.reserve(staff, id("A-02"), staffCar.getId(), 1);
        assertThrows(ConflictException.class,
                () -> service.reserve(staff, id("A-03"), staffCar.getId(), 1), "one space per vehicle");
    }

    // ------------------------------------------------------------ ending a reservation

    @Test
    void onlyTheOwnerOrAnAdministratorCanCancel() throws ParkingException {
        Vehicle car = service.addVehicle(student, "06ABC123", "Fiat", VehicleType.CAR);
        long first = service.reserve(student, id("A-01"), car.getId(), 1).getId();
        assertThrows(AccessDeniedException.class, () -> service.cancel(staff, first));
        service.cancel(student, first);
        assertTrue(space(student, "A-01").isAvailable());
        assertThrows(ConflictException.class, () -> service.cancel(student, first), "already cancelled");

        long second = service.reserve(student, id("A-01"), car.getId(), 1).getId();
        service.cancel(admin, second);
        assertTrue(space(student, "A-01").isAvailable());
    }

    @Test
    void expiredReservationFreesTheSpaceAndNotifiesClients() throws ParkingException {
        Vehicle car = service.addVehicle(student, "06ABC123", "Fiat", VehicleType.CAR);
        service.reserve(student, id("A-01"), car.getId(), 1);
        int[] notifications = {0};
        service.setChangeListener(() -> notifications[0]++);

        clock.advance(Duration.ofMinutes(59));
        service.completeExpired();
        assertFalse(space(student, "A-01").isAvailable());
        assertEquals(0, notifications[0]);

        clock.advance(Duration.ofMinutes(1));
        service.completeExpired();
        assertTrue(space(student, "A-01").isAvailable());
        assertEquals(1, notifications[0]);
        assertEquals(ReservationStatus.COMPLETED, service.listReservations(student).get(0).getStatus());
    }

    @Test
    void vehicleWithActiveReservationCannotBeRemoved() throws ParkingException {
        Vehicle car = service.addVehicle(student, "06ABC123", "Fiat", VehicleType.CAR);
        long reservation = service.reserve(student, id("A-01"), car.getId(), 1).getId();
        assertThrows(ConflictException.class, () -> service.removeVehicle(student, car.getId()));
        assertThrows(NotFoundException.class, () -> service.removeVehicle(staff, car.getId()));
        service.cancel(student, reservation);
        service.removeVehicle(student, car.getId());
        assertTrue(service.listVehicles(student).isEmpty());
    }

    // ------------------------------------------------------------ administration and storage

    @Test
    void onlyAdministratorsCanCloseSpaces() throws ParkingException {
        long spaceId = id("A-01");
        Vehicle car = service.addVehicle(student, "06ABC123", "Fiat", VehicleType.CAR);
        assertThrows(AccessDeniedException.class, () -> service.setSpaceInService(student, spaceId, false));
        assertThrows(AccessDeniedException.class, () -> service.listAllReservations(staff));

        service.setSpaceInService(admin, spaceId, false);
        assertThrows(ConflictException.class, () -> service.reserve(student, spaceId, car.getId(), 1));
        service.setSpaceInService(admin, spaceId, true);
        service.reserve(student, spaceId, car.getId(), 1);
        assertThrows(ConflictException.class, () -> service.setSpaceInService(admin, spaceId, false));
    }

    @Test
    void dataSurvivesARestart() throws ParkingException {
        Vehicle car = service.addVehicle(student, "06ABC123", "Fiat", VehicleType.CAR);
        service.reserve(student, id("A-01"), car.getId(), 3);
        database.close();

        database = new Database(folder.resolve("test.db").toString());
        service = new ParkingService(database, clock);
        assertEquals(32, service.listSpaces(student).size(), "starting data must not be inserted twice");
        assertTrue(space(student, "A-01").isMine());
        assertEquals("06ABC123", service.listVehicles(student).get(0).getPlate());
    }
}
