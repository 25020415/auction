module com.auction.auction {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires javafx.graphics;

    opens com.auction.client.ui to javafx.fxml, javafx.graphics;

    exports com.auction.client.ui;
    exports com.auction.client.network;
}