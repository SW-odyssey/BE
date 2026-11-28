package com.odyssey.recommendation.v2;

import java.util.List;

/**
 * 장소 AI 요약 응답. Gemini 가 Google 지도로 확인한 내용만 담는다.
 *
 * @param summary 두 문장 이내 요약. 매장을 특정하지 못했으면 null
 * @param sources 요약 근거인 Google 지도 링크. 화면에 함께 보여야 한다. 요약이 없으면 빈 목록
 */
public record V2PlaceSummaryResponse(String summary, List<Source> sources) {

	public record Source(String name, String url) {
	}

	static V2PlaceSummaryResponse none() {
		return new V2PlaceSummaryResponse(null, List.of());
	}
}
