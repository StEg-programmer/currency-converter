package md.lab.currency.provider;

/**
 * Thrown when BNM XML cannot be parsed or fails structural/domain validation.
 */
public class BnmXmlParseException extends RuntimeException {

    public BnmXmlParseException(String message) {
        super(message);
    }

    public BnmXmlParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
