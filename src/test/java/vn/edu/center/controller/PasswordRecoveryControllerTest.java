package vn.edu.center.controller;

import org.junit.jupiter.api.Test;
import vn.edu.center.service.PasswordResetService;
import vn.edu.center.exception.GlobalExceptionHandler;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PasswordRecoveryControllerTest {
    @Test void recoveryErrorsRetainTheActionableMessageInsteadOfGenericInvalidData() throws Exception {
        var resets=mock(PasswordResetService.class,withSettings().mockMaker("mock-maker-subclass"));
        when(resets.forgot("missing.user")).thenThrow(new PasswordResetService.RecoveryInputException("Tên đăng nhập không tồn tại."));
        var mvc=MockMvcBuilders.standaloneSetup(new PasswordResetController(resets)).setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(post("/api/auth/password/forgot").contentType("application/json").content("{\"username\":\"missing.user\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("Tên đăng nhập không tồn tại."));
    }
    @Test void confirmationUsesCanonicalUsernameAndResetForwardsTheSelectedAccount() throws Exception {
        var resets=mock(PasswordResetService.class,withSettings().mockMaker("mock-maker-subclass"));
        when(resets.forgot("HOCVIEN.AN")).thenReturn("hocvien.an");
        String token="a".repeat(43);
        when(resets.reset(token,"NewPassword123!","NewPassword123!","hocvien.an"))
            .thenReturn(new PasswordResetService.ResetIdentity("hocvien.an","0900000001"));
        var mvc=MockMvcBuilders.standaloneSetup(new PasswordResetController(resets)).setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(post("/api/auth/password/forgot").contentType("application/json").content("{\"username\":\"HOCVIEN.AN\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("hocvien.an"));
        mvc.perform(post("/api/auth/password/reset").contentType("application/json").content("{\"token\":\""+token+"\",\"username\":\"hocvien.an\",\"newPassword\":\"NewPassword123!\",\"confirmPassword\":\"NewPassword123!\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("hocvien.an"));
        verify(resets).reset(token,"NewPassword123!","NewPassword123!","hocvien.an");
    }
}
