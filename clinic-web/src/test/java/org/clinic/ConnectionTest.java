package org.clinic;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import javax.sql.DataSource;
import java.sql.Connection;

/**
 * 验证 MySQL 和 Redis 连接是否正常
 */
@SpringBootTest
class ConnectionTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Test
    void testMySQLConnection() throws Exception {
        Connection conn = dataSource.getConnection();
        System.out.println("MySQL 连接成功！数据库: " + conn.getCatalog());
        conn.close();
    }

    @Test
    void testRedisConnection() {
        ValueOperations<String, Object> ops = redisTemplate.opsForValue();
        ops.set("test:ping", "pong");
        String result = (String) ops.get("test:ping");
        System.out.println("Redis 连接成功！PING → " + result);
        redisTemplate.delete("test:ping");
    }
}
