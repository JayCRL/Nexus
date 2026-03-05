module com.lycat.studysystem {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.web;
    requires javafx.swing;
    requires java.desktop;
    requires jdk.jsobject;

    // Jackson dependencies
    requires com.fasterxml.jackson.databind;
    requires com.fasterxml.jackson.datatype.jsr310;

    // Ikonli dependencies
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.ikonli.fontawesome5;

    // Commonmark dependency
    requires org.commonmark;

    opens com.lycat.studysystem to javafx.fxml, javafx.web;
    opens com.lycat.studysystem.model to com.fasterxml.jackson.databind, javafx.base; // Open model for Jackson and JavaFX
    exports com.lycat.studysystem;
    exports com.lycat.studysystem.model; // Export model package
    exports com.lycat.studysystem.service; // Export service package
}