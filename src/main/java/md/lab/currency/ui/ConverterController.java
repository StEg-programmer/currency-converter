package md.lab.currency.ui;

import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import md.lab.currency.model.ConversionResult;
import md.lab.currency.model.ExchangeRate;
import md.lab.currency.model.RateLoadResult;
import md.lab.currency.model.RateLoadState;
import md.lab.currency.model.RateSnapshot;
import md.lab.currency.service.ConversionService;
import md.lab.currency.service.ExchangeRateService;
import md.lab.currency.validation.AmountValidator;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Builds and manages the single-window JavaFX UI for currency conversion.
 */
public class ConverterController {

    private static final DateTimeFormatter DISPLAY_DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ExchangeRateService rateService;
    private final ConversionService conversionService;
    private final AmountValidator amountValidator;
    private final ExecutorService backgroundExecutor;

    private final TextField amountField = new TextField();
    private final Label validationLabel = new Label();
    private final ComboBox<ExchangeRate> fromCombo = new ComboBox<>();
    private final ComboBox<ExchangeRate> toCombo = new ComboBox<>();
    private final Button swapButton = new Button("⇄");
    private final Button convertButton = new Button("Конвертировать");
    private final Button refreshButton = new Button("Обновить курсы");
    private final Button acceptCacheButton = new Button("Использовать сохранённый курс");

    private final Label resultValueLabel = new Label("—");
    private final Label resultDetailsLabel = new Label("Введите сумму и выберите валюты для расчёта.");
    private final Label rateDateValueLabel = new Label("—");
    private final Label sourceValueLabel = new Label("—");

    private final VBox statusBox = new VBox();
    private final ProgressIndicator loadingIndicator = new ProgressIndicator();
    private final Label statusLabel = new Label("Подготовка к загрузке курсов...");

    private RateSnapshot activeSnapshot;
    private RateSnapshot offeredCacheSnapshot;
    private boolean acceptedCacheMode;
    private boolean loading;
    private boolean updatingSelectors;

    public ConverterController() {
        this(new ExchangeRateService(), new ConversionService(), new AmountValidator());
    }

