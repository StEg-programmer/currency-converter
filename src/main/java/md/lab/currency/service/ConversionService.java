package md.lab.currency.service;

import md.lab.currency.model.ConversionResult;
import md.lab.currency.model.ExchangeRate;
import md.lab.currency.model.RateSnapshot;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Performs monetary conversions using BigDecimal arithmetic and nominal normalization.
 */
public class ConversionService {

    /**
     * Converts a positive amount from one currency to another using the given snapshot.
     */
    public ConversionResult convert(
            BigDecimal amount,
            String fromCode,
            String toCode,
            RateSnapshot snapshot
    ) {
        Objects.requireNonNull(amount, "Amount must not be null");
        Objects.requireNonNull(fromCode, "Source currency code must not be null");
        Objects.requireNonNull(toCode, "Target currency code must not be null");
        Objects.requireNonNull(snapshot, "Rate snapshot must not be null");

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Сумма должна быть больше нуля.");
        }

        String normalizedFrom = fromCode.trim();
        String normalizedTo = toCode.trim();

        ExchangeRate fromRate = snapshot.rates().get(normalizedFrom);
        if (fromRate == null) {
            throw new IllegalArgumentException("Неизвестная исходная валюта: " + normalizedFrom);
        }

        ExchangeRate toRate = snapshot.rates().get(normalizedTo);
        if (toRate == null) {
            throw new IllegalArgumentException("Неизвестная целевая валюта: " + normalizedTo);
        }

        BigDecimal sourceNormalized = fromRate.normalizedRate();
        BigDecimal targetNormalized = toRate.normalizedRate();
        if (sourceNormalized.compareTo(BigDecimal.ZERO) <= 0
                || targetNormalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Курс валюты должен быть положительным.");
        }

        BigDecimal resultAmount;
        if (normalizedFrom.equals(normalizedTo)) {
            resultAmount = amount.setScale(2, RoundingMode.HALF_UP);
        } else {
            BigDecimal inMdl = amount.multiply(sourceNormalized, MathContext.DECIMAL128);
            BigDecimal rawConverted = inMdl.divide(targetNormalized, MathContext.DECIMAL128);
            resultAmount = rawConverted.setScale(2, RoundingMode.HALF_UP);
        }

        return new ConversionResult(
                amount,
                normalizedFrom,
                normalizedTo,
                resultAmount,
                snapshot.effectiveDate(),
                snapshot.source()
        );
    }
}
