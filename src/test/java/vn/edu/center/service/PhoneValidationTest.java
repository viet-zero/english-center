package vn.edu.center.service;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import vn.edu.center.controller.UserController;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class PhoneValidationTest {
    private final ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    private Object[] inputs(String phone) {
        var account = new CreateUserService.AccountRequest("Nguyễn Văn An", phone,
                "an@example.invalid", null, "an", "Password123!");
        return new Object[] {
            new CreateUserService.StudentRequest(account, null, false),
            new UserController.CreateEmployeeBody(new CreateUserService.EmployeeRequest(
                    account, null, null, null, null), Set.of(CreateUserService.EmployeeRole.ACCOUNTANT), false),
            new UserController.QuickStudent("Nguyễn Văn An", phone, "an@example.invalid", "hocvien.an"),
            new AccountManagementService.Update("Nguyễn Văn An", phone, "an@example.invalid",
                    null, "ACTIVE", Set.of("STUDENT"), 0L)
        };
    }
    @ParameterizedTest @NullAndEmptySource
    @ValueSource(strings={"012345678", "01234567890", "+84912345678", "01234abcde", "01234 6789", "０１２３４５６７８９", " 0123456789"})
    void everyAccountWriteRejectsInvalidPhone(String phone) {
        try (factory) {
            for (Object input : inputs(phone)) {
                var violations = factory.getValidator().validate(input);
                assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().endsWith("phone")),
                        () -> "Accepted invalid phone in " + input.getClass().getSimpleName());
            }
        }
    }
    @Test void tenDigitsRetainLeadingZero() {
        try (factory) {
            for (Object input : inputs("0123456789")) assertTrue(factory.getValidator().validate(input).isEmpty());
        }
    }
    @Test void passwordRecoveryIdentifiesAUsernameRatherThanAPhone() {
        try (factory) {
            var validator=factory.getValidator();
            assertTrue(validator.validate(new vn.edu.center.controller.PasswordResetController.Forgot("hocvien.an")).isEmpty());
            assertFalse(validator.validate(new vn.edu.center.controller.PasswordResetController.Forgot(" ")).isEmpty());
        }
    }
    @Test void creatingAnAccountDoesNotRequireAManualUsername() {
        try (factory) {
            var validator=factory.getValidator();
            var account=new CreateUserService.AccountRequest("Nguyễn Văn An","0901234567","family@example.test",null,null,null);
            assertTrue(validator.validate(new CreateUserService.StudentRequest(account,null,true)).isEmpty());
            assertTrue(validator.validate(new UserController.QuickStudent("Nguyễn Văn An","0901234567","family@example.test",null)).isEmpty());
        }
    }
}
