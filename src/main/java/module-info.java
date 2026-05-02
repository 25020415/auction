module com.auction.auction {
    requires javafx.controls;
    requires javafx.fxml;

    // MainApp (Application)
    exports com.auction.test;

    // Controller (FXML cần reflection)
    opens com.auction.client.ui to javafx.fxml;
}