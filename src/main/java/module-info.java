module com.auction.auction {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.auction.auction to javafx.fxml;
    exports com.auction.auction;
}