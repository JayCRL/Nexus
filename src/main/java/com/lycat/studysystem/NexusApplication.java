package com.lycat.studysystem;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class NexusApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(NexusApplication.class.getResource("MainLayout.fxml"));
        Scene scene = new Scene(fxmlLoader.load(), 1200, 800); // Set a reasonable initial size
        scene.getStylesheets().add(NexusApplication.class.getResource("/css/dark-academic.css").toExternalForm()); // Add CSS
        stage.setTitle("Nexus - Personal Knowledge Management System");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch();
    }
}