# Identifier Carriers and GS1 Digital Link

Status: foundational carrier taxonomy and limited GTIN Digital Link value object.

## Identifier meaning versus carrier

An identifier scheme defines the meaning and validation of a value (for example GTIN-13). A carrier defines how that value is represented for machine capture. The carrier never becomes a second product identity.

The domain now names common carrier families: EAN-8, EAN-13, UPC-A, ITF-14, Code 128, GS1-128, GS1 DataMatrix, Data Matrix, QR Code, PDF417, Aztec, GS1 Digital Link, EPC RFID, and NFC NDEF. This is a vocabulary only; it does not claim to generate images, encode RFID memory, or implement scanner protocols.

## GS1 Digital Link scope

The initial `Gs1DigitalLink` value object supports the GTIN primary-key path:

`https://id.gs1.org/01/{GTIN}`

The resolver base is configurable, but must be an absolute HTTPS URI without credentials, query, or fragment. Parsing requires an exact resolver authority and base path match. The GTIN is validated by the existing identifier scheme rules and remains a string, preserving leading zeroes.

This first slice intentionally rejects additional path qualifiers and query parameters. Lot, serial, expiry, and other traceability attributes are not Product-owned identifiers and require a separate integration contract with the owning Numou capability. A future GS1 Digital Link expansion must implement the relevant GS1 URI syntax, AI registry/versioning, canonical percent-encoding, and conformance vectors rather than treating arbitrary path segments as valid.

## Rendering and device boundaries

- Barcode/QR image generation and label composition are presentation/integration concerns, not Product domain identity.
- Scanner SDKs, camera capture, RFID readers, NFC hardware, and device protocols belong in Alhambra hardware.
- Product owns GTIN validation and Product/SKU assignment.
- Inventory/Logistics own lot, serial, shipment, and location lifecycle where applicable.
- Callers must resolve tenant/issuer context before creating namespace-qualified identifier keys.

## Non-goals

No barcode image renderer, QR encoder, scanner driver, RFID/NFC adapter, GS1 AI catalog, external resolver HTTP client, or complete GS1 Digital Link conformance is introduced in this milestone.
