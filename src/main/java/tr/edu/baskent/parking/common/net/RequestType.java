package tr.edu.baskent.parking.common.net;

/** The operations that a client can ask the server to perform. */
public enum RequestType {
    LOGIN, REGISTER, LOGOUT,
    LIST_SPACES,
    LIST_VEHICLES, ADD_VEHICLE, REMOVE_VEHICLE,
    LIST_MY_RESERVATIONS, RESERVE, CANCEL_RESERVATION,
    LIST_ALL_RESERVATIONS, SET_SPACE_SERVICE
}
