package com.ratdotraw.BigSite.auth;

import com.ratdotraw.BigSite.auth.dto.request.AuthDtos;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;

    public AuthController(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    @GetMapping("/")
    public String HelloWorld() {
        return "hello world";
    }

//    @PostMapping("/register")
//    public

    @PostMapping("/login")
    public void login(@RequestBody AuthDtos.LoginRequest loginRequest) {
        Authentication authRequest =
                UsernamePasswordAuthenticationToken.unauthenticated(loginRequest.email(), loginRequest.password());
        System.out.println("authentication attempt with "+ loginRequest.email() +":"+ loginRequest.password());
        Authentication authenticationResponse =
                this.authenticationManager.authenticate(authRequest);
        System.out.println("user atuh " + authenticationResponse.getName());
    }

    @PostMapping("/logout")
    public void Logout(HttpSession session) {
        session.invalidate();
    }
}
