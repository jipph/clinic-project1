package org.clinic.common.config;


import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.clinic.common.annotation.RequireRole;
import org.clinic.common.util.JwtUtil;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

@RequiredArgsConstructor
@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final RedisTemplate<String,Object> redisTemplate;
    private final JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 跨域预检请求直接放行，不走 Token 校验
        if ("OPTIONS".equals(request.getMethod())) {
            return true;
        }
        String authHeader = request.getHeader("Authorization");
        if(authHeader == null || !authHeader.startsWith("Bearer ")) {
            writeError(response, 401, "未登录");
            return false;
        }
        String token = authHeader.substring(7);
        Object blacklisted = redisTemplate.opsForValue().get("blacklist:"+token);
        if(blacklisted != null){
            writeError(response,401,"Token已失效");
            return false;
        }
        if(!jwtUtil.validate(token)){
            writeError(response,401,"Token无效或已经过期");
            return false;
        }

        if(handler instanceof HandlerMethod method){
            // 先读方法上的注解，没有就读类上的注解
            RequireRole requireRole = method.getMethodAnnotation(RequireRole.class);
            if(requireRole == null){
                requireRole = method.getBeanType().getAnnotation(RequireRole.class);
            }
            if(requireRole != null){
                String role = jwtUtil.getRole(token);
                boolean allowed = Arrays.asList(requireRole.value()).contains(role);
                if(!allowed){
                    writeError(response,403,"无权限访问");
                    return false;
                }
            }
        }
        return true;
    }
    private void writeError(HttpServletResponse response, int code, String msg){
        response.setStatus(code);
        response.setContentType("application/json;charset=UTF-8");
        try {
            response.getWriter().write("{\"code\":" + code + ",\"message\":\"" + msg + "\"}");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
