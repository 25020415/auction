module com.auction.auction {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;

    opens com.auction.test to javafx.graphics, javafx.fxml;
    // Controller (FXML cần reflection)
    opens com.auction.client.ui to javafx.fxml;
    opens com.auction.client to javafx.fxml;
}