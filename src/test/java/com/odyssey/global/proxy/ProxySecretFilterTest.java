package com.odyssey.global.proxy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class ProxySecretFilterTest {

	private static final String SECRET = "s3cret-value-123";
	private static final String FORBIDDEN_BODY =
		"{\"success\":false,\"data\":null,\"error\":{\"code\":\"FORBIDDEN\",\"message\":\"허용되지 않은 호출입니다.\"}}";

	private record Outcome(MockHttpServletResponse response, boolean reachedController) {
	}

	private static Outcome call(String configuredSecret, String path, String sentHeader) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
		if (sentHeader != null) {
			request.addHeader(ProxySecretFilter.HEADER, sentHeader);
		}
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		new ProxySecretFilter(configuredSecret).doFilter(request, response, chain);

		return new Outcome(response, chain.getRequest() != null);
	}

	@Test
	@DisplayName("비밀값이 비어 있다 → 헤더 없이도 통과한다")
	void emptySecretTurnsCheckOff() throws Exception {
		Outcome outcome = call("", "/api/v2/meta", null);

		assertThat(outcome.reachedController()).isTrue();
		assertThat(outcome.response().getStatus()).isEqualTo(200);
	}

	@Test
	@DisplayName("비밀값이 공백뿐이다 → 비어 있는 것으로 보고 검사하지 않는다")
	void blankSecretTurnsCheckOff() throws Exception {
		Outcome outcome = call("   ", "/api/v2/meta", null);

		assertThat(outcome.reachedController()).isTrue();
	}

	@Test
	@DisplayName("헤더 값이 비밀값과 같다 → 통과한다")
	void matchingHeaderPasses() throws Exception {
		Outcome outcome = call(SECRET, "/api/v2/meta", SECRET);

		assertThat(outcome.reachedController()).isTrue();
		assertThat(outcome.response().getStatus()).isEqualTo(200);
	}

	@Test
	@DisplayName("설정값 앞뒤의 공백과 줄바꿈은 무시한다 → 환경변수에 붙은 줄바꿈 때문에 막히지 않는다")
	void surroundingWhitespaceInConfigIsIgnored() throws Exception {
		Outcome outcome = call("  " + SECRET + "\n", "/api/v2/meta", SECRET);

		assertThat(outcome.reachedController()).isTrue();
	}

	@Test
	@DisplayName("헤더가 없다 → 403 과 공통 오류 형식으로 막고 컨트롤러까지 가지 않는다")
	void missingHeaderIsRejected() throws Exception {
		Outcome outcome = call(SECRET, "/api/v2/meta", null);

		assertThat(outcome.reachedController()).isFalse();
		assertThat(outcome.response().getStatus()).isEqualTo(403);
		assertThat(outcome.response().getContentType()).startsWith("application/json");
		assertThat(outcome.response().getContentAsString()).isEqualTo(FORBIDDEN_BODY);
	}

	@ParameterizedTest(name = "보낸 값 {0}")
	@ValueSource(strings = {"wrong-secret", "s3cret-value-12", "s3cret-value-1234", "S3CRET-VALUE-123", ""})
	@DisplayName("헤더 값이 다르다 → 비밀값의 앞부분이나 뒤에 글자를 덧붙인 값, 대소문자만 다른 값도 403 이다")
	void differentHeaderIsRejected(String sent) throws Exception {
		Outcome outcome = call(SECRET, "/api/v2/meta", sent);

		assertThat(outcome.reachedController()).isFalse();
		assertThat(outcome.response().getStatus()).isEqualTo(403);
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = {"/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"})
	@DisplayName("헬스체크 경로 → 헤더 없이도 통과한다")
	void healthCheckIsOpen(String path) throws Exception {
		Outcome outcome = call(SECRET, path, null);

		assertThat(outcome.reachedController()).isTrue();
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = {"/api/v2/recommendations", "/actuator/info", "/actuator/healthz",
		"/swagger-ui.html", "/v3/api-docs"})
	@DisplayName("헬스체크가 아닌 경로 → Swagger 와 actuator/info 도 헤더가 없으면 403 이다")
	void everyOtherPathNeedsHeader(String path) throws Exception {
		Outcome outcome = call(SECRET, path, null);

		assertThat(outcome.reachedController()).isFalse();
		assertThat(outcome.response().getStatus()).isEqualTo(403);
	}
}
