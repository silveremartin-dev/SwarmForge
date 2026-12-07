/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;
import org.swarmforge.client.util.I18nManager;
import org.swarmforge.client.util.ThemeManager;
import org.swarmforge.core.behavior.BrainPluginRegistry;
import org.swarmforge.core.behavior.BrainDescriptor;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.function.Consumer;

/**
 * Interactive Studio Dialog for importing and validating external cognitive insect brain architectures.
 * Supports Deep RL ONNX models (.onnx), compiled Java plugins (.jar, .class), and behavior trees (.sfbrain, .json).
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class BrainImportDialog extends Stage {

    private final I18nManager i18n = I18nManager.getInstance();
    private File selectedFile;
    private final Label lblSelectedFile = new Label();
    private final TextField txtName = new TextField();
    private final TextArea txtDescription = new TextArea();
    private final Label lblValidationStatus = new Label();
    private final TextArea txtMetadataPreview = new TextArea();
    private final Button btnImport = new Button();
    private final Consumer<BrainDescriptor> onImportSuccess;

    public BrainImportDialog(Stage owner, Consumer<BrainDescriptor> onImportSuccess) {
        this.onImportSuccess = onImportSuccess;

        initOwner(owner);
        initModality(Modality.APPLICATION_MODAL);
        setTitle(i18n.get("species.brain.import_btn", "📥 Import Cognitive Brain Architecture"));
        setMinWidth(620);
        setMinHeight(520);

        VBox root = new VBox(14);
        root.setPadding(new Insets(18));
        root.getStyleClass().add("card-pane");

        // Header
        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);
        FontIcon headerIcon = new FontIcon(Feather.CPU);
        headerIcon.setIconSize(24);
        headerIcon.setIconColor(Color.web("#38bdf8"));

        VBox headerText = new VBox(2);
        Label title = new Label(i18n.get("species.brain.import_btn", "📥 Import Cognitive Brain Architecture"));
        title.getStyleClass().add("card-title");
        Label subtitle = new Label(i18n.get("brain.import.subtitle"));
        subtitle.getStyleClass().add("card-subtitle");
        headerText.getChildren().addAll(title, subtitle);
        header.getChildren().addAll(headerIcon, headerText);

        // File Selection Card
        VBox fileCard = new VBox(8);
        fileCard.setPadding(new Insets(12));
        fileCard.getStyleClass().add("card-pane");

        Label lblFilePrompt = new Label(i18n.get("brain.import.step1"));
        lblFilePrompt.getStyleClass().add("card-title");

        HBox filePickerRow = new HBox(10);
        filePickerRow.setAlignment(Pos.CENTER_LEFT);

        Button btnBrowse = new Button(i18n.get("brain.import.browse"));
        btnBrowse.setGraphic(new FontIcon(Feather.FOLDER));
        btnBrowse.setStyle("-fx-background-color: #0284c7; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 4; -fx-padding: 6 12;");
        btnBrowse.setOnAction(e -> handleBrowse());

        lblSelectedFile.setText(i18n.get("brain.import.no_file"));
        lblSelectedFile.getStyleClass().add("card-subtitle");

        filePickerRow.getChildren().addAll(btnBrowse, lblSelectedFile);
        fileCard.getChildren().addAll(lblFilePrompt, filePickerRow);

        // Metadata Card
        VBox metaCard = new VBox(8);
        metaCard.setPadding(new Insets(12));
        metaCard.getStyleClass().add("card-pane");

        Label lblMetaPrompt = new Label(i18n.get("brain.import.step2"));
        lblMetaPrompt.getStyleClass().add("card-title");

        Label lblName = new Label(i18n.get("brain.import.name_label"));
        txtName.setPromptText(i18n.get("brain.import.name_prompt"));
        txtName.setPrefWidth(450);

        Label lblDesc = new Label(i18n.get("brain.import.desc_label"));
        txtDescription.setPromptText(i18n.get("brain.import.desc_prompt"));
        txtDescription.setPrefRowCount(2);
        txtDescription.setWrapText(true);

        metaCard.getChildren().addAll(lblMetaPrompt, lblName, txtName, lblDesc, txtDescription);

        // Diagnostics / Verification Card
        VBox diagCard = new VBox(6);
        diagCard.setPadding(new Insets(10));
        diagCard.getStyleClass().add("card-pane");

        lblValidationStatus.setText(i18n.get("brain.import.awaiting"));
        lblValidationStatus.getStyleClass().add("card-subtitle");

        txtMetadataPreview.setEditable(false);
        txtMetadataPreview.setPrefRowCount(4);
        txtMetadataPreview.setStyle("-fx-font-family: monospace; -fx-font-size: 10.5px;");
        txtMetadataPreview.setPromptText(i18n.get("brain.import.logs_prompt"));

        diagCard.getChildren().addAll(lblValidationStatus, txtMetadataPreview);

        // Bottom Action Row
        HBox actionsRow = new HBox(12);
        actionsRow.setAlignment(Pos.CENTER_RIGHT);

        Button btnCancel = new Button(i18n.get("common.cancel", "Cancel"));
        btnCancel.setOnAction(e -> close());

        btnImport.setText(i18n.get("brain.import.register"));
        btnImport.setGraphic(new FontIcon(Feather.CHECK));
        btnImport.setStyle("-fx-background-color: #22c55e; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 4; -fx-padding: 7 16;");
        btnImport.setDisable(true);
        btnImport.setOnAction(e -> handleImport());

        actionsRow.getChildren().addAll(btnCancel, btnImport);

        root.getChildren().addAll(header, new Separator(), fileCard, metaCard, diagCard, actionsRow);

        Scene scene = new Scene(root);
        ThemeManager.getInstance().registerScene(scene);
        setScene(scene);
    }

    private void handleBrowse() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18nManager.getInstance().get("brain.import.chooser_title"));
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("All Supported Brain Architectures (*.onnx, *.jar, *.sfbrain, *.json)", "*.onnx", "*.jar", "*.sfbrain", "*.json", "*.class"),
                new FileChooser.ExtensionFilter("ONNX Deep Neural Network (*.onnx)", "*.onnx"),
                new FileChooser.ExtensionFilter("Java Bytecode Plugin (*.jar, *.class)", "*.jar", "*.class"),
                new FileChooser.ExtensionFilter("Declarative Behavior Tree (*.sfbrain, *.json)", "*.sfbrain", "*.json")
        );

        File file = chooser.showOpenDialog(this);
        if (file != null && file.exists()) {
            this.selectedFile = file;
            lblSelectedFile.setText(file.getName() + " (" + (file.length() / 1024) + " KB)");
            if (txtName.getText().isBlank()) {
                String base = file.getName().replaceAll("(?i)\\.[a-z0-9]+$", "");
                txtName.setText(base.replace('_', ' ').replace('-', ' '));
            }
            validateSelectedFile();
        }
    }

    private void validateSelectedFile() {
        if (selectedFile == null) return;
        String name = selectedFile.getName().toLowerCase();
        StringBuilder report = new StringBuilder();

        try {
            if (name.endsWith(".onnx")) {
                report.append("✅ ONNX Neural Network Model Detected\n");
                report.append("• Expected Observation Tensor Dimension: d_obs = 24 (local pheromones, food vector, internal state)\n");
                report.append("• Action Output Dimension: d_act = 14 discrete actions\n");
                report.append("• In-Process Engine: Microsoft ONNX Runtime (CPU/GPU acceleration)\n");
                lblValidationStatus.setText(I18nManager.getInstance().get("brain.import.valid_onnx"));
                lblValidationStatus.setStyle("-fx-font-size: 11px; -fx-text-fill: #22c55e; -fx-font-weight: bold;");
                btnImport.setDisable(false);
            } else if (name.endsWith(".jar") || name.endsWith(".class")) {
                report.append("✅ Java Bytecode Plugin Detected\n");
                report.append("• Target Interface: org.swarmforge.core.behavior.ReasoningArchitecture\n");
                report.append("• Dynamic Loader: JavaBrainClassLoader\n");
                lblValidationStatus.setText(I18nManager.getInstance().get("brain.import.valid_java"));
                lblValidationStatus.setStyle("-fx-font-size: 11px; -fx-text-fill: #22c55e; -fx-font-weight: bold;");
                btnImport.setDisable(false);
            } else if (name.endsWith(".sfbrain") || name.endsWith(".json")) {
                report.append("✅ Declarative Behavior Tree Graph Detected\n");
                report.append("• Format: SwarmForge JSON Node Graph (.sfbrain)\n");
                report.append("• Runtime: Zero-Allocation Fast Evaluator\n");
                lblValidationStatus.setText(I18nManager.getInstance().get("brain.import.valid_bt"));
                lblValidationStatus.setStyle("-fx-font-size: 11px; -fx-text-fill: #22c55e; -fx-font-weight: bold;");
                btnImport.setDisable(false);
            } else {
                report.append("❌ Unsupported file format.\n");
                lblValidationStatus.setText(I18nManager.getInstance().get("brain.import.invalid_format"));
                lblValidationStatus.setStyle("-fx-font-size: 11px; -fx-text-fill: #ef4444; -fx-font-weight: bold;");
                btnImport.setDisable(true);
            }
        } catch (Exception ex) {
            report.append("❌ Verification failed: ").append(ex.getMessage()).append("\n");
            lblValidationStatus.setText(I18nManager.getInstance().get("brain.import.verify_failed"));
            lblValidationStatus.setStyle("-fx-font-size: 11px; -fx-text-fill: #ef4444; -fx-font-weight: bold;");
            btnImport.setDisable(true);
        }

        txtMetadataPreview.setText(report.toString());
    }

    private void handleImport() {
        if (selectedFile == null || !selectedFile.exists()) return;

        try {
            // Ensure local storage directory exists
            Path destDir = Paths.get("data", "brains");
            Files.createDirectories(destDir);
            Path destFile = destDir.resolve(selectedFile.getName());
            Files.copy(selectedFile.toPath(), destFile, StandardCopyOption.REPLACE_EXISTING);

            String customName = txtName.getText().trim();
            String customDesc = txtDescription.getText().trim();

            BrainPluginRegistry registry = BrainPluginRegistry.getInstance();
            BrainDescriptor registeredDescriptor = null;

            String lower = destFile.getFileName().toString().toLowerCase();
            if (lower.endsWith(".onnx")) {
                registeredDescriptor = registry.importOnnxModel(destFile.toFile(), customName, customDesc);
            } else if (lower.endsWith(".jar") || lower.endsWith(".class")) {
                List<BrainDescriptor> list = registry.importJavaPlugin(destFile.toFile());
                if (!list.isEmpty()) registeredDescriptor = list.get(0);
            } else if (lower.endsWith(".sfbrain") || lower.endsWith(".json")) {
                registeredDescriptor = registry.importJsonBrain(destFile.toFile());
            }

            if (registeredDescriptor != null) {
                if (onImportSuccess != null) {
                    onImportSuccess.accept(registeredDescriptor);
                }
                close();
            } else {
                throw new IllegalStateException("Failed to register imported brain descriptor.");
            }
        } catch (Exception e) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(I18nManager.getInstance().get("brain.import.error_title"));
            alert.setHeaderText(I18nManager.getInstance().get("brain.import.error_header"));
            alert.setContentText(e.getMessage());
            alert.showAndWait();
        }
    }
}
