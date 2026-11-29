package com.odyssey.recommendation.v2;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.odyssey.global.exception.BusinessException;
import com.odyssey.global.exception.CommonErrorCode;
import com.odyssey.recommendation.v2.V2PlaceSummaryResponse.Source;
import com.odyssey.store.StoreNames.Language;

/** {@link V2PlaceSummaryController} 의 웹 계층 테스트. 서비스는 가짜라서 응답 모양과 요청 검증만 본다. */
@WebMvcTest(V2PlaceSummaryController.class)
class V2PlaceSummaryControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private V2PlaceSummaryService service;

	@Test
	@DisplayName("요약이 있다 → 200 과 요약·출처 링크")
	void returnsSummaryWithSources() throws Exception {
		// given
		given(service.summary(7, Language.JA)).willReturn(new V2PlaceSummaryResponse("焼肉の店です。",
			List.of(new Source("을지갈매기", "https://maps.google.com/?cid=1"))));

		// when & then
		mockMvc.perform(get("/api/v2/places/7/summary").param("lang", "ja"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.summary").value("焼肉の店です。"))
			.andExpect(jsonPath("$.data.sources[0].url").value("https://maps.google.com/?cid=1"));
	}

	@Test
	@DisplayName("lang 없이 요청했고 요약을 못 만들었다 → 200 과 summary null, 빈 sources")
	void returnsEmptySummaryInKoreanByDefault() throws Exception {
		// given
		given(service.summary(7, Language.KO)).willReturn(V2PlaceSummaryResponse.none());

		// when & then
		mockMvc.perform(get("/api/v2/places/7/summary"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.summary").doesNotExist())
			.andExpect(jsonPath("$.data.sources").isEmpty());
	}

	@Test
	@DisplayName("Gemini 호출 실패 → 502 SUMMARY_UNAVAILABLE")
	void returnsBadGatewayWhenGeminiFails() throws Exception {
		// given
		given(service.summary(7, Language.KO)).willThrow(new BusinessException(
			CommonErrorCode.SUMMARY_UNAVAILABLE, "지금은 AI 요약을 만들 수 없습니다."));

		// when & then
		mockMvc.perform(get("/api/v2/places/7/summary"))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.error.code").value("SUMMARY_UNAVAILABLE"))
			.andExpect(jsonPath("$.error.message").value("지금은 AI 요약을 만들 수 없습니다."));
	}

	@Test
	@DisplayName("0 이하의 id → 400 INVALID_INPUT 이고 서비스를 부르지 않는다")
	void rejectsNonPositiveId() throws Exception {
		// when & then
		mockMvc.perform(get("/api/v2/places/0/summary"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
			.andExpect(jsonPath("$.error.message").value("id는 양의 정수입니다."));
		then(service).should(never()).summary(anyLong(), any());
	}
}