    public ConverterController(
            ExchangeRateService rateService,
            ConversionService conversionService,
            AmountValidator amountValidator
    ) {
        this.rateService = Objects.requireNonNull(rateService, "rateService must not be null");
        this.conversionService = Objects.requireNonNull(conversionService, "conversionService must not be null");
        this.amountValidator = Objects.requireNonNull(amountValidator, "amountValidator must not be null");
        this.backgroundExecutor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "bnm-rate-loader");
            thread.setDaemon(true);
            return thread;
        });
    }

    public Parent createView() {
        VBox root = new VBox();
        root.getStyleClass().add("app-container");

        VBox header = buildHeader();
        VBox converterCard = buildConverterCard();
        VBox statusPanel = buildStatusPanel();

        root.getChildren().addAll(header, converterCard, statusPanel);
        wireEvents();
        updateUiState();
        return root;
    }

    public void loadInitialRates() {
        refreshRatesAsync();
    }

    public void shutdown() {
        backgroundExecutor.shutdownNow();
    }

    private VBox buildHeader() {
        Label title = new Label("Конвертер валют BNM");
        title.getStyleClass().add("app-title");

        Label subtitle = new Label("Официальные обменные курсы Национального банка Молдовы");
        subtitle.getStyleClass().add("app-subtitle");

        VBox header = new VBox(title, subtitle);
        header.getStyleClass().add("header-box");
        return header;
    }

    private VBox buildConverterCard() {
        Label amountLabel = new Label("Сумма");
        amountLabel.getStyleClass().add("field-label");

        amountField.setPromptText("Например: 100 или 100.50");
        amountField.getStyleClass().add("amount-field");

        validationLabel.getStyleClass().add("validation-label");
        validationLabel.setVisible(false);
        validationLabel.setManaged(false);

        VBox amountSection = new VBox(6, amountLabel, amountField, validationLabel);

        Label fromLabel = new Label("Из валюты");
        fromLabel.getStyleClass().add("field-label");
        configureCurrencyCombo(fromCombo);
        VBox fromBox = new VBox(6, fromLabel, fromCombo);
        HBox.setHgrow(fromBox, Priority.ALWAYS);

        Label spacerLabel = new Label(" ");
        spacerLabel.getStyleClass().add("field-label");
        swapButton.setTooltip(new javafx.scene.control.Tooltip("Поменять валюты местами"));
        swapButton.getStyleClass().add("swap-button");
        VBox swapBox = new VBox(6, spacerLabel, swapButton);
        swapBox.setAlignment(Pos.BOTTOM_CENTER);

        Label toLabel = new Label("В валюту");
        toLabel.getStyleClass().add("field-label");
        configureCurrencyCombo(toCombo);
        VBox toBox = new VBox(6, toLabel, toCombo);
        HBox.setHgrow(toBox, Priority.ALWAYS);

        HBox currencyRow = new HBox(10, fromBox, swapBox, toBox);
        currencyRow.setAlignment(Pos.BOTTOM_LEFT);

        convertButton.getStyleClass().add("primary-button");
        convertButton.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(convertButton, Priority.ALWAYS);

        refreshButton.getStyleClass().add("secondary-button");

        HBox actionRow = new HBox(10, convertButton, refreshButton);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        VBox resultCard = buildResultCard();

        VBox card = new VBox(amountSection, currencyRow, actionRow, resultCard);
        card.getStyleClass().add("card");
        return card;
    }

    private VBox buildResultCard() {
        Label caption = new Label("Результат конвертации");
        caption.getStyleClass().add("result-caption");

        resultValueLabel.getStyleClass().add("result-value");
        resultDetailsLabel.getStyleClass().add("result-details");
        resultDetailsLabel.setWrapText(true);

        GridPane metaGrid = new GridPane();
        metaGrid.setHgap(16);
        metaGrid.setVgap(4);
        metaGrid.getStyleClass().add("meta-grid");

        ColumnConstraints col1 = new ColumnConstraints();
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setHgrow(Priority.ALWAYS);
        metaGrid.getColumnConstraints().addAll(col1, col2);

        Label dateKey = new Label("Дата курса:");
        dateKey.getStyleClass().add("meta-key");
        rateDateValueLabel.getStyleClass().add("meta-value");

        Label sourceKey = new Label("Источник:");
        sourceKey.getStyleClass().add("meta-key");
        sourceValueLabel.getStyleClass().add("meta-value");

        metaGrid.add(dateKey, 0, 0);
        metaGrid.add(rateDateValueLabel, 1, 0);
        metaGrid.add(sourceKey, 0, 1);
        metaGrid.add(sourceValueLabel, 1, 1);

        VBox resultCard = new VBox(caption, resultValueLabel, resultDetailsLabel, metaGrid);
        resultCard.getStyleClass().add("result-card");
        return resultCard;
    }

    private VBox buildStatusPanel() {
        loadingIndicator.setPrefSize(18, 18);
        loadingIndicator.setMaxSize(18, 18);
        loadingIndicator.setVisible(false);
        loadingIndicator.setManaged(false);

        statusLabel.getStyleClass().add("status-text");
        HBox.setHgrow(statusLabel, Priority.ALWAYS);

        HBox statusHeader = new HBox(10, loadingIndicator, statusLabel);
        statusHeader.setAlignment(Pos.CENTER_LEFT);

        acceptCacheButton.getStyleClass().add("cache-button");
        acceptCacheButton.setVisible(false);
        acceptCacheButton.setManaged(false);

        statusBox.getChildren().addAll(statusHeader, acceptCacheButton);
        statusBox.getStyleClass().addAll("status-box", "status-box-info");
        VBox.setMargin(acceptCacheButton, new Insets(2, 0, 0, 0));
        return statusBox;
    }

    private void configureCurrencyCombo(ComboBox<ExchangeRate> combo) {
        combo.getStyleClass().add("currency-combo");
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.setMinWidth(180);
        combo.setPrefWidth(Region.USE_COMPUTED_SIZE);

        combo.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(ExchangeRate item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.displayLabel());
            }
        });
        combo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(ExchangeRate item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.displayLabel());
            }
        });
        combo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ExchangeRate rate) {
                return rate == null ? "" : rate.displayLabel();
            }

            @Override
            public ExchangeRate fromString(String string) {
                return null;
            }
        });
    }

    private void wireEvents() {
        amountField.textProperty().addListener((obs, oldVal, newVal) -> {
            clearStaleResult();
            updateUiState();
        });

        amountField.setOnAction(event -> {
            if (!convertButton.isDisabled()) {
                performConversion();
            }
        });

        fromCombo.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!updatingSelectors) {
                clearStaleResult();
                updateUiState();
            }
        });

        toCombo.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!updatingSelectors) {
                clearStaleResult();
                updateUiState();
            }
        });

        swapButton.setOnAction(event -> swapCurrencies());
        convertButton.setOnAction(event -> performConversion());
        refreshButton.setOnAction(event -> refreshRatesAsync());
        acceptCacheButton.setOnAction(event -> acceptOfferedCache());
    }

    private void refreshRatesAsync() {
        if (loading) {
            return;
        }
        loading = true;
        offeredCacheSnapshot = null;
        clearStaleResult();
        setStatusStyle("status-box-info");
        statusLabel.setText("Загрузка официальных курсов BNM...");
        updateUiState();

        Task<RateLoadResult> task = new Task<>() {
            @Override
            protected RateLoadResult call() {
                return rateService.loadLatestRates();
            }
        };

        task.setOnSucceeded(event -> {
            loading = false;
            applyRateLoadResult(task.getValue());
        });

        task.setOnFailed(event -> {
            loading = false;
            Throwable error = task.getException();
            String msg = error != null && error.getMessage() != null
                    ? error.getMessage()
                    : "Непредвиденная ошибка при загрузке курсов.";
            activeSnapshot = null;
            offeredCacheSnapshot = null;
            acceptedCacheMode = false;
            clearCurrencySelectors();
            setStatusStyle("status-box-error");
            statusLabel.setText(msg);
            updateMetaLabels();
            updateUiState();
        });

        backgroundExecutor.submit(task);
    }

    private void applyRateLoadResult(RateLoadResult result) {
        clearStaleResult();
        switch (result.state()) {
            case ONLINE -> {
                activeSnapshot = result.snapshot().orElseThrow();
                offeredCacheSnapshot = null;
                acceptedCacheMode = false;
                populateCurrencySelectors(activeSnapshot);
                setStatusStyle("status-box-success");
                statusLabel.setText(result.message());
            }
            case EARLIER_DATE -> {
                activeSnapshot = result.snapshot().orElseThrow();
                offeredCacheSnapshot = null;
                acceptedCacheMode = false;
                populateCurrencySelectors(activeSnapshot);
                setStatusStyle("status-box-warning");
                statusLabel.setText(result.message());
            }
            case CACHE_OFFERED -> {
                activeSnapshot = null;
                offeredCacheSnapshot = result.snapshot().orElseThrow();
                acceptedCacheMode = false;
                clearCurrencySelectors();
                setStatusStyle("status-box-warning");
                statusLabel.setText(result.message());
            }
            case UNAVAILABLE -> {
                activeSnapshot = null;
                offeredCacheSnapshot = null;
                acceptedCacheMode = false;
                clearCurrencySelectors();
                setStatusStyle("status-box-error");
                statusLabel.setText(result.message());
            }
        }
        updateMetaLabels();
        updateUiState();
    }

    private void acceptOfferedCache() {
        if (offeredCacheSnapshot == null || loading) {
            return;
        }
        activeSnapshot = offeredCacheSnapshot;
        offeredCacheSnapshot = null;
        acceptedCacheMode = true;
        populateCurrencySelectors(activeSnapshot);
        clearStaleResult();
        setStatusStyle("status-box-warning");
        statusLabel.setText("Используется сохранённый оффлайн-кэш курсов "
                + activeSnapshot.source() + " от "
                + DISPLAY_DATE_FORMAT.format(activeSnapshot.effectiveDate()) + ".");
        updateMetaLabels();
        updateUiState();
    }

    private void populateCurrencySelectors(RateSnapshot snapshot) {
        String prevFrom = fromCombo.getValue() != null ? fromCombo.getValue().code() : null;
        String prevTo = toCombo.getValue() != null ? toCombo.getValue().code() : null;

        List<ExchangeRate> sorted = snapshot.sortedRates();
        updatingSelectors = true;
        try {
            fromCombo.setItems(FXCollections.observableArrayList(sorted));
            toCombo.setItems(FXCollections.observableArrayList(sorted));

            ExchangeRate selectedFrom = findByCode(sorted, prevFrom);
            if (selectedFrom == null) {
                selectedFrom = findByCode(sorted, "EUR");
            }
            if (selectedFrom == null) {
                selectedFrom = sorted.stream()
                        .filter(r -> !"MDL".equals(r.code()))
                        .findFirst()
                        .orElse(sorted.getFirst());
            }

            ExchangeRate selectedTo = findByCode(sorted, prevTo);
            if (selectedTo == null) {
                selectedTo = findByCode(sorted, "MDL");
            }
            if (selectedTo == null) {
                selectedTo = sorted.getFirst();
            }

            fromCombo.setValue(selectedFrom);
            toCombo.setValue(selectedTo);
        } finally {
            updatingSelectors = false;
        }
    }

    private void clearCurrencySelectors() {
        updatingSelectors = true;
        try {
            fromCombo.getItems().clear();
            toCombo.getItems().clear();
            fromCombo.setValue(null);
            toCombo.setValue(null);
        } finally {
            updatingSelectors = false;
        }
    }

    private ExchangeRate findByCode(List<ExchangeRate> rates, String code) {
        if (code == null) {
            return null;
        }
        return rates.stream()
                .filter(rate -> code.equals(rate.code()))
                .findFirst()
                .orElse(null);
    }

    private void swapCurrencies() {
        ExchangeRate from = fromCombo.getValue();
        ExchangeRate to = toCombo.getValue();
        if (from == null || to == null) {
            return;
        }
        updatingSelectors = true;
        try {
            fromCombo.setValue(to);
            toCombo.setValue(from);
        } finally {
            updatingSelectors = false;
        }
        clearStaleResult();
        updateUiState();
    }

    private void performConversion() {
        if (activeSnapshot == null || fromCombo.getValue() == null || toCombo.getValue() == null) {
            return;
        }

        AmountValidator.ValidationResult validation = amountValidator.validate(amountField.getText());
        if (!validation.valid()) {
            updateUiState();
            return;
        }

        try {
            ConversionResult conversion = conversionService.convert(
                    validation.amount(),
                    fromCombo.getValue().code(),
                    toCombo.getValue().code(),
                    activeSnapshot
            );

            resultValueLabel.setText(conversion.result().toPlainString() + " " + conversion.toCode());
            resultDetailsLabel.setText(
                    conversion.amount().toPlainString() + " " + conversion.fromCode()
                            + " = " + conversion.result().toPlainString() + " " + conversion.toCode()
                            + " (курс на " + DISPLAY_DATE_FORMAT.format(conversion.effectiveDate())
                            + ", источник: " + formatSourceDisplay(conversion.source()) + ")"
            );
            updateMetaLabels();
        } catch (IllegalArgumentException e) {
            resultValueLabel.setText("—");
            resultDetailsLabel.setText(e.getMessage());
        }
    }

    private void clearStaleResult() {
        resultValueLabel.setText("—");
        if (activeSnapshot == null) {
            resultDetailsLabel.setText("Курсы не активны. Загрузите актуальные курсы или примите сохранённый кэш.");
        } else {
            resultDetailsLabel.setText("Нажмите «Конвертировать» для расчёта.");
        }
    }

    private void updateMetaLabels() {
        if (activeSnapshot == null) {
            rateDateValueLabel.setText("—");
            sourceValueLabel.setText("—");
        } else {
            rateDateValueLabel.setText(DISPLAY_DATE_FORMAT.format(activeSnapshot.effectiveDate()));
            sourceValueLabel.setText(formatSourceDisplay(activeSnapshot.source()));
        }
    }

    private String formatSourceDisplay(String source) {
        return acceptedCacheMode ? source + " (сохранённый кэш)" : source;
    }

    private void updateUiState() {
        String rawAmount = amountField.getText();
        AmountValidator.ValidationResult validation = amountValidator.validate(rawAmount);

        boolean showValidationError = rawAmount != null && !rawAmount.isEmpty() && !validation.valid();
        validationLabel.setVisible(showValidationError);
        validationLabel.setManaged(showValidationError);
        validationLabel.setText(showValidationError ? validation.errorMessage() : "");

        if (showValidationError) {
            if (!amountField.getStyleClass().contains("amount-field-error")) {
                amountField.getStyleClass().add("amount-field-error");
            }
        } else {
            amountField.getStyleClass().remove("amount-field-error");
        }

        loadingIndicator.setVisible(loading);
        loadingIndicator.setManaged(loading);

        boolean hasActiveRates = activeSnapshot != null;
        boolean hasSelections = fromCombo.getValue() != null && toCombo.getValue() != null;

        fromCombo.setDisable(loading || !hasActiveRates);
        toCombo.setDisable(loading || !hasActiveRates);
        swapButton.setDisable(loading || !hasActiveRates || !hasSelections);
        refreshButton.setDisable(loading);
        convertButton.setDisable(loading || !hasActiveRates || !hasSelections || !validation.valid());

        boolean showAcceptCache = !loading && offeredCacheSnapshot != null;
        acceptCacheButton.setVisible(showAcceptCache);
        acceptCacheButton.setManaged(showAcceptCache);
    }

    private void setStatusStyle(String styleClass) {
        statusBox.getStyleClass().removeAll(
                "status-box-info",
                "status-box-success",
                "status-box-warning",
                "status-box-error");
        statusBox.getStyleClass().add(styleClass);
    }
}
