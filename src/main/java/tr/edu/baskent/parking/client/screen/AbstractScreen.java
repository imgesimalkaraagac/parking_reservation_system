package tr.edu.baskent.parking.client.screen;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Function;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import tr.edu.baskent.parking.client.ParkingClientApp;

/** Things that all screens share: the page layout, background calls and small UI helpers. */
abstract class AbstractScreen implements Screen {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    protected final ParkingClientApp app;
    private final String title;
    private final VBox root = new VBox(16);

    protected AbstractScreen(ParkingClientApp app, String title) {
        this.app = app;
        this.title = title;
        root.getStyleClass().add("page");
        Label heading = new Label(title);
        heading.getStyleClass().add("page-title");
        root.getChildren().add(heading);
    }

    @Override
    public String getTitle() {
        return title;
    }

    @Override
    public VBox getRoot() {
        return root;
    }

    /** Runs a server call in the background; a failure is shown in a dialog. */
    protected <T> void load(Callable<T> work, Consumer<T> onSuccess) {
        app.runInBackground(work, onSuccess, app::showError);
    }

    protected static String dateTime(Instant instant) {
        return DATE_TIME.format(instant);
    }

    protected static String time(Instant instant) {
        return TIME.format(instant);
    }

    /** "OUT_OF_SERVICE" becomes "Out of service". */
    protected static String label(Enum<?> value) {
        String text = value.name().replace('_', ' ');
        return text.charAt(0) + text.substring(1).toLowerCase(Locale.ROOT);
    }

    protected static <T> void addColumn(TableView<T> table, String heading, Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(heading);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        table.getColumns().add(column);
    }

    protected static <T> TableView<T> newTable(String emptyText) {
        TableView<T> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label(emptyText));
        return table;
    }
}
