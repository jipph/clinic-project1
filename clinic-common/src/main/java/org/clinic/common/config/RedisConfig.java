package org.clinic.common.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis自定义配置类
 * 解决Spring默认RedisTemplate使用JDK序列化产生二进制乱码的问题
 * 将key序列化为字符串，value序列为可读JSON，方便redis客户端查看数据
 */
@Configuration // 标记为配置类，Spring项目启动时自动加载该类
public class RedisConfig {

    /**
     * 自定义RedisTemplate，交给Spring容器管理
     * @param factory Redis连接工厂，Spring自动注入，读取yml配置的redis地址、密码等信息，负责建立redis连接
     * @return 配置完成的RedisTemplate对象，业务代码可以@Autowired直接注入使用
     */
    @Bean // 将该方法返回的对象注册到Spring IOC容器中
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {

        // 实例化RedisTemplate对象，这是我们操作redis的核心模板类
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        // 设置连接工厂，让template知道如何连接Redis服务
        template.setConnectionFactory(factory);

        // -------------------------- Key序列化配置 --------------------------
        // 字符串序列化器：直接把java字符串原样存储，不会生成二进制乱码
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        // 设置普通key的序列化器，redis中的key就为明文字符串
        template.setKeySerializer(stringSerializer);
        // 设置Hash数据结构里面field(字段名)的序列化器，hash的field也使用明文
        template.setHashKeySerializer(stringSerializer);


        // -------------------------- Value JSON序列化配置 --------------------------
        // ObjectMapper是Jackson的核心工具类，负责Java对象和JSON字符串互相转换
        ObjectMapper om = new ObjectMapper();
        // 设置可见性：所有访问权限的字段（private、protected、public）全部参与序列化，私有属性也不会丢失
        om.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        // 开启默认类型推断，序列化JSON时额外写入@class字段，保存Java类全限定名
        // 作用：从redis读取JSON时，Jackson知道要还原成哪个实体类，避免读取出来变成LinkedHashMap
        om.activateDefaultTyping(LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL);
        // 支持 LocalDateTime 序列化/反序列化
        om.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

        // 创建Jackson JSON序列化器，Spring‑Data‑Redis3.x版本，ObjectMapper必须通过构造方法传入
        // 废弃旧写法：jsonSerializer.setObjectMapper(om);
        Jackson2JsonRedisSerializer<Object> jsonSerializer =
                new Jackson2JsonRedisSerializer<>(om, Object.class);

        // 设置普通k‑v结构的value使用JSON序列化，Java对象存为JSON字符串
        template.setValueSerializer(jsonSerializer);
        // 设置Hash数据结构里面value的序列化器，hash存对象也转为JSON
        template.setHashValueSerializer(jsonSerializer);

        // 执行模板初始化，使上面所有序列化配置生效；新版本可省略，保留也无问题
        template.afterPropertiesSet();

        // 返回配置完毕的RedisTemplate实例，存入Spring容器
        return template;
    }
}
