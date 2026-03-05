module com.lycat.studysystem {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.lycat.studysystem to javafx.fxml;
    exports com.lycat.studysystem;
}