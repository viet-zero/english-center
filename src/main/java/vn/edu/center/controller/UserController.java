package vn.edu.center.controller;

import java.security.Principal;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.center.service.CreateUserService;
import vn.edu.center.service.CreateUserService.CreatedUser;
import vn.edu.center.service.CreateUserService.EmployeeRequest;
import vn.edu.center.service.CreateUserService.EmployeeRole;
import vn.edu.center.service.CreateUserService.StudentRequest;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final CreateUserService users;
    private final vn.edu.center.service.PasswordResetService resets;

    public UserController(CreateUserService users, vn.edu.center.service.PasswordResetService resets) {
        this.users = users;
        this.resets = resets;
    }

    @PostMapping("/students")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountCreated createStudent(Principal principal, @Valid @RequestBody StudentRequest request) {
        if (!request.emailActivation()) {
            return result(users.createStudent(principal.getName(), request), "NONE");
        }
        var input = request.account();
        var account = inviteAccount(input);
        var created = users.createStudent(principal.getName(), new StudentRequest(account, request.studentCode()));
        return result(created, resets.invite(created.accountId(), input.email()));
    }

    private CreateUserService.AccountRequest inviteAccount(CreateUserService.AccountRequest input) {
        if (input.email() == null || input.email().isBlank()) {
            throw new IllegalArgumentException("Nhập email để gửi liên kết kích hoạt.");
        }
        resets.requireActivationDelivery();
        return new CreateUserService.AccountRequest(input.fullName(), input.phone(), input.email(),
                input.identityNumber(), input.phone(), java.util.UUID.randomUUID().toString());
    }

    private AccountCreated result(CreatedUser user, String delivery) {
        return new AccountCreated(user.userId(), user.accountId(), user.profileId(), delivery);
    }

    public record AccountCreated(String userId, String accountId, String profileId, String delivery) {}

    @PostMapping("/employees")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountCreated createEmployee(Principal principal, @Valid @RequestBody CreateEmployeeBody body) {
        var employee = body.employee();
        if (!body.emailActivation()) {
            return result(users.createEmployee(principal.getName(), employee, body.roles()), "NONE");
        }
        var input = employee.account();
        var invite = new EmployeeRequest(inviteAccount(input), employee.employeeCode(),
                employee.position(), employee.specialization());
        var created = users.createEmployee(principal.getName(), invite, body.roles());
        return result(created, resets.invite(created.accountId(), input.email()));
    }

    public record CreateEmployeeBody(@NotNull @Valid EmployeeRequest employee,
            @NotEmpty Set<@NotNull EmployeeRole> roles, boolean emailActivation) {}
}
