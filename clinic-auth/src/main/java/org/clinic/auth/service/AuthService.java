package org.clinic.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.clinic.auth.entity.User;
import org.clinic.auth.mapper.UserMapper;
import org.clinic.common.exception.BizException;
import org.clinic.common.util.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class AuthService {
    @Autowired
    private UserMapper userMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private RedisTemplate<String,Object> redisTemplate;

    public void register(String phone,String password,String name,String role){
        User exist = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(
                        User::getPhone,phone));
        if(exist != null){
            throw new BizException("手机已注册");
        }
        User user = new User();
        user.setPhone(phone);
        user.setPassword(passwordEncoder.encode(password));
        user.setName(name);
        user.setRole(role != null ? role:"DOCTOR");
        userMapper.insert(user);
    }
    //登录
    public Map<String,Object> login(String phone,String password){
        String limitkey = "login:limit:"+phone;
        Object countObj = redisTemplate.opsForValue().get(limitkey);
        int count = countObj == null ? 0:Integer.parseInt(countObj.toString());
        if(count>=5){
            throw new BizException("登录过于频繁请稍后重试");
        }
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(
                        User::getPhone,phone
                ));
        if(user == null){
            redisTemplate.opsForValue().increment(limitkey);
            redisTemplate.expire(limitkey,10,TimeUnit.MINUTES);
            throw new BizException("手机号或密码错误");
        }
        if(!passwordEncoder.matches(password, user.getPassword())){
            redisTemplate.opsForValue().increment(limitkey);
            redisTemplate.expire(limitkey,10,TimeUnit.MINUTES);
            throw new BizException("手机号或密码错误");
        }
        redisTemplate.delete(limitkey);
        String accessToken = jwtUtil.generateAccessToken(user.getId(),user.getRole());
        String refreshToken = jwtUtil.generateRefreshToken(user.getId(),user.getRole());
        redisTemplate.opsForValue().set("token:access:"+user.getId(),accessToken,30,TimeUnit.MINUTES);
        redisTemplate.opsForValue().set("token:refresh:"+user.getId(),refreshToken,7,TimeUnit.DAYS);
        Map<String,Object> result = new HashMap<>();
        result.put("accessToken",accessToken);
        result.put("refreshToken",refreshToken);
        result.put("userId",user.getId());
        result.put("role",user.getRole());
        result.put("name",user.getName());
        return result;
    }
    public void logout(String token){
        long remaining = jwtUtil.getRemainingMillis(token);
        if(remaining>0){
            redisTemplate.opsForValue().set("blacklist:"+token,"1",remaining,TimeUnit.MILLISECONDS);
        }
        String userId = jwtUtil.getUserId(token);
        redisTemplate.delete("token:access:"+userId);
        redisTemplate.delete("token:refresh:"+userId);
    }
    public Map<String,Object> refresh(String refreshToken){
        if(!jwtUtil.validate(refreshToken)){
            throw new BizException("登录已过期,请重新登陆");
        }
        String userId = jwtUtil.getUserId(refreshToken);
        String role = jwtUtil.getRole(refreshToken);

        Object stored = redisTemplate.opsForValue().get("token:refresh:"+userId);
        if(stored == null || !stored.toString().equals(refreshToken)){
            throw new BizException("登录已过期,请重新登录");
        }
        String newAccessToken = jwtUtil.generateAccessToken(Long.valueOf(userId),role);
        redisTemplate.opsForValue().set("token:access:"+userId,newAccessToken,30,TimeUnit.MINUTES);
        Map<String,Object> result = new HashMap<>();
        result.put("accessToken",newAccessToken);
        result.put("userId",Long.valueOf(userId));
        result.put("role",role);
        return result;
    }

}
