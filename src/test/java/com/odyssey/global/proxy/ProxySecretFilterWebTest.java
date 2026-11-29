package com.odyssey.global.proxy;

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

import com.odyssey.recommendation.v2.V2MetaController;
import com.odyssey.recommendation.v2.V2MetaService;

/** 비밀값을 켠 서버에서 필터가 실제 요청 흐름에 걸려 있는지 확인한다. */
@WebMvcTest(V2MetaController.class)
@TestPropertySource(properties = "odyssey.proxy.secret=test-proxy-secret")
class ProxySecretFilterWebTest {

	private static final String URL = "/api/v2/meta";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private V2MetaService service;

	@Test
	@DisplayName("비밀 헤더 없이 BE 를 바로 부른다 → 403 과 FORBIDDEN 오류를 준다")
	void directCallIsRejected() throws Exception {
		mockMvc.perform(get(URL))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.success").value(false))
			.andExpect(jsonPath("$.data").isEmpty())
			.andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
	}

	@Test
	@DisplayName("프록시의 비밀 헤더를 붙여 부른다 → 200 이다")
	void proxyCallPasses() throws Exception {
		mockMvc.perform(get(URL).header(ProxySecretFilter.HEADER, "test-proxy-secret"))
			.andExpect(status().isOk());
	}
}
