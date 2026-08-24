package org.clinic.common.util;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component; // ✅ 正确

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Component
public class JwtUtil {
    @Value("${jwt.secret}")
    private String secret;
    @Value("${jwt.access-expiration}")
    private long accessExpiration;
    @Value("${jwt.refresh-expiration}")
    private long refreshExpiration;

    private SecretKey getKey(){
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
    public String generateAccessToken(Long userId, String role){
        return generate(userId,role,accessExpiration);
    }
    public String generateRefreshToken(Long userId, String role){
        return generate(userId,role,refreshExpiration);
    }
    public String generate(Long userId, String role ,long expireMillis){
        // 1. 定义当前时间
        Instant now = Instant.now();

        return Jwts.builder()
                .subject(userId.toString())
                .claim("role", role)
                // 2. 新版使用 Date.from(now) 替代 new Date()
                .issuedAt(Date.from(now))
                // 3. 过期时间使用 plusSeconds 或者算毫秒数
                .expiration(Date.from(now.plusMillis(expireMillis)))
                .signWith(getKey()) // 注意：0.11.x 的 signWith 传参变了，支持 Key 对象
                .compact();
    }
    public boolean validate(String token){
        try{
            Jwts.parser()
                    .verifyWith(getKey())
                    .build()
                    .parseSignedClaims(token);
            return true;
        }catch (Exception e){
            return false;
        }
    }
    private Claims getClaims(String token){
        return Jwts.parser()
                .verifyWith(getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
    public String getUserId(String token){
        // 因为你在生成时用的是 .subject(...)，所以获取时用 getSubject()
        return getClaims(token).getSubject();
    }
    public String getRole(String token) {
        return getClaims(token).get("role", String.class);
    }

    // ====== ⑤ 剩余有效时间（毫秒） ======
    public long getRemainingMillis(String token) {
        return getClaims(token).getExpiration().getTime() - System.currentTimeMillis();
    }

}
