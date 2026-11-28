package com.odyssey.recommendation.v2;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.odyssey.recommendation.v2.GeminiPlaceSummary.Citation;
import com.odyssey.recommendation.v2.GeminiPlaceSummary.Content;
import com.odyssey.recommendation.v2.GeminiPlaceSummary.Interaction;
import com.odyssey.recommendation.v2.GeminiPlaceSummary.Step;
import com.odyssey.recommendation.v2.V2PlaceSummaryResponse.Source;

/** {@link GeminiPlaceSummary#groundedSummary} 가 이 매장 근거가 있는 요약만 남기는지 본다. */
class GeminiPlaceSummaryTest {

	private static final String PLACE_ID = "ChIJ-target";
	private static final Citation TARGET =
		new Citation("place_citation", "places/" + PLACE_ID, "을지갈매기", "https://maps.google.com/?cid=1");

	private static Interaction completed(String text, Citation... citations) {
		return new Interaction("completed",
			List.of(new Step("model_output", List.of(new Content("text", text, List.of(citations))))));
	}

	@Test
	@DisplayName("이 매장 인용이 있다 → 요약과 겹치지 않는 출처를 준다")
	void keepsSummaryCitingThisPlace() {
		// when
		Optional<V2PlaceSummaryResponse> result =
			GeminiPlaceSummary.groundedSummary(completed("갈매기살 전문점입니다.", TARGET, TARGET), PLACE_ID);

		// then
		assertThat(result).contains(new V2PlaceSummaryResponse("갈매기살 전문점입니다.",
			List.of(new Source("을지갈매기", "https://maps.google.com/?cid=1"))));
	}

	@Test
	@DisplayName("다른 매장만 인용했다 → 요약을 버린다")
	void dropsSummaryCitingOtherPlaceOnly() {
		// given
		Citation other = new Citation("place_citation", "places/ChIJ-other", "옆집", "https://maps.google.com/?cid=2");

		// when & then
		assertThat(GeminiPlaceSummary.groundedSummary(completed("옆집 이야기입니다.", other), PLACE_ID)).isEmpty();
	}

	@Test
	@DisplayName("https 가 아닌 출처가 섞였다 → 요약을 버린다")
	void dropsSummaryWithInsecureSource() {
		// given
		Citation insecure = new Citation("place_citation", PLACE_ID, "을지갈매기", "http://maps.google.com/?cid=1");

		// when & then
		assertThat(GeminiPlaceSummary.groundedSummary(completed("요약입니다.", TARGET, insecure), PLACE_ID)).isEmpty();
	}

	@Test
	@DisplayName("생성이 끝나지 않았다 → 요약을 버린다")
	void dropsIncompleteInteraction() {
		// given
		Interaction failed = new Interaction("failed", completed("요약입니다.", TARGET).steps());

		// when & then
		assertThat(GeminiPlaceSummary.groundedSummary(failed, PLACE_ID)).isEmpty();
	}
}
