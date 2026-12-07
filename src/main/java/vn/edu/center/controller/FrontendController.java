package vn.edu.center.controller;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@Profile("production")
public class FrontendController {
    public static final String[] ROUTES = {
            "/tai-khoan", "/tai-khoan/**",
            "/giang-vien", "/giang-vien/**",
            "/dao-tao", "/dao-tao/**",
            "/ke-toan", "/ke-toan/**",
            "/quan-tri", "/quan-tri/**"
    };

    @GetMapping({"/tai-khoan", "/tai-khoan/**", "/giang-vien", "/giang-vien/**",
            "/dao-tao", "/dao-tao/**", "/ke-toan", "/ke-toan/**", "/quan-tri", "/quan-tri/**"})
    public String portal() {
        return "forward:/index.html";
    }
}
