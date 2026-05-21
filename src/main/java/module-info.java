module com.auction.auction {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires mysql.connector.j;
    requires javafx.graphics;

    opens com.auction.client.ui to javafx.fxml, javafx.graphics;
    opens com.auction.common.models to javafx.base;
    opens com.auction.test to javafx.graphics, javafx.fxml;
    // Controller (FXML cần reflection)
    opens com.auction to javafx.fxml;
    opens com.auction.client to javafx.graphics, javafx.fxml;

    exports com.auction.client.ui;
    exports com.auction.client.network;
    exports com.auction.common.models;
}
