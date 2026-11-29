package com.odyssey.recommendation.v2;

import java.util.EnumMap;
import java.util.Map;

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

	private final StorePlaceRepository repository;
	private final GeminiPlaceSummary gemini;

	public V2PlaceSummaryService(StorePlaceRepository repository, GeminiPlaceSummary gemini) {
		this.repository = repository;
		this.gemini = gemini;
	}

	/**
	 * @return 요약. Google Place ID 가 없거나, 매장을 특정하지 못했거나, 요청 언어로 쓰지 않았으면 none
	 * @throws BusinessException PLACE_NOT_FOUND(404). 없는 번호이거나 비활성 매장
	 * @throws BusinessException SUMMARY_UNAVAILABLE(502). Gemini 키가 없거나, 호출이 실패했거나, 생성이 끝나지 않은 경우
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
	 * 모델이 언어 지시를 어기고 다른 언어로 쓴 요약을 걸러낸다. 상호는 원문 그대로 섞이므로 상호를 뺀 본문에서
	 * 요청 언어 글자가 절반을 넘어야 한다. 한국어 요약의 "BBQ" 처럼 다른 글자가 조금 섞이는 것은 허용한다.
	 * 일본어는 한자만으로는 중국어와 구분되지 않아 가나가 있어야 하고, 중국어는 가나가 있으면 안 된다.
	 */
	private static boolean writtenIn(String summary, String placeName, Language language) {
		Map<Script, Integer> units = scriptUnits(summary.replace(placeName, " "));
		int kana = units.getOrDefault(Script.KANA, 0);
		int han = units.getOrDefault(Script.HAN, 0);
		int own = switch (language) {
			case KO -> units.getOrDefault(Script.HANGUL, 0);
			case EN -> units.getOrDefault(Script.LATIN, 0);
			case JA -> kana == 0 ? 0 : kana + han;
			case ZH -> kana == 0 ? han : 0;
		};
		int total = units.values().stream().mapToInt(Integer::intValue).sum();
		return own * 2 > total;
	}

	/**
	 * 문자 체계별 분량을 센다. 한글·가나·한자는 글자 하나가 음절이나 형태소라 글자마다 하나로,
	 * 라틴 문자 같은 자모 문자는 단어 하나를 하나로 센다. 글자 수로 세면 한국어 본문에 섞인 영어 단어 몇 개가
	 * 한글보다 커진다. 숫자·문장부호·공백은 세지 않는다.
	 */
	private static Map<Script, Integer> scriptUnits(String text) {
		Map<Script, Integer> units = new EnumMap<>(Script.class);
		Script previous = null;
		for (int codePoint : text.codePoints().toArray()) {
			Script script = Character.isLetter(codePoint) ? Script.of(codePoint) : null;
			if (script != null && (script.perCharacter || script != previous)) {
				units.merge(script, 1, Integer::sum);
			}
			previous = script;
		}
		return units;
	}

	private enum Script {
		HANGUL(true), KANA(true), HAN(true), LATIN(false), OTHER(false);

		private final boolean perCharacter;

		Script(boolean perCharacter) {
			this.perCharacter = perCharacter;
		}

		/** @return 문자 체계. 장음 부호(ー)처럼 여러 언어가 같이 쓰는 글자는 null 이라 세지 않는다 */
		static Script of(int codePoint) {
			return switch (Character.UnicodeScript.of(codePoint)) {
				case HANGUL -> HANGUL;
				case HIRAGANA, KATAKANA -> KANA;
				case HAN -> HAN;
				case LATIN -> LATIN;
				case COMMON, INHERITED -> null;
				default -> OTHER;
			};
		}
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
