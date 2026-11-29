package com.odyssey.recommendation.v2;

import java.util.Set;

import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.odyssey.global.exception.BusinessException;
import com.odyssey.global.exception.CommonErrorCode;
import com.odyssey.global.response.ApiResult;
import com.odyssey.store.StoreNames.Language;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@Tag(name = "v2 · 장소 AI 요약")
public class V2PlaceSummaryController {

	static final String PATH = "/api/v2/places/{id}/summary";

	private final V2PlaceSummaryService service;

	public V2PlaceSummaryController(V2PlaceSummaryService service) {
		this.service = service;
	}

	@GetMapping(PATH)
	@Operation(summary = "장소 AI 요약", description = """
		Gemini 가 Google 지도에서 확인한 이 매장의 요약(두 문장 이내)과 근거 링크를 줍니다.
		요청마다 새로 만들고 저장하지 않아서 수 초 걸립니다. 화면은 요약 칸만 따로 기다리면 됩니다.

		**요약이 없을 때**: Google 장소 ID 가 아직 없거나, Gemini 가 이 매장을 특정하지 못했거나,
		요청 언어로 쓰지 않았으면 200 에 `summary: null`, `sources: []` 입니다.

		**sources**: Google 지도 표시 조건이라 요약과 함께 링크로 보여 줘야 합니다.
		""")
	@ApiResponse(responseCode = "200", description = "요약 조회 성공. 요약이 없으면 summary 가 null",
		useReturnTypeSchema = true)
	@ApiResponse(responseCode = "400", description = "INVALID_INPUT: 0 이하의 id, 잘못된 lang 또는 지원하지 않는 쿼리 파라미터",
		content = @Content(schema = @Schema(implementation = ApiResult.class)))
	@ApiResponse(responseCode = "404", description = "PLACE_NOT_FOUND: 없는 번호이거나 폐업한 매장",
		content = @Content(schema = @Schema(implementation = ApiResult.class)))
	@ApiResponse(responseCode = "429", description = "TOO_MANY_REQUESTS: 요청 한도 초과. "
		+ "Retry-After(초) 뒤에 다시 시도한다. Gemini 는 부르지 않는다",
		content = @Content(schema = @Schema(implementation = ApiResult.class)))
	@ApiResponse(responseCode = "502", description = "SUMMARY_UNAVAILABLE: Gemini 키가 없거나 호출이 실패했거나 생성이 끝나지 않음. "
		+ "화면은 요약 칸만 비운다",
		content = @Content(schema = @Schema(implementation = ApiResult.class),
			examples = @ExampleObject(value = """
				{"success":false,"data":null,"error":{"code":"SUMMARY_UNAVAILABLE",
				"message":"지금은 AI 요약을 만들 수 없습니다."}}
				""")))
	@ApiResponse(responseCode = "503", description = "DATA_UNAVAILABLE: DB 조회 실패",
		content = @Content(schema = @Schema(implementation = ApiResult.class),
			examples = @ExampleObject(value = V2ApiDocs.DATA_UNAVAILABLE_EXAMPLE)))
	@ApiResponse(responseCode = "500", description = V2ApiDocs.INTERNAL_ERROR,
		content = @Content(schema = @Schema(implementation = ApiResult.class),
			examples = @ExampleObject(value = V2ApiDocs.INTERNAL_ERROR_EXAMPLE)))
	public ApiResult<V2PlaceSummaryResponse> summary(
		@Parameter(description = "매장 번호. 추천 목록의 items[].id입니다.", example = "1557")
		@PathVariable long id,
		@Parameter(description = "요약 언어. ko(기본), en, zh(간체 중국어), ja.", example = "ko")
		@RequestParam(required = false) String lang,
		@Parameter(hidden = true) @RequestParam MultiValueMap<String, String> params) {
		V2RequestParams.check(params, Set.of("lang"));
		Language language = V2RequestParams.displayLanguage(lang);
		if (id <= 0) {
			throw new BusinessException(CommonErrorCode.INVALID_INPUT, "id는 양의 정수입니다.");
		}
		return ApiResult.ok(service.summary(id, language));
	}
}
