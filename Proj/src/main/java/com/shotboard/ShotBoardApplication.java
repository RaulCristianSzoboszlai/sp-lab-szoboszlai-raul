package com.shotboard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * ShotBoard - film storyboard planner.
 * Organizes a film as a tree Movie -> Scene -> Shot and computes a production summary.
 */
@SpringBootApplication
public class ShotBoardApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShotBoardApplication.class, args);
    }

    /**
     * Allows CORS requests from any origin to the API (e.g. the UI opened from another origin).
     */
    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/api/**");
            }
        };
    }
}
