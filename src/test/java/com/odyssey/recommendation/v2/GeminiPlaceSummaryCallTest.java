package com.odyssey.recommendation.v2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.odyssey.global.exception.BusinessException;
import com.odyssey.global.exception.CommonErrorCode;
import com.odyssey.store.StoreNames.Language;
import com.odyssey.store.entity.StoreKind;
import com.odyssey.store.repository.StorePlaceRepository.Place;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/**
 * {@link GeminiPlaceSummary#summarize} 가 보내는 요청과, Gemini 응답·실패를 어떻게 바꾸는지 본다.
 * 응답에서 요약을 고르는 규칙은 {@link GeminiPlaceSummaryTest} 가 본다. Gemini 대신 로컬 서버를 부른다.
 */
class GeminiPlaceSummaryCallTest {

	private static final Place PLACE =
		new Place(1, "을지갈매기", 101, StoreKind.BAR, 37.566, 126.991, null, "ChIJ-target");
	private static final String GROUNDED = """
		{"status":"completed","steps":[{"type":"model_output","content":[{"type":"text",
		"text":"갈매기살 전문점입니다.","annotations":[{"type":"place_citation",
		"place_id":"places/ChIJ-target","name":"을지갈매기","url":"https://maps.google.com/?cid=1"}]}]}]}""";
	private static final String REGION_BLOCKED = """
		{"error":{"code":400,"message":"User location is not supported for the API use.",
		"status":"FAILED_PRECONDITION"}}""";

	private final List<String> requestBodies = new CopyOnWriteArrayList<>();
	private HttpServer server;
	private int status;
	private String body;
	private String receivedKey;

	@BeforeEach
	void startServer() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			receivedKey = exchange.getRequestHeaders().getFirst("X-Goog-Api-Key");
			requestBodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
			exchange.sendResponseHeaders(status, bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		server.start();
	}

	@AfterEach
	void stopServer() {
		server.stop(0);
	}

	private Optional<V2PlaceSummaryResponse> summarize(String key, int responseStatus, String responseBody) {
		status = responseStatus;
		body = responseBody;
		GeminiPlaceSummary gemini = new GeminiPlaceSummary(JsonMapper.builder().build(), key,
			"http://127.0.0.1:" + server.getAddress().getPort());
		return gemini.summarize(PLACE, Language.JA);
	}

	@Test
	@DisplayName("이 매장을 인용한 그라운딩 응답 → 요약을 준다")
	void returnsGroundedSummary() {
		// when
		Optional<V2PlaceSummaryResponse> result = summarize("key", 200, GROUNDED);

		// then
		assertThat(result).map(V2PlaceSummaryResponse::summary).contains("갈매기살 전문점입니다.");
	}

	@Test
	@DisplayName("요약을 요청한다 → 서버 키, 매장 좌표의 지도 도구, 요청 언어를 보낸다")
	void sendsKeyMapsToolAndLanguage() {
		// when
		summarize("key", 200, GROUNDED);

		// then
		assertThat(receivedKey).isEqualTo("key");
		assertThat(requestBodies).singleElement().asString()
			.contains("\"tools\":[{\"type\":\"google_maps\",\"latitude\":37.566,\"longitude\":126.991}]")
			.contains("\"generation_config\":{\"thinking_level\":\"minimal\"}")
			.contains("Respond only in Japanese.");
	}

	@Test
	@DisplayName("Gemini 가 지역 제한으로 거부했다 → SUMMARY_UNAVAILABLE")
	void failsWhenRegionRestricted() {
		// when
		BusinessException exception = catchThrowableOfType(BusinessException.class,
			() -> summarize("key", 400, REGION_BLOCKED));

		// then
		assertThat(exception.getErrorType()).isEqualTo(CommonErrorCode.SUMMARY_UNAVAILABLE);
	}

	@Test
	@DisplayName("키가 없다 → Gemini 를 부르지 않고 SUMMARY_UNAVAILABLE")
	void failsWithoutCallingWhenKeyMissing() {
		// when
		BusinessException exception = catchThrowableOfType(BusinessException.class,
			() -> summarize(" ", 200, GROUNDED));

		// then
		assertThat(exception.getErrorType()).isEqualTo(CommonErrorCode.SUMMARY_UNAVAILABLE);
		assertThat(requestBodies).isEmpty();
	}
}
