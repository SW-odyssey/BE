package com.odyssey.global.proxy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.odyssey.global.exception.CommonErrorCode;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * FE 프록시가 붙여 보내는 비밀 헤더가 없거나 다르면 403 으로 막아, BE 를 바로 부르는 요청을 거른다.
 *
 * <p>비밀값({@code odyssey.proxy.secret})이 비어 있으면 아무것도 막지 않는다. 로컬과 테스트는 지금처럼 동작한다.
 * 헬스체크({@code /actuator/health})는 프록시를 거치지 않는 플랫폼의 호출이므로 항상 연다.
 * 그 밖의 모든 경로(Swagger 포함)는 헤더가 있어야 한다.
 *
 * <p>이 필터는 컨트롤러 앞에서 돌아 {@code GlobalExceptionHandler} 를 쓸 수 없으므로 오류 본문을 직접 쓴다.
 * 모양은 {@code ApiResult.fail} 과 같다.
 */
@Component
public class ProxySecretFilter extends OncePerRequestFilter {

	public static final String HEADER = "X-Odyssey-Proxy";

	private static final Logger log = LoggerFactory.getLogger(ProxySecretFilter.class);

	private static final String HEALTH_PATH = "/actuator/health";

	private static final String FORBIDDEN_BODY = "{\"success\":false,\"data\":null,\"error\":{\"code\":\""
		+ CommonErrorCode.FORBIDDEN.name() + "\",\"message\":\"허용되지 않은 호출입니다.\"}}";

	private final byte[] secret;

	public ProxySecretFilter(@Value("${odyssey.proxy.secret:}") String secret) {
		this.secret = secret.strip().getBytes(StandardCharsets.UTF_8);
		if (isDisabled()) {
			log.info("odyssey.proxy.secret 이 비어 있어 프록시 비밀 헤더를 검사하지 않습니다.");
		} else {
			log.info("프록시 비밀 헤더({})를 검사합니다. 헤더가 없는 요청은 403 입니다.", HEADER);
		}
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return isDisabled() || isHealthCheck(request.getRequestURI());
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
		throws ServletException, IOException {
		if (!sentProxySecret(request)) {
			rejectDirectCall(response);
			return;
		}
		chain.doFilter(request, response);
	}

	private boolean isDisabled() {
		return secret.length == 0;
	}

	private static boolean isHealthCheck(String path) {
		return path.equals(HEALTH_PATH) || path.startsWith(HEALTH_PATH + "/");
	}

	/** 같은 길이의 값끼리 비교할 때 맞는 글자 수에 따라 걸리는 시간이 달라지지 않는 비교를 쓴다. */
	private boolean sentProxySecret(HttpServletRequest request) {
		String sent = request.getHeader(HEADER);
		return sent != null && MessageDigest.isEqual(secret, sent.getBytes(StandardCharsets.UTF_8));
	}

	private static void rejectDirectCall(HttpServletResponse response) throws IOException {
		response.setStatus(CommonErrorCode.FORBIDDEN.getStatus().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write(FORBIDDEN_BODY);
	}
}
