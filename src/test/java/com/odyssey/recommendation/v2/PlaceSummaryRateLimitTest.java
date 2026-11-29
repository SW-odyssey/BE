package com.odyssey.recommendation.v2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockingDetails;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 요약 API 에 요청 한도가 걸리는지 본다. 한도 계산과 429 형식은 {@link CourseRateLimitTest} 와
 * RequestRateLimiterTest 가 보므로, 여기서는 경로 연결만 확인한다. 클라이언트당 2번으로 줄여 둔다.
 */
@WebMvcTest(V2PlaceSummaryController.class)
@TestPropertySource(properties = {
	"rate-limit.summary.enabled=true",
	"rate-limit.summary.client-burst=2",
	"rate-limit.summary.client-per-minute=1"
})
class PlaceSummaryRateLimitTest {

	@Autowired
	private MockMvc mvc;
	@MockitoBean
	private V2PlaceSummaryService service;

	private ResultActions call() throws Exception {
		return mvc.perform(get("/api/v2/places/7/summary").with(request -> {
			request.setRemoteAddr("10.0.0.1");
			return request;
		}));
	}

	@Test
	@DisplayName("한 클라이언트가 요약 한도를 넘기면 429 로 거절하고 Gemini 를 부르는 서비스까지 가지 않는다")
	void deniesClientOverLimit() throws Exception {
		// given: 한도 2번
		call().andExpect(status().isOk());
		call().andExpect(status().isOk());

		// when & then
		call()
			.andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("TOO_MANY_REQUESTS"));
		assertThat(mockingDetails(service).getInvocations()).hasSize(2);
	}
}
