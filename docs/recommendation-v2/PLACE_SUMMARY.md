# 장소 AI 요약

`GET /api/v2/places/{id}/summary`. 응답과 오류는 Swagger 가 기준이다.

## Gemini 를 BE 에서 부르는 이유

처음에는 FE(Cloudflare Pages 함수 `/api/place-summary`)가 Gemini 를 직접 불렀다. 이 함수는 요청을 받은
Cloudflare 위치에서 실행되는데, 한국 사용자 요청도 홍콩(HKG)에서 실행될 때가 있다. Gemini API 는 홍콩을
지원하지 않아서 그때마다 요청이 거부되고 요약이 비었다(#105).

BE 는 Cloud Run 서울 리전에서 돌아서 호출이 항상 한국에서 나간다. 실패하면 로그에 `regionRestricted` 를
남긴다. BE 에서도 이 값이 `true` 로 찍히면 실행 위치 가설이 틀린 것이니 다시 본다.

## 저장하지 않는다

요청마다 Gemini 를 새로 부르고 결과를 저장하지 않는다. Google 에서 받은 값은 저장하지 않는다는 기존 정책
(`GooglePlaceHours`)을 따랐다. Google 지도 그라운딩 결과의 저장 조건은 아직 확인하지 않았다.
캐시로 비용을 줄이려면 약관을 먼저 확인한다.

## 요청 한도

저장하지 않아서 같은 장소를 다시 열어도 매번 요금이 붙는다. 그래서 코스 API 와 같은 방식으로 한도를 건다.
코스 API 와 따로 센다.

| 구분 | 기본값 | 설명 |
|---|---|---|
| 클라이언트당 | 연속 10번, 이후 분당 10번 | 상세 화면을 연달아 열어도 걸리지 않는 정도 |
| 서버 전체 | 연속 30번, 이후 분당 60번 | Gemini 호출 상한. 시간당 최대 약 3,600번 |

동작(429, `Retry-After`, 주소 구분)은 [COURSE.md 의 요청 한도](COURSE.md#요청-한도)와 같다.
값은 `rate-limit.summary.*` 나 Cloud Run 환경변수(`RATE_LIMIT_SUMMARY_GLOBAL_PER_MINUTE` 등)로 바꾼다.

## 키

- AI Studio 프로젝트 `gen-lang-client-0843737633`(이름 odyssey)의 "Gemini API Key". Gemini API 만 쓰도록 제한돼 있다.
- Cloud Run 에는 `GEMINI_API_KEY` 로 넣는다. 다른 비밀값처럼 Secret Manager 에 두고 연결한다.
- 로컬은 `.env` 에 넣는다(`.env.example` 참고).

## FE 전환

| | 지금 (Cloudflare) | BE |
|---|---|---|
| 요청 | `POST /api/place-summary?id=&lang=` | `GET {BE}/api/v2/places/{id}/summary?lang=` |
| 요약 있음 | 200 `{summary, sources}` | 200 `data: {summary, sources}` |
| 요약 없음 | 204 | 200 `data.summary: null` |
| 실패 | 502 | 502 `SUMMARY_UNAVAILABLE`, 429 `TOO_MANY_REQUESTS` |
