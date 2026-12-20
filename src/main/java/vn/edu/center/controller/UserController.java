package vn.edu.center.controller;

import java.security.Principal;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.center.service.CreateUserService;
import vn.edu.center.service.CreateUserService.CreatedUser;
import vn.edu.center.service.CreateUserService.EmployeeRequest;
import vn.edu.center.service.CreateUserService.EmployeeRole;
import vn.edu.center.service.CreateUserService.StudentRequest;

@RestController
public class UserController {
    private final CreateUserService users;
    private final vn.edu.center.service.PasswordResetService resets;

    public UserController(CreateUserService users, vn.edu.center.service.PasswordResetService resets) {
        this.users = users;
        this.resets = resets;
    }

    @PostMapping("/api/users/students")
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

    @PostMapping("/api/v1/students/quick-create")
    public ResponseEntity<?> quickCreate(Principal principal, @Valid @RequestBody QuickStudent input) {
        var account = new CreateUserService.AccountRequest(input.fullName(),input.phone(),input.email(),null,input.username(),null);
        try {
            var created = createStudent(principal,new StudentRequest(account,null,true));
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (org.springframework.dao.DataIntegrityViolationException | org.hibernate.exception.ConstraintViolationException conflict) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                    "Tên đăng nhập hoặc số điện thoại đã được sử dụng. Email liên hệ có thể dùng chung."));
        } catch (org.springframework.web.server.ResponseStatusException unavailable) {
            if (!unavailable.getStatusCode().equals(HttpStatus.SERVICE_UNAVAILABLE)) throw unavailable;
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(unavailable.getBody());
        }
    }

    public record QuickStudent(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=150) String fullName,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp=vn.edu.center.validation.PhoneNumbers.PATTERN, message=vn.edu.center.validation.PhoneNumbers.MESSAGE) String phone,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Email @jakarta.validation.constraints.Size(max=254) String email,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=100) String username) {}

    private CreateUserService.AccountRequest inviteAccount(CreateUserService.AccountRequest input) {
        if (input.email() == null || input.email().isBlank()) {
            throw new IllegalArgumentException("Nhập email để gửi liên kết kích hoạt.");
        }
        resets.requireActivationDelivery();
        return new CreateUserService.AccountRequest(input.fullName(), input.phone(), input.email(),
                input.identityNumber(), input.username(), java.util.UUID.randomUUID().toString());
    }

    private AccountCreated result(CreatedUser user, String delivery) {
        return new AccountCreated(user.userId(), user.accountId(), user.profileId(), delivery, user.username());
    }

    public record AccountCreated(String userId, String accountId, String profileId, String delivery, String username) {}

    @PostMapping("/api/users/employees")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountCreated createEmployee(Principal principal, @Valid @RequestBody CreateEmployeeBody body) {
        var employee = body.employee();
        if (!body.emailActivation()) {
            return result(users.createEmployee(principal.getName(), employee, body.roles()), "NONE");
        }
        var input = employee.account();
        var invite = new EmployeeRequest(inviteAccount(input), employee.employeeCode(),
                employee.position(), employee.specialization(), employee.qualifications());
        var created = users.createEmployee(principal.getName(), invite, body.roles());
        return result(created, resets.invite(created.accountId(), input.email()));
    }

    public record CreateEmployeeBody(@NotNull @Valid EmployeeRequest employee,
            @NotEmpty Set<@NotNull EmployeeRole> roles, boolean emailActivation) {}
}
