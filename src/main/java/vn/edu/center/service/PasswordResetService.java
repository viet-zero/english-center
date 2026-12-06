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
                var url = transactions.execute(status -> issueInvitation(account, email.strip(), subject, false));
                return url != null && mail.send(email.strip(), subject, "Đặt mật khẩu cho tài khoản English Center bằng liên kết dùng một lần:\n"
                        + url + "\nSau khi đặt mật khẩu, đăng nhập bằng số điện thoại đã đăng ký.") ? "SENT" : "FAILED";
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

    private String issueInvitation(String id, String email, String subject, boolean outbox) {
        var rows = sql.queryForList("""
                SELECT u.email FROM tai_khoan a JOIN nguoi_dung u ON u.id=a.user_id
                WHERE a.id=? AND a.is_first_login=TRUE AND a.status='ACTIVE' FOR UPDATE
                """, String.class, id);
        if (rows.isEmpty() || !email.equals(rows.getFirst())) return null;
        return issue(id, email, subject, outbox);
    }

    public void forgot(String phone) {
        boolean live = mail.configured() && allowedDeliveryUrl;
        if (!demo && !live) return;
        var recovery = transactions.execute(status -> recover(phone, live));
        if (live && recovery != null) {
            var temporaryPassword = org.springframework.web.util.UriComponentsBuilder.fromUriString(recovery.url())
                    .build().getQueryParams().getFirst("reset_token");
            mail.send(recovery.recipient(), "Mật khẩu tạm English Center",
                    "Mật khẩu tạm dùng một lần. Yêu cầu mã mới sẽ vô hiệu mã trước đó:\n" + temporaryPassword
                    + "\nMở " + baseUrl + " rồi chọn Quên mật khẩu → Tôi có mật khẩu tạm để đặt mật khẩu mới.");
        }
    }

    private Recovery recover(String phone, boolean live) {
        var ids=sql.queryForList("""
                SELECT a.id FROM tai_khoan a JOIN nguoi_dung u ON u.id=a.user_id WHERE u.phone=?
                """,String.class,phone);
        if (ids.size()!=1) return null;
        String id=ids.getFirst();
        var account=sql.queryForMap("SELECT user_id,status,lock_reason FROM tai_khoan WHERE id=? FOR UPDATE",id);
        var recipients=sql.queryForList("SELECT email FROM nguoi_dung WHERE id=? AND phone=? AND email IS NOT NULL AND TRIM(email) <> '' FOR UPDATE",String.class,account.get("user_id"),phone);
        if (recipients.isEmpty() || ("LOCKED".equals(account.get("status")) && !"FAILED_ATTEMPTS".equals(account.get("lock_reason")))) return null;
        String recipient = recipients.getFirst();
        return new Recovery(recipient, issue(id, recipient, "Đặt lại mật khẩu English Center", !live));
    }

    private record Recovery(String recipient, String url) {}

    private String issue(String id, String recipient, String subject, boolean outbox) {
        byte[] bytes=new byte[32];
        random.nextBytes(bytes);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sql.update("""
                INSERT INTO password_reset(account_id,token_hash,expires_at)
                VALUES (?,?,'9999-12-31 23:59:59')
                ON DUPLICATE KEY UPDATE token_hash=VALUES(token_hash),created_at=CURRENT_TIMESTAMP(6),
                    expires_at=VALUES(expires_at),used_at=NULL
                """,id,hash(token));
        String url=UriComponentsBuilder.fromUriString(baseUrl).queryParam("reset_token",token).build().encode().toUriString();
        if (outbox) sql.update("""
                INSERT INTO demo_email_outbox(id,account_id,recipient,subject,reset_url,token_hash,expires_at)
                VALUES (?,?,?,?,?,?,(SELECT expires_at FROM password_reset WHERE account_id=?))
                """,UUID.randomUUID().toString(),id,recipient,subject,url,hash(token),id);
        return url;
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public String reset(String token,String next,String confirm) {
        String digest=hash(token);
        var ids=sql.queryForList("SELECT account_id FROM password_reset WHERE token_hash=?",String.class,digest);
        if (ids.isEmpty()) throw invalid();
        String id=ids.getFirst();
        var account=sql.queryForMap("SELECT username,password_hash,status,lock_reason FROM tai_khoan WHERE id=? FOR UPDATE",id);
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
        return (String)account.get("username");
    }

    public List<Map<String,Object>> outbox() {
        if (!demo) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return sql.queryForList("""
                SELECT e.id,e.recipient,e.subject,e.reset_url AS resetUrl,e.created_at AS createdAt,
                       NULLIF(e.expires_at,'9999-12-31 23:59:59') AS expiresAt,
                       (r.token_hash=e.token_hash AND r.used_at IS NULL AND r.expires_at>CURRENT_TIMESTAMP(6)) AS valid
                FROM demo_email_outbox e LEFT JOIN password_reset r ON r.account_id=e.account_id
                ORDER BY e.created_at DESC,e.id DESC LIMIT 100
                """);
    }

    private String hash(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private IllegalStateException invalid() {
        return new IllegalStateException("Liên kết không hợp lệ, đã được dùng hoặc đã hết hạn.");
    }
}

