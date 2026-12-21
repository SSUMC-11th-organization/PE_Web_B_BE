package com.umc.movie;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 10주차 배포 후 점검 흐름(회원가입 → 로그인 → 내 정보 → 평점 → 즐겨찾기 → 빈 목록·중복)을
 * 실제 API 순서 그대로 한 번에 확인합니다. 배포 서버에서 Swagger/Postman으로 할 점검과 같은 순서예요.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DeploymentFlowTest {

    private static final long MOVIE_ID = 550L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("배포 점검 1~6단계가 순서대로 성공/실패 형식에 맞게 응답한다")
    void deploymentCheckFlow() throws Exception {
        // 1. 회원가입 → 201
        JsonNode signUp = read(postJson("/members", null, Map.of(
                "email", "deploy-check@umc.com",
                "password", "Deploy123!",
                "nickname", "배포점검"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("COMMON201")));
        long memberId = signUp.at("/result/memberId").asLong();

        // 2. 로그인 → 200 + 토큰
        JsonNode login = read(postJson("/auth/login", null, Map.of(
                "email", "deploy-check@umc.com",
                "password", "Deploy123!"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON200")));
        String bearer = "Bearer " + login.at("/result/accessToken").asText();

        // 3. 토큰 없이 내 정보 → 401, 토큰을 넣으면 → 200
        mockMvc.perform(get("/members/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("AUTH401_2"))
                .andExpect(jsonPath("$.result").value(nullValue()));
        mockMvc.perform(get("/members/me").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.nickname").value("배포점검"));

        // 6-1. 빈 목록도 성공 형식으로 내려온다
        mockMvc.perform(get("/favorites").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.result").value(empty()));

        // 4. 평점 등록(요청에 memberId 없음) → 공개 조회에서 보인다
        postJson("/ratings", bearer, Map.of("movieId", MOVIE_ID, "score", 5, "comment", "배포 점검"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result.movieId").value(MOVIE_ID));
        // 5주차 공개 API라 ApiResponse로 감싸지 않은 배열을 그대로 응답합니다.
        mockMvc.perform(get("/members/{memberId}/ratings", memberId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].movieId").value(MOVIE_ID))
                .andExpect(jsonPath("$[0].score").value(5));

        // 5. 즐겨찾기 등록 → 여부 조회 / 목록 조회
        postJson("/favorites", bearer, Map.of("movieId", MOVIE_ID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("COMMON201"));
        mockMvc.perform(get("/favorites/{movieId}", MOVIE_ID).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.isFavorite").value(true));
        mockMvc.perform(get("/favorites").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0].movieId").value(MOVIE_ID));

        // 6-2. 중복 등록은 실패 형식(isSuccess=false, code, message, result=null)으로 내려온다
        postJson("/favorites", bearer, Map.of("movieId", MOVIE_ID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("FAVORITE409_1"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.result").value(nullValue()));
        postJson("/ratings", bearer, Map.of("movieId", MOVIE_ID, "score", 3))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("RATING409_1"));
    }

    private ResultActions postJson(String path, String bearer, Map<String, ?> body) throws Exception {
        var request = post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (bearer != null) {
            request.header(HttpHeaders.AUTHORIZATION, bearer);
        }
        return mockMvc.perform(request);
    }

    private JsonNode read(ResultActions actions) throws Exception {
        return objectMapper.readTree(actions.andReturn().getResponse().getContentAsString());
    }
}
