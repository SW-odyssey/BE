# FE 프록시 비밀 헤더

운영 BE(`odyssey-be-….run.app`)는 인터넷에 열려 있어 `curl` 같은 스크립트가 바로 부를 수 있다. CORS 는 다른 사이트의 브라우저 JS 만 막는다.
그래서 FE 프록시(Cloudflare 함수)가 모든 요청에 비밀 헤더를 붙여 보내고, BE 는 그 헤더가 없거나 다른 요청을 403 으로 막는다. 배경은 이슈 #108.

## 동작

- 헤더 이름은 `X-Odyssey-Proxy`, 기대하는 값은 환경변수 `ODYSSEY_PROXY_SECRET`(`odyssey.proxy.secret`)이다.
- 값이 비어 있으면 검사하지 않는다. 로컬과 테스트는 비워 둔다.
- 값이 다르거나 헤더가 없으면 HTTP 403 과 공통 오류 형식으로 답한다.

  ```json
  {"success":false,"data":null,"error":{"code":"FORBIDDEN","message":"허용되지 않은 호출입니다."}}
  ```

- `/actuator/health`와 그 아래 경로는 헤더 없이도 열려 있다. 그 밖의 모든 경로는 Swagger(`/swagger-ui.html`, `/v3/api-docs`)와 `/actuator/info` 까지 헤더가 있어야 한다.
  운영 Swagger 를 열어 두려면 `ProxySecretFilter.isHealthCheck` 에 경로를 더한다.
- 값을 비교할 때는 맞는 글자 수에 따라 시간이 달라지지 않는 비교(`MessageDigest.isEqual`)를 쓴다. 설정값 앞뒤의 공백과 줄바꿈은 무시한다.

## 켜는 순서

서비스가 끊기지 않게 이 순서로 한다.

1. 비밀값 없이(검사 꺼짐) BE 를 배포한다.
2. FE#106 프록시를 배포하고 목록·상세·코스·사진·요약이 되는지 확인한다.
3. Secret Manager 에 무작위 긴 문자열을 만들고 Cloud Run 환경변수 `ODYSSEY_PROXY_SECRET` 에 연결한다. 같은 값을 Cloudflare 에도 넣는다.
4. BE 주소를 바로 부르면 403, FE 화면은 정상인지 확인한다.

되돌리려면 Cloud Run 의 `ODYSSEY_PROXY_SECRET` 을 지우고 새 리비전을 배포한다. 검사가 꺼진다.
