package md.lab.currency;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import md.lab.currency.ui.ConverterController;

import java.util.Objects;

/**
 * JavaFX application entry point for the BNM Currency Converter.
 */
public class ConverterApplication extends Application {

    private ConverterController controller;

    @Override
    public void start(Stage primaryStage) {
        controller = new ConverterController();
        Scene scene = new Scene(controller.createView(), 640, 540);

        String stylesheet = Objects.requireNonNull(
                getClass().getResource("/md/lab/currency/styles.css"),
                "Stylesheet /md/lab/currency/styles.css not found"
        ).toExternalForm();
        scene.getStylesheets().add(stylesheet);

        primaryStage.setTitle("Конвертер валют BNM");
        primaryStage.setMinWidth(520);
        primaryStage.setMinHeight(480);
        primaryStage.setScene(scene);
        primaryStage.show();

        controller.loadInitialRates();
    }

    @Override
    public void stop() {
        if (controller != null) {
            controller.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
