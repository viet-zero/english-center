package vn.edu.center.service;

public final class InvoiceCode {
    private InvoiceCode() {}
    public static String format(Number value) {
        if (value == null) return null;
        return "HD" + String.format(java.util.Locale.ROOT, "%02d", value.longValue());
    }
}
