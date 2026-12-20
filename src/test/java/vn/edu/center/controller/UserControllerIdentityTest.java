package vn.edu.center.controller;

import java.security.Principal;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.edu.center.service.CreateUserService;
import vn.edu.center.service.PasswordResetService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UserControllerIdentityTest {
    private final CreateUserService users = mock(CreateUserService.class, withSettings().mockMaker("mock-maker-subclass"));
    private final PasswordResetService resets = mock(PasswordResetService.class, withSettings().mockMaker("mock-maker-subclass"));
    private final UserController controller = new UserController(users, resets);
    private final Principal actor = () -> "training.admin";
    private final CreateUserService.AccountRequest account = new CreateUserService.AccountRequest(
            "Học viên An", "0901234567", "family@example.test", null, "hocvien.an", null);

    @Test
    void activationKeepsSelectedUsernameAndSharedContactEmail() {
        when(users.createStudent(anyString(), any())).thenReturn(
                new CreateUserService.CreatedUser("u1", "a1", "s1", "hocvien.an"));
        when(resets.invite("a1", account.email())).thenReturn("DEMO");

        var result = controller.createStudent(actor, new CreateUserService.StudentRequest(account, null, true));
        var sent = ArgumentCaptor.forClass(CreateUserService.StudentRequest.class);
        verify(users).createStudent(eq(actor.getName()), sent.capture());
        assertEquals("hocvien.an", sent.getValue().account().username());
        assertEquals("family@example.test", sent.getValue().account().email());
        assertEquals("hocvien.an", result.username());
        verify(resets).requireActivationDelivery();
        verify(resets).invite("a1", account.email());
    }

    @Test
    void quickCreateKeepsUsernameInsteadOfReplacingItWithPhone() {
        when(users.createStudent(anyString(), any())).thenReturn(
                new CreateUserService.CreatedUser("u2", "a2", "s2", "hocvien.binh"));
        controller.quickCreate(actor, new UserController.QuickStudent(
                "Học viên Bình", "0901234568", account.email(), "hocvien.binh"));
        var sent = ArgumentCaptor.forClass(CreateUserService.StudentRequest.class);
        verify(users).createStudent(eq(actor.getName()), sent.capture());
        assertEquals("hocvien.binh", sent.getValue().account().username());
        assertEquals(account.email(), sent.getValue().account().email());
    }

    @Test
    void employeeActivationKeepsSelectedUsername() {
        var roles = Set.of(CreateUserService.EmployeeRole.ACCOUNTANT);
        when(users.createEmployee(anyString(), any(), eq(roles))).thenReturn(
                new CreateUserService.CreatedUser("u3", "a3", "e3", account.username()));
        controller.createEmployee(actor, new UserController.CreateEmployeeBody(
                new CreateUserService.EmployeeRequest(account, null, null, null, null), roles, true));
        var sent = ArgumentCaptor.forClass(CreateUserService.EmployeeRequest.class);
        verify(users).createEmployee(eq(actor.getName()), sent.capture(), eq(roles));
        assertEquals(account.username(), sent.getValue().account().username());
        assertEquals(account.email(), sent.getValue().account().email());
    }
}
