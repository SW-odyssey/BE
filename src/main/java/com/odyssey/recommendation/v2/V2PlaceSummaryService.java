package com.odyssey.recommendation.v2;

import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.odyssey.global.exception.BusinessException;
import com.odyssey.global.exception.CommonErrorCode;
import com.odyssey.store.StoreNames.Language;
import com.odyssey.store.repository.StorePlaceRepository;
import com.odyssey.store.repository.StorePlaceRepository.Place;

/**
 * 활성 매장의 AI 요약을 만든다. Gemini 호출이 수 초 걸려서 트랜잭션을 열지 않는다.
 * 트랜잭션 안에서 부르면 그동안 DB 커넥션을 붙잡는다.
 */
@Service
public class V2PlaceSummaryService {

	private static final Pattern HANGUL = Pattern.compile("\\p{IsHangul}");
	private static final Pattern LATIN = Pattern.compile("[A-Za-z]");
	private static final Pattern HIRAGANA = Pattern.compile("\\p{IsHiragana}");
	private static final Pattern HAN = Pattern.compile("\\p{IsHan}");

	private final StorePlaceRepository repository;
	private final GeminiPlaceSummary gemini;

	public V2PlaceSummaryService(StorePlaceRepository repository, GeminiPlaceSummary gemini) {
		this.repository = repository;
		this.gemini = gemini;
	}

	/**
	 * @return 요약. Google Place ID 가 없거나, 매장을 특정하지 못했거나, 요청 언어로 쓰지 않았으면 none
	 * @throws BusinessException PLACE_NOT_FOUND(404). 없는 번호이거나 비활성 매장
	 * @throws BusinessException SUMMARY_UNAVAILABLE(502). Gemini 키가 없거나 호출이 실패한 경우
	 */
	V2PlaceSummaryResponse summary(long id, Language language) {
		Place place = repository.findActiveById(id)
			.orElseThrow(() -> new BusinessException(
				CommonErrorCode.PLACE_NOT_FOUND, "현재 제공하는 장소가 아닙니다."));
		if (isBlank(place.name()) || isBlank(place.googlePlaceId())) {
			return V2PlaceSummaryResponse.none();
		}
		return gemini.summarize(place, language)
			.filter(summary -> writtenIn(summary.summary(), place.name(), language))
			.orElseGet(V2PlaceSummaryResponse::none);
	}

	/**
	 * 모델이 언어 지시를 어기고 한국어 상호만 늘어놓는 경우를 걸러낸다. 상호는 원문 그대로 섞이므로
	 * 상호를 뺀 나머지에 요청 언어 글자가 있는지 본다. 일본어는 한자만으로는 중국어와 구분되지 않아 히라가나를 본다.
	 */
	private static boolean writtenIn(String summary, String placeName, Language language) {
		return script(language).matcher(summary.replace(placeName, "")).find();
	}

	private static Pattern script(Language language) {
		return switch (language) {
			case KO -> HANGUL;
			case EN -> LATIN;
			case JA -> HIRAGANA;
			case ZH -> HAN;
		};
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
