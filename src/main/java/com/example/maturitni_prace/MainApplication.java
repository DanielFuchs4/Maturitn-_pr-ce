package com.example.maturitni_prace;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;

public class MainApplication extends Application {

    private static Scene scene;

    @Override
    public void start(Stage stage) {
        scene = new Scene(load("menu.fxml"), 1280, 800);
        stage.setTitle("Počítadlo skóre");
        stage.setMinWidth(1000);
        stage.setMinHeight(700);
        stage.setMaximized(true);
        stage.setScene(scene);
        stage.show();
    }

    public static void show(String fxml) {
        try {
            scene.setRoot(load(fxml));
        } catch (Throwable e) {
            // místo "tichého nic" ukáže důvod, proč se obrazovka nenačetla
            e.printStackTrace();
            showLoadError(fxml, e);
        }
    }

    public static void showMenu() {
        show("menu.fxml");
    }

    private static Parent load(String fxml) {
        try {
            return FXMLLoader.load(MainApplication.class.getResource(fxml));
        } catch (IOException e) {
            throw new UncheckedIOException("Nelze načíst " + fxml, e);
        }
    }

    /** Okno s celým řetězcem příčin chyby (ke zkopírování). */
    private static void showLoadError(String fxml, Throwable error) {
        StringBuilder text = new StringBuilder();
        Throwable t = error;
        int depth = 0;
        while (t != null && depth < 10) {
            text.append(depth == 0 ? "" : "\nCaused by: ")
                    .append(t.getClass().getName()).append(": ").append(t.getMessage());
            StackTraceElement[] st = t.getStackTrace();
            if (st.length > 0) {
                text.append("\n    at ").append(st[0]);
            }
            t = t.getCause();
            depth++;
        }

        TextArea area = new TextArea(text.toString());
        area.setEditable(false);
        area.setWrapText(true);
        area.setPrefSize(760, 280);

        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Chyba");
        alert.setHeaderText("Nelze načíst " + fxml);
        alert.getDialogPane().setContent(area);
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
