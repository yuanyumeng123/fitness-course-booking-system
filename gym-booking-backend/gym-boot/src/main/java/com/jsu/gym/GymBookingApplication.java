package com.jsu.gym;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 基于推荐算法的健身课程预订系统 - 后端启动类
 *
 * @author 龙泽浩 2023400755
 */
@EnableAsync
@EnableScheduling
@MapperScan("com.jsu.gym.mapper")
@SpringBootApplication
public class GymBookingApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext ctx = SpringApplication.run(GymBookingApplication.class, args);
        String port = ctx.getEnvironment().getProperty("server.port", "8080");
        System.out.println("================================================================");
        System.out.println("  健身课程预订系统后端启动成功");
        System.out.println("  接口文档: http://localhost:" + port + "/doc.html");
        System.out.println("================================================================");
    }
}