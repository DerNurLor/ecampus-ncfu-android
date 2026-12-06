package ru.ncfu.campus.core;

/** Named boundary keeps payment markup parsing replaceable and fixture-testable. */
final class PaymentSnapshotParser {
    private PaymentSnapshotParser() {}
    static PaymentSnapshot parse(String html) { return HtmlPayloadParser.payments(html); }
}
