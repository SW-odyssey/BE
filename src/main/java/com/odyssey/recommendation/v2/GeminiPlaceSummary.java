package com.odyssey.recommendation.v2;

import static java.util.stream.Collectors.joining;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.odyssey.recommendation.v2.V2PlaceSummaryResponse.Source;

/**
 * Gemini 의 Google 지도 그라운딩으로 장소 요약을 만든다.
 *
 * <p>FE(Cloudflare)에서 부르면 실행 위치가 홍콩으로 잡힐 때 Gemini 가 지역 제한으로 거부해서 BE 로 옮겼다.
 * 받은 요약은 저장하지 않는다.
 */
final class GeminiPlaceSummary {

	/**
	 * 모델 글과 그 글에 달린 Google 지도 인용을 함께 읽는다. 다른 매장 이야기를 내보내지 않도록
	 * 인용 중 하나가 이 매장의 Google Place ID 여야 하고, 링크가 하나라도 이상하면 전부 버린다.
	 *
	 * @return 쓸 수 있는 요약. 완료되지 않았거나 글이 비었거나 이 매장 인용이 없으면 empty
	 */
	static Optional<V2PlaceSummaryResponse> groundedSummary(Interaction interaction, String googlePlaceId) {
		if (interaction == null || !"completed".equals(interaction.status())) {
			return Optional.empty();
		}
		List<Content> texts = modelTexts(interaction);
		String summary = texts.stream().map(text -> text.text() == null ? "" : text.text()).collect(joining());
		if (summary.isBlank()) {
			return Optional.empty();
		}
		List<Citation> citations = placeCitations(texts);
		if (!citations.stream().allMatch(Citation::isValidSource)
			|| citations.stream().noneMatch(citation -> citation.isPlace(googlePlaceId))) {
			return Optional.empty();
		}
		List<Source> sources = citations.stream()
			.map(citation -> new Source(citation.name(), citation.url()))
			.distinct()
			.toList();
		return Optional.of(new V2PlaceSummaryResponse(summary, sources));
	}

	private static List<Content> modelTexts(Interaction interaction) {
		return orEmpty(interaction.steps()).stream()
			.filter(step -> step != null && "model_output".equals(step.type()))
			.flatMap(step -> orEmpty(step.content()).stream())
			.filter(content -> content != null && "text".equals(content.type()))
			.toList();
	}

	private static List<Citation> placeCitations(List<Content> texts) {
		return texts.stream()
			.flatMap(text -> orEmpty(text.annotations()).stream())
			.filter(annotation -> annotation != null && "place_citation".equals(annotation.type()))
			.toList();
	}

	private static <T> List<T> orEmpty(List<T> list) {
		return list == null ? List.of() : list;
	}

	private static String withoutPlacesPrefix(String placeId) {
		return placeId.startsWith("places/") ? placeId.substring("places/".length()) : placeId;
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Interaction(String status, List<Step> steps) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Step(String type, List<Content> content) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Content(String type, String text, List<Citation> annotations) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Citation(String type, @JsonProperty("place_id") String placeId, String name, String url) {

		boolean isPlace(String googlePlaceId) {
			return placeId != null && withoutPlacesPrefix(placeId).equals(withoutPlacesPrefix(googlePlaceId));
		}

		/** 화면에 링크로 보여 줄 수 있는 출처인지 본다. 이름이 있고 https 주소여야 한다 */
		boolean isValidSource() {
			return name != null && !name.isBlank() && isHttps(url);
		}

		private static boolean isHttps(String url) {
			if (url == null) {
				return false;
			}
			try {
				URI uri = new URI(url);
				return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
			} catch (URISyntaxException e) {
				return false;
			}
		}
	}
}
