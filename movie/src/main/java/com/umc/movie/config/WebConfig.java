package com.umc.movie.config;

import com.umc.movie.interceptor.AuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    // 허용할 프론트 주소 목록입니다. application.yml에서 읽고, 운영 주소는 환경변수 FRONTEND_ORIGIN으로 더합니다.
    // (테스트 설정에는 이 값이 없어서 기본값으로 로컬 주소 두 개를 둡니다)
    @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:3000}")
    private String[] allowedOrigins;

    // 5주차에서 작성한 CORS 설정입니다. 브라우저 사전 요청을 위해 OPTIONS만 추가했습니다.
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = Arrays.stream(allowedOrigins)
                .map(String::trim)
                .filter(origin -> !origin.isEmpty()) // FRONTEND_ORIGIN이 비어 있으면 빈 값은 빼요
                .toArray(String[]::new);
        registry.addMapping("/**") // 모든 경로에 대해
                .allowedOrigins(origins) // 이 출처에서 오는 요청만 허용 (5173: Vite UMCine, 3000: Next.js UMCine, 운영 프론트 주소)
                .allowedMethods("GET", "POST", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                // 일단 모든 경로를 잠그고
                .addPathPatterns("/**")
                // 로그인 없이도 써야 하는 경로만 예외로 열어줍니다
                .excludePathPatterns(
                        "/auth/**",              // 로그인
                        "/members",              // 회원가입 (POST /members)
                        "/members/nickname/**",  // 닉네임 중복 체크
                        "/members/email/**",     // 이메일 중복 체크
                        "/members/*/ratings",    // 유저별 평점 조회 (누구나 볼 수 있는 목록)
                        "/error",                // 스프링이 내부적으로 쓰는 경로
                        "/swagger-ui.html",      // Swagger 화면 진입 주소
                        "/swagger-ui/**",        // Swagger 화면에 필요한 파일들
                        "/v3/api-docs/**"        // Swagger가 읽어 가는 API 문서(JSON)
                );
    }
}