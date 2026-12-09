package md.lab.currency.provider;

import md.lab.currency.model.ExchangeRate;
import md.lab.currency.model.RateSnapshot;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Secure JAXP XML parser for BNM official exchange rate responses.
 * Disables DTDs and external entities, rejects malformed or duplicate entries,
 * and distinguishes a valid empty ValCurs response from malformed XML.
 */
public class BnmXmlParser {

    private static final DateTimeFormatter BNM_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern VALUE_PATTERN = Pattern.compile("^[0-9]+(\\.[0-9]+)?$");

    /**
     * Parses BNM XML and returns either a validated snapshot or empty if ValCurs has no Valute entries.
     *
     * @throws BnmXmlParseException if XML is malformed, unsafe, has invalid date, or invalid/duplicate rates
     */
    public Optional<RateSnapshot> parse(String xmlContent, Instant fetchedAt) {
        if (xmlContent == null || xmlContent.isBlank()) {
            throw new BnmXmlParseException("Ответ BNM пуст и не содержит XML.");
        }
        Objects.requireNonNull(fetchedAt, "fetchedAt must not be null");

        Document document = parseDocument(xmlContent);
        Element root = document.getDocumentElement();
        if (root == null || !"ValCurs".equals(root.getTagName())) {
            throw new BnmXmlParseException("Некорректный корневой элемент XML (ожидался ValCurs).");
        }

        LocalDate effectiveDate = parseEffectiveDate(root.getAttribute("Date"));
        NodeList children = root.getChildNodes();
        Map<String, ExchangeRate> foreignRates = new LinkedHashMap<>();
        int valuteCount = 0;

        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element element = (Element) node;
            if (!"Valute".equals(element.getTagName())) {
                throw new BnmXmlParseException("Неожиданный элемент внутри ValCurs: " + element.getTagName());
            }
            valuteCount++;
            ExchangeRate rate = parseValute(element);
            if ("MDL".equals(rate.code())) {
                throw new BnmXmlParseException("В ответе BNM обнаружен неожиданный код MDL.");
            }
            if (foreignRates.putIfAbsent(rate.code(), rate) != null) {
                throw new BnmXmlParseException("Обнаружен дубликат валюты в XML: " + rate.code());
            }
        }

        if (valuteCount == 0) {
            return Optional.empty();
        }

        try {
            return Optional.of(RateSnapshot.of(effectiveDate, fetchedAt, RateSnapshot.SOURCE_BNM, foreignRates));
        } catch (IllegalArgumentException e) {
            throw new BnmXmlParseException("Ошибка валидации снимка курсов: " + e.getMessage(), e);
        }
    }

    private Document parseDocument(String xmlContent) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
            return builder.parse(new InputSource(new StringReader(xmlContent)));
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new BnmXmlParseException("Ошибка разбора XML от BNM: " + e.getMessage(), e);
        }
    }

    private LocalDate parseEffectiveDate(String rawDate) {
        if (rawDate == null || rawDate.isBlank()) {
            throw new BnmXmlParseException("В XML отсутствует атрибут Date у ValCurs.");
        }
        try {
            return LocalDate.parse(rawDate.trim(), BNM_DATE_FORMAT);
        } catch (DateTimeParseException e) {
            throw new BnmXmlParseException("Некорректная дата в XML BNM: " + rawDate, e);
        }
    }

    private ExchangeRate parseValute(Element valute) {
        String charCode = requiredChildText(valute, "CharCode");
        String nominalText = requiredChildText(valute, "Nominal");
        String valueText = requiredChildText(valute, "Value");
        String name = optionalChildText(valute, "Name");

        int nominal;
        try {
            nominal = Integer.parseInt(nominalText);
        } catch (NumberFormatException e) {
            throw new BnmXmlParseException(
                    "Некорректный номинал для валюты " + charCode + ": " + nominalText, e);
        }

        if (!VALUE_PATTERN.matcher(valueText).matches()) {
            throw new BnmXmlParseException(
                    "Некорректное значение курса для валюты " + charCode + ": " + valueText);
        }

        BigDecimal value = new BigDecimal(valueText);
        try {
            return new ExchangeRate(charCode, name, nominal, value);
        } catch (IllegalArgumentException e) {
            throw new BnmXmlParseException(
                    "Недопустимые поля валюты " + charCode + ": " + e.getMessage(), e);
        }
    }

    private String requiredChildText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() != 1) {
            throw new BnmXmlParseException(
                    "Ожидался ровно один элемент <" + tagName + "> внутри <Valute>, найдено: " + nodes.getLength());
        }
        String text = nodes.item(0).getTextContent();
        if (text == null || text.isBlank()) {
            throw new BnmXmlParseException("Пустой элемент <" + tagName + "> внутри <Valute>.");
        }
        return text.trim();
    }

    private String optionalChildText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() == 0) {
            return null;
        }
        if (nodes.getLength() > 1) {
            throw new BnmXmlParseException("Дублирующийся элемент <" + tagName + "> внутри <Valute>.");
        }
        String text = nodes.item(0).getTextContent();
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }
}
