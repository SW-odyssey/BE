package com.odyssey.global.exception;

import org.springframework.http.HttpStatus;

/**
 * API 오류 코드. 오류를 추가할 때는 여기에 한 줄만 넣는다.
 *
 * <p>목록과 프론트 동작은 GitHub 이슈 #28 (API 공통 규약) 이 기준이다.
 */
public enum CommonErrorCode implements ErrorType {

	// 모르는 값, 날짜 범위 밖, 형식 오류
	INVALID_INPUT(HttpStatus.BAD_REQUEST),

	// 없는 장소 id 이거나 폐업(active=false). 프론트는 목록으로 돌아간다
	PLACE_NOT_FOUND(HttpStatus.NOT_FOUND),

	// DB 조회 실패이거나, 서버가 지원하지 않는 데이터 버전을 직접 조회한 경우
	DATA_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE),

	// FE 프록시의 비밀 헤더가 없거나 다르다. BE 를 바로 부른 요청이다 (이슈 #108)
	FORBIDDEN(HttpStatus.FORBIDDEN),

	// 요청 한도를 넘었다. 응답의 Retry-After(초) 뒤에 다시 시도한다
	TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS),

	// 장소 AI 요약을 만드는 Gemini 키가 없거나 호출이 실패했다. 화면은 요약 칸만 비운다
	SUMMARY_UNAVAILABLE(HttpStatus.BAD_GATEWAY),

	// 그 밖의 서버 오류
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

	private final HttpStatus status;

	CommonErrorCode(HttpStatus status) {
		this.status = status;
	}

	@Override
	public HttpStatus getStatus() {
		return status;
	}
}
