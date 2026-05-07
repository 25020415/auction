module com.auction.auction {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires javafx.graphics;

    opens com.auction.client.ui to javafx.fxml, javafx.graphics;
    opens com.auction.common.models to javafx.base;

    exports com.auction.client.ui;
    exports com.auction.client.network;
    exports com.auction.common.models;
}
