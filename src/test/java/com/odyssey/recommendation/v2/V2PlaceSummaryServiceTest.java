package com.odyssey.recommendation.v2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.odyssey.global.exception.BusinessException;
import com.odyssey.global.exception.CommonErrorCode;
import com.odyssey.store.StoreNames.Language;
import com.odyssey.store.entity.StoreKind;
import com.odyssey.store.repository.StorePlaceRepository;
import com.odyssey.store.repository.StorePlaceRepository.Place;

/** {@link V2PlaceSummaryService} 가 Gemini 를 부를 장소와, 내보낼 요약을 고르는지 본다. */
class V2PlaceSummaryServiceTest {

	private static final Place PLACE =
		new Place(7, "을지갈매기", 101, StoreKind.BAR, 37.566, 126.991, null, "ChIJ-target");

	private final StorePlaceRepository repository = mock(StorePlaceRepository.class);
	private final GeminiPlaceSummary gemini = mock(GeminiPlaceSummary.class);
	private final V2PlaceSummaryService service = new V2PlaceSummaryService(repository, gemini);

	private static Optional<V2PlaceSummaryResponse> generated(String summary) {
		return Optional.of(new V2PlaceSummaryResponse(summary, List.of()));
	}

	@Test
	@DisplayName("없거나 폐업한 장소 → PLACE_NOT_FOUND 이고 Gemini 를 부르지 않는다")
	void rejectsMissingPlace() {
		// given
		given(repository.findActiveById(7)).willReturn(Optional.empty());

		// when
		BusinessException exception = catchThrowableOfType(BusinessException.class,
			() -> service.summary(7, Language.KO));

		// then
		assertThat(exception.getErrorType()).isEqualTo(CommonErrorCode.PLACE_NOT_FOUND);
		then(gemini).should(never()).summarize(any(), any());
	}

	@Test
	@DisplayName("Google Place ID 가 아직 없는 장소 → Gemini 를 부르지 않고 요약 없음")
	void skipsPlaceWithoutGoogleId() {
		// given
		given(repository.findActiveById(7)).willReturn(Optional.of(
			new Place(7, "을지갈매기", 101, StoreKind.BAR, 37.566, 126.991, null, null)));

		// when
		V2PlaceSummaryResponse result = service.summary(7, Language.KO);

		// then
		assertThat(result).isEqualTo(V2PlaceSummaryResponse.none());
		then(gemini).should(never()).summarize(any(), any());
	}

	@Test
	@DisplayName("일본어 요청에 상호 말고는 일본어가 없는 요약 → 요약 없음")
	void dropsSummaryNotInRequestedLanguage() {
		// given
		given(repository.findActiveById(7)).willReturn(Optional.of(PLACE));
		given(gemini.summarize(PLACE, Language.JA)).willReturn(generated("을지갈매기 갈매기살 전문점"));

		// when & then
		assertThat(service.summary(7, Language.JA)).isEqualTo(V2PlaceSummaryResponse.none());
	}

	@Test
	@DisplayName("요청 언어로 쓴 요약 → 그대로 준다")
	void keepsSummaryInRequestedLanguage() {
		// given
		given(repository.findActiveById(7)).willReturn(Optional.of(PLACE));
		given(gemini.summarize(PLACE, Language.JA)).willReturn(generated("을지갈매기は焼肉の店です。"));

		// when & then
		assertThat(service.summary(7, Language.JA).summary()).isEqualTo("을지갈매기は焼肉の店です。");
	}
}
