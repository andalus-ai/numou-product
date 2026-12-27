package tech.kayys.numou.product.domain.identifier;

/**
 * Machine-readable representation or carrier for an identifier payload.
 * A carrier is not an identifier scheme and does not own identifier identity.
 */
public enum IdentifierCarrier {
    EAN_8("EAN-8", "linear-barcode"),
    EAN_13("EAN-13", "linear-barcode"),
    UPC_A("UPC-A", "linear-barcode"),
    ITF_14("ITF-14", "linear-barcode"),
    CODE_128("Code 128", "linear-barcode"),
    GS1_128("GS1-128", "linear-barcode"),
    GS1_DATA_MATRIX("GS1 DataMatrix", "matrix-barcode"),
    DATA_MATRIX("Data Matrix", "matrix-barcode"),
    QR_CODE("QR Code", "matrix-barcode"),
    PDF_417("PDF417", "stacked-barcode"),
    AZTEC("Aztec", "matrix-barcode"),
    GS1_DIGITAL_LINK("GS1 Digital Link", "uri"),
    RFID_EPC("EPC RFID", "radio-frequency"),
    NFC_NDEF("NFC NDEF", "near-field");

    private final String displayName;
    private final String carrierFamily;

    IdentifierCarrier(String displayName, String carrierFamily) {
        this.displayName = displayName;
        this.carrierFamily = carrierFamily;
    }

    public String displayName() { return displayName; }
    public String carrierFamily() { return carrierFamily; }
}
