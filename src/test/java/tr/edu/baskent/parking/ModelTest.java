package tr.edu.baskent.parking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import tr.edu.baskent.parking.common.exception.ValidationException;
import tr.edu.baskent.parking.common.model.ParkingReservation;
import tr.edu.baskent.parking.common.model.ReservationStatus;
import tr.edu.baskent.parking.common.model.Role;
import tr.edu.baskent.parking.common.model.SpaceType;
import tr.edu.baskent.parking.common.model.User;
import tr.edu.baskent.parking.common.model.Vehicle;
import tr.edu.baskent.parking.common.model.VehicleType;
import tr.edu.baskent.parking.common.util.Validator;
import tr.edu.baskent.parking.server.security.PasswordHasher;

class ModelTest {

    @Test
    void eachVehicleTypeFitsOnlyItsOwnSpaceType() {
        Vehicle car = Vehicle.create(1, 1, "06ABC123", "Fiat", VehicleType.CAR);
        Vehicle motorcycle = Vehicle.create(2, 1, "06MT456", "Honda", VehicleType.MOTORCYCLE);
        assertTrue(car.canParkIn(SpaceType.CAR));
        assertFalse(car.canParkIn(SpaceType.MOTORCYCLE));
        assertTrue(motorcycle.canParkIn(SpaceType.MOTORCYCLE));
        assertFalse(motorcycle.canParkIn(SpaceType.CAR));
    }

    @Test
    void limitsDependOnTheKindOfUser() {
        User student = User.create(1, "s", "S", Role.STUDENT);
        User staff = User.create(2, "t", "T", Role.STAFF);
        User admin = User.create(3, "a", "A", Role.ADMIN);
        assertEquals(1, student.getMaxActiveReservations());
        assertEquals(2, staff.getMaxActiveReservations());
        assertFalse(staff.canManageParking());
        assertTrue(admin.canManageParking());
    }

    @Test
    void reservationMustEndAfterItStarts() {
        Instant now = Instant.now();
        assertThrows(IllegalArgumentException.class, () -> new ParkingReservation(
                1, 1, "A-01", 1, "s", "06ABC123", now, now, ReservationStatus.ACTIVE));
    }

    @Test
    void plateIsNormalisedEvenOnATurkishComputer() throws ValidationException {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            assertEquals("06ISI123", Validator.plate(" 06 isi 123 "));
        } finally {
            Locale.setDefault(original);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "ABC", "00ABC123", "82ABC123", "06ABCD12", "06ABC1", "06 ABC 123; DROP"})
    void invalidPlatesAreRejected(String plate) {
        assertThrows(ValidationException.class, () -> Validator.plate(plate));
    }

    @Test
    void passwordHashIsSaltedAndVerifiable() {
        String first = PasswordHasher.hash("secret1");
        String second = PasswordHasher.hash("secret1");
        assertFalse(first.equals(second), "the same password must not give the same hash");
        assertTrue(PasswordHasher.matches("secret1", first));
        assertFalse(PasswordHasher.matches("secret2", first));
    }
}
