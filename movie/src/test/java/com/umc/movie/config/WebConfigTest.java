package com.umc.movie.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CORS 허용 목록과 인터셉터 예외 경로를 확인합니다.
 * 운영처럼 "로컬 주소 + FRONTEND_ORIGIN 환경변수" 형태의 값을 넣고, 끝의 빈 값과 공백도 함께 줍니다.
 */
@SpringBootTest(properties = "cors.allowed-origins=http://localhost:5173, https://front.example.com,")
@AutoConfigureMockMvc
@Transactional
class WebConfigTest {

    private static final String DEPLOYED_FRONT = "https://front.example.com";
    private static final String LOCAL_FRONT = "http://localhost:5173";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("배포한 프론트 출처의 사전 요청(preflight)은 토큰 없이도 허용된다")
    void preflightFromDeployedFront() throws Exception {
        mockMvc.perform(options("/favorites")
                        .header(HttpHeaders.ORIGIN, DEPLOYED_FRONT)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, DEPLOYED_FRONT));
    }

    @Test
    @DisplayName("로컬 개발 주소도 계속 허용된다")
    void localFrontStillAllowed() throws Exception {
        mockMvc.perform(get("/members/nickname/아무개").header(HttpHeaders.ORIGIN, LOCAL_FRONT))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, LOCAL_FRONT));
    }

    @Test
    @DisplayName("목록에 없는 출처의 사전 요청은 거절된다")
    void preflightFromUnknownOriginRejected() throws Exception {
        mockMvc.perform(options("/favorites")
                        .header(HttpHeaders.ORIGIN, "https://evil.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    @DisplayName("기존 공개 경로와 Swagger 경로는 토큰 없이 열려 있다")
    void publicPathsStayOpen() throws Exception {
        mockMvc.perform(get("/members/nickname/아무개")).andExpect(status().isOk());
        mockMvc.perform(get("/members/email/someone@umc.com")).andExpect(status().isOk());
        // 없는 회원이라 404지만, 인터셉터가 막았다면 401이 나옵니다.
        mockMvc.perform(get("/members/999999/ratings"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBER404_1"));
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("토큰이 필요한 경로는 그대로 401로 잠겨 있다")
    void protectedPathsStayLocked() throws Exception {
        for (String path : new String[]{"/members/me", "/favorites", "/favorites/550"}) {
            mockMvc.perform(get(path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH401_2"));
        }
    }
}
