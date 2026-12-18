package vn.edu.center.validation;

/** Account phone numbers retain their leading zero and must contain ten ASCII digits. */
public final class PhoneNumbers {
    public static final String PATTERN = "[0-9]{10}";
    public static final String MESSAGE = "Số điện thoại phải gồm đúng 10 chữ số.";
    private PhoneNumbers() {}
}
