package tech.kayys.numou.product.domain.identifier;

/** Stable product identifier schemes; distinct from machine-readable symbologies. */
public enum IdentifierScheme {
    INTERNAL_CODE(false), GTIN(true), GTIN_8(true), GTIN_12(true), GTIN_13(true), GTIN_14(true),
    ISBN_10(true), ISBN_13(true), MANUFACTURER_PART_NUMBER(false),
    SUPPLIER_CODE(false), LEGACY_CODE(false), EXTERNAL_CODE(false), CUSTOM(false);

    private final boolean checkDigitRequired;
    IdentifierScheme(boolean checkDigitRequired) { this.checkDigitRequired = checkDigitRequired; }
    public boolean checkDigitRequired() { return checkDigitRequired; }

    /** Scheme-specific normalization. Never parse identifiers as numbers: leading zeroes matter. */
    public String normalize(String submitted) {
        if (submitted == null || submitted.isBlank()) throw new IllegalArgumentException("Identifier value cannot be blank");
        String value = submitted.trim();
        return switch (this) {
            case ISBN_10, ISBN_13 -> value.replace("-", "").replace(" ", "").toUpperCase(java.util.Locale.ROOT);
            default -> value;
        };
    }

    public void validate(String submitted) {
        String value = normalize(submitted);
        switch (this) {
            case GTIN -> validateGtinAnyLength(value);
            case GTIN_8 -> validateGtin(value, 8);
            case GTIN_12 -> validateGtin(value, 12);
            case GTIN_13, ISBN_13 -> validateGtin(value, 13);
            case GTIN_14 -> validateGtin(value, 14);
            case ISBN_10 -> validateIsbn10(value);
            default -> { }
        }
    }

    private static void validateGtinAnyLength(String value) {
        if (value.length() != 8 && value.length() != 12 && value.length() != 13 && value.length() != 14)
            throw new IllegalArgumentException("GTIN must contain 8, 12, 13, or 14 digits");
        validateGtin(value, value.length());
    }

    private static void validateGtin(String value, int length) {
        if (value.length() != length || !value.chars().allMatch(Character::isDigit))
            throw new IllegalArgumentException("Identifier must contain exactly " + length + " digits");
        int sum = 0, weight = 3;
        for (int i = value.length() - 2; i >= 0; i--) {
            sum += (value.charAt(i) - '0') * weight;
            weight = weight == 3 ? 1 : 3;
        }
        if ((10 - sum % 10) % 10 != value.charAt(value.length() - 1) - '0')
            throw new IllegalArgumentException("Invalid GTIN/ISBN-13 check digit");
    }

    private static void validateIsbn10(String value) {
        if (value.length() != 10 || !value.substring(0, 9).chars().allMatch(Character::isDigit))
            throw new IllegalArgumentException("ISBN-10 must contain nine digits followed by a digit or X");
        char last = value.charAt(9);
        if (!(Character.isDigit(last) || last == 'X')) throw new IllegalArgumentException("Invalid ISBN-10 check character");
        int sum = 0;
        for (int i = 0; i < 9; i++) sum += (value.charAt(i) - '0') * (10 - i);
        sum += last == 'X' ? 10 : last - '0';
        if (sum % 11 != 0) throw new IllegalArgumentException("Invalid ISBN-10 check digit");
    }
}
