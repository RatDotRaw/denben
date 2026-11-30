package com.ratdotraw.BigSite.auth;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    @GetMapping("/")
    public String HelloWorld() {
        return "hello world";
    }

//    @PostMapping("/register")
//    public

//    @PostMapping("/login")
//    public

    @PostMapping("/logout")
    public void Logout(HttpSession session) {
        session.invalidate();
    }
}
