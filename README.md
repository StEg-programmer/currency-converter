# Currency Converter

Настольное JavaFX-приложение (Java 21, Maven) для конвертации валют по официальным обменным курсам Национального банка Молдовы (BNM).

## Возможности

- Загрузка актуальных курсов BNM (`https://www.bnm.md/en/official_exchange_rates?get_xml=1&date=DD.MM.YYYY`) в часовом поясе `Europe/Chisinau`.
- Поиск курсов назад до 14 календарных дней при валидном пустом ответе (выходные / праздники) с явным отображением фактической даты.
- Прямая, обратная, кросс-конвертация и конвертация одинаковых валют с точными вычислениями на `BigDecimal` (`DECIMAL128`, округление результата до 2 знаков `HALF_UP`, нормализация по номиналу).
- Строгая валидация суммы (`^[0-9]+([.,][0-9]+)?$`, максимум 20 символов после `trim()`, значение `> 0`), кнопка обмена валют местами (`⇄`), сортировка валют (`MDL` первым, далее по ISO-коду с отображением названия).
- Персистентное JSON-кэширование последнего валидного снимка в `~/.currency-converter/rates.json` с атомарной заменой файла и явным принятием кэша пользователем через кнопку «Использовать сохранённый курс».

## Требования

- **JDK 21** (проверено на Oracle JDK 21).
- **Maven 3.9+** или встроенный в репозиторий **Maven Wrapper** (`mvnw.cmd` / `./mvnw`).
- Графический рабочий стол и доступ к интернету для онлайн-обновления курсов BNM (в оффлайн-режиме возможно использование сохранённого кэша).

## Сборка и запуск

Компиляция проекта:

```powershell
.\mvnw.cmd compile
```

Запуск JavaFX-приложения:

```powershell
.\mvnw.cmd javafx:run
```

Если в системе установлен глобальный `mvn`, можно также использовать `mvn compile` и `mvn javafx:run`.

Запуск модульных тестов (будет актуален после реализации ветки тестов `T11–T16`):

```powershell
.\mvnw.cmd clean test
```

## Структура проекта

- `md.lab.currency.ConverterApplication` — точка входа JavaFX и подключение `styles.css`.
- `md.lab.currency.ui.ConverterController` — одноокновый русскоязычный интерфейс, асинхронная загрузка курсов, валидация и состояния UI.
- `md.lab.currency.model` — неизменяемые модели `ExchangeRate`, `RateSnapshot`, `RateLoadResult`, `RateLoadState`, `ConversionResult`.
- `md.lab.currency.validation.AmountValidator` — проверка и разбор суммы.
- `md.lab.currency.service.ConversionService` — расчёты конвертации на `BigDecimal`.
- `md.lab.currency.provider` — `ExchangeRateProvider`, `BnmRateProvider` (таймаут подключения 5 с, запроса 10 с) и защищённый от XXE парсер `BnmXmlParser`.
- `md.lab.currency.cache.RateCache` — чтение, валидация и атомарное сохранение JSON-кэша в `~/.currency-converter/rates.json`.
- `md.lab.currency.service.ExchangeRateService` — оркестрация онлайн-загрузки, поиска назад до 14 дней и fallback на кэш.

## Спецификации

См. `specs/001-currency-converter/`, `.specify/memory/constitution.md` и `AGENTS.md`.
