package com.auction.client.ui;

import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.stage.Stage;

public class Notify {
    public static void show(AlertType type, String title, String header, String content, Stage myStage) {
        Platform.runLater(() -> {
            Alert alert = new Alert(type);
            alert.setTitle(title);
            alert.setHeaderText(header); // Header sẽ hiển thị nếu khác null
            alert.setContentText(content);
            alert.getDialogPane().setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            alert.getDialogPane().setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            if (myStage != null) {
                myStage.toFront();
                myStage.requestFocus();
                alert.initOwner(myStage);
            }
            alert.show();
        });
    }
}

