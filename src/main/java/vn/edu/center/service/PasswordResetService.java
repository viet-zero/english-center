package vn.edu.center.service;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class PasswordResetService {
    public record ResetIdentity(String username, String phone) {}
    public static final String MESSAGE="Nếu tài khoản đủ điều kiện khôi phục, mật khẩu tạm sẽ được gửi đến email đã đăng ký.";
    private final JdbcTemplate sql;
    private final AccountManagementService accounts;
    private final boolean demo;
    private final boolean activationDemo;
    private final BrevoMail mail;
    private final org.springframework.transaction.support.TransactionTemplate transactions;
    private final String baseUrl;
    private final boolean allowedDeliveryUrl;
    private final SecureRandom random=new SecureRandom();

    public PasswordResetService(JdbcTemplate sql,AccountManagementService accounts,
            BrevoMail mail, org.springframework.transaction.PlatformTransactionManager transactionManager,
            @Value("${auth.activation-demo:false}") boolean activationDemo,
            @Value("${auth.allow-loopback-email:false}") boolean allowLoopbackEmail,
            @Value("${auth.email-demo:false}") boolean demo,
            @Value("${auth.reset-base-url:http://127.0.0.1:5175/}") String baseUrl) {
        this.sql=sql;
        this.accounts=accounts;
        this.demo=demo;
        this.mail=mail;
        this.activationDemo=activationDemo;
        this.transactions=new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        var uri=java.net.URI.create(baseUrl);
        if (!Set.of("http","https").contains(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null
                || uri.getQuery()!=null || uri.getFragment()!=null) throw new IllegalArgumentException("Invalid auth.reset-base-url");
        this.baseUrl=baseUrl;
        this.allowedDeliveryUrl = "https".equals(uri.getScheme()) || (allowLoopbackEmail
                && "http".equals(uri.getScheme())
                && Set.of("localhost", "127.0.0.1", "[::1]").contains(uri.getHost()));
    }

    public boolean demo() { return demo; }

    public void requireActivationDelivery() {
        if (!mail.configured() && !activationDemo) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Chưa cấu hình gửi email kích hoạt. Hãy cấu hình Brevo trên máy chủ.");
        }
        if (mail.configured() && !allowedDeliveryUrl) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Cần cấu hình địa chỉ HTTPS công khai để gửi liên kết kích hoạt.");
        }
    }

    public String invite(String account, String email) {
        var subject = "Kích hoạt tài khoản English Center";
        if (mail.configured()) {
            try {
                var invitation = transactions.execute(status -> issueInvitation(account, email.strip(), subject, false));
                return invitation != null && mail.send(email.strip(), subject,
                        "Tên đăng nhập: " + invitation.username() + "\nĐặt mật khẩu bằng liên kết dùng một lần:\n"
                        + invitation.url() + "\nSau khi đặt mật khẩu, sử dụng tên đăng nhập ở trên.") ? "SENT" : "FAILED";
            } catch (org.springframework.dao.DataAccessException failure) {
                return "FAILED";
            }
        }
        try {
            return transactions.execute(status -> issueInvitation(account, email.strip(), subject, true)) != null
                    ? "DEMO" : "FAILED";
        } catch (org.springframework.dao.DataAccessException failure) {
            return "FAILED";
        }
    }

    private Invitation issueInvitation(String id, String email, String subject, boolean outbox) {
        var rows = sql.queryForList("""
                SELECT u.email,a.username FROM tai_khoan a JOIN nguoi_dung u ON u.id=a.user_id
                WHERE a.id=? AND a.is_first_login=TRUE AND a.status='ACTIVE' FOR UPDATE
                """, id);
        if (rows.isEmpty() || !email.equals(rows.getFirst().get("email"))) return null;
        return new Invitation((String) rows.getFirst().get("username"), issue(id, email, subject, outbox, 1440));
    }

    private record Invitation(String username, String url) {}

    public String forgot(String username) {
        boolean live = mail.configured() && allowedDeliveryUrl;
        if (!demo && !live) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"Chưa thể gửi mật khẩu tạm. Vui lòng liên hệ trung tâm.");
        var recovery = transactions.execute(status -> recover(username, live));
        if (recovery == null) throw new RecoveryInputException("Tên đăng nhập không tồn tại hoặc tài khoản chưa đủ điều kiện khôi phục.");
        if (live) {
            var temporaryPassword = org.springframework.web.util.UriComponentsBuilder.fromUriString(recovery.url())
                    .build().getQueryParams().getFirst("reset_token");
            boolean sent=mail.send(recovery.recipient(), "Mật khẩu tạm English Center",
                    "Tên đăng nhập: " + recovery.username()
                    + "\nMật khẩu tạm dùng một lần. Yêu cầu mã mới sẽ vô hiệu mã trước đó:\n" + temporaryPassword
                    + "\nLiên kết đặt mật khẩu cho đúng tài khoản: " + recovery.url()
                    + "&reset_username=" + java.net.URLEncoder.encode(recovery.username(),java.nio.charset.StandardCharsets.UTF_8));
            if(!sent) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"Chưa gửi được mật khẩu tạm. Vui lòng thử lại sau.");
        }
        return recovery.username();
    }

    private Recovery recover(String username, boolean live) {
        if (username == null || username.isBlank() || username.strip().length() > 100) return null;
        var matches=sql.queryForList("""
                SELECT id,user_id,username,status,lock_reason FROM tai_khoan WHERE username=? FOR UPDATE
                """,username.strip());
        if (matches.size()!=1) return null;
        var account=matches.getFirst();
        String id=(String) account.get("id");
        var recipients=sql.queryForList("SELECT email FROM nguoi_dung WHERE id=? AND email IS NOT NULL AND TRIM(email) <> '' FOR UPDATE",String.class,account.get("user_id"));
        if (recipients.isEmpty() || ("LOCKED".equals(account.get("status")) && !"FAILED_ATTEMPTS".equals(account.get("lock_reason")))) return null;
        String recipient = recipients.getFirst();
        return new Recovery((String) account.get("username"), recipient, issue(id, recipient, "Đặt lại mật khẩu English Center", !live, 30));
    }

    private record Recovery(String username, String recipient, String url) {}

    private String issue(String id, String recipient, String subject, boolean outbox, int validMinutes) {
        byte[] bytes=new byte[32];
        random.nextBytes(bytes);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sql.update("""
                INSERT INTO password_reset(account_id,token_hash,expires_at)
                VALUES (?,?,TIMESTAMPADD(MINUTE,?,CURRENT_TIMESTAMP(6)))
                ON DUPLICATE KEY UPDATE token_hash=VALUES(token_hash),created_at=CURRENT_TIMESTAMP(6),
                    expires_at=VALUES(expires_at),used_at=NULL
                """,id,hash(token),validMinutes);
        String url=UriComponentsBuilder.fromUriString(baseUrl).queryParam("reset_token",token).build().encode().toUriString();
        if (outbox) sql.update("""
                INSERT INTO demo_email_outbox(id,account_id,recipient,subject,reset_url,token_hash,expires_at)
                VALUES (?,?,?,?,?,?,(SELECT expires_at FROM password_reset WHERE account_id=?))
                """,UUID.randomUUID().toString(),id,recipient,subject,url,hash(token),id);
        return url;
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ResetIdentity reset(String token,String next,String confirm) { return reset(token,next,confirm,null); }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ResetIdentity reset(String token,String next,String confirm,String expectedUsername) {
        String digest=hash(token);
        var ids=sql.queryForList("SELECT account_id FROM password_reset WHERE token_hash=?",String.class,digest);
        if (ids.isEmpty()) throw invalid();
        String id=ids.getFirst();
        var account=sql.queryForMap("SELECT username,user_id AS userId,password_hash,status,lock_reason FROM tai_khoan WHERE id=? FOR UPDATE",id);
        if(expectedUsername!=null && !expectedUsername.strip().equals(account.get("username")))
            throw new RecoveryInputException("Mật khẩu tạm không thuộc tên đăng nhập đang khôi phục. Hãy kiểm tra lại email.");
        var reset=sql.queryForMap("""
                SELECT token_hash,used_at,expires_at>CURRENT_TIMESTAMP(6) AS active FROM password_reset WHERE account_id=? FOR UPDATE
                """,id);
        Object active=reset.get("active");
        boolean unexpired=Boolean.TRUE.equals(active) || (active instanceof Number number && number.intValue()==1);
        if (!digest.equals(reset.get("token_hash")) || reset.get("used_at")!=null || !unexpired
                || ("LOCKED".equals(account.get("status")) && !"FAILED_ATTEMPTS".equals(account.get("lock_reason")))) throw invalid();
        String encoded=accounts.encodeNewPassword((String)account.get("password_hash"),next,confirm);
        sql.update("""
                UPDATE tai_khoan SET password_hash=?,status='ACTIVE',lock_reason=NULL,failed_login_count=0,
                    is_first_login=FALSE,auth_version=auth_version+1 WHERE id=?
                """,encoded,id);
        sql.update("UPDATE password_reset SET used_at=CURRENT_TIMESTAMP WHERE account_id=?",id);
        String phone=sql.queryForObject("SELECT phone FROM nguoi_dung WHERE id=?",String.class,account.get("userId"));
        return new ResetIdentity((String)account.get("username"),phone);
    }

    private String hash(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    public static class RecoveryInputException extends IllegalArgumentException {
        public RecoveryInputException(String message) { super(message); }
    }

    private IllegalStateException invalid() {
        return new IllegalStateException("Liên kết không hợp lệ, đã được dùng hoặc đã hết hạn.");
    }
}

