package tr.edu.baskent.parking.client.screen;

import javafx.scene.Parent;

/** One page of the user interface. MainScreen handles all pages through this interface. */
public interface Screen {

    String getTitle();

    Parent getRoot();

    /** Reloads the page's data from the server. Screens without data need not override it. */
    default void refresh() {
    }
}
