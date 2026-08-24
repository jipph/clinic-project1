package org.clinic.auth.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import org.clinic.auth.service.AuthService;
import org.clinic.common.dto.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    @Autowired
    private AuthService authService;

    @PostMapping("/register")
    public Result<?> register(@RequestBody Map<String,String> body){
        authService.register(
                body.get("phone"),
                body.get("password"),
                body.get("name"),
                body.get("role")
        );
        return Result.ok("注册成功");
    }

    @PostMapping("/login")
    public Result<?> login(@RequestBody Map<String,String> body,
                           HttpServletResponse response){
        Map<String,Object> data = authService.login(
                body.get("phone"),
                body.get("password")
        );
        String refreshToken = (String) data.get("refreshToken");
        Cookie cookie = new Cookie("refreshToken",refreshToken);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(7*24*60*60);
        response.addCookie(cookie);
        data.remove("refreshToken");
        return Result.ok(data);
    }

    @PostMapping("/logout")
    public Result<?> logout(@RequestHeader("Authorization") String authHeader,HttpServletResponse response){
        String token = authHeader.substring(7);
        authService.logout(token);
        Cookie cookie = new Cookie("refreshToken", null);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
        return Result.ok("已登出");
    }
    @PostMapping("/refresh")
    public Result<?> refresh(@CookieValue(value = "refreshToken", required = false) String refreshToken){
        if (refreshToken == null) {
            return Result.fail(401, "未登录");
        }
        return Result.ok(authService.refresh(refreshToken));
    }


}
