package com.odyssey.recommendation.v2;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.odyssey.global.ratelimit.RateLimitInterceptor;
import com.odyssey.global.ratelimit.RequestRateLimiter;

/**
 * 장소 AI 요약 API 에 요청 한도를 건다. 요청마다 Gemini 그라운딩 요금이 붙고 결과를 저장하지 않아서,
 * 같은 장소를 반복해 열어도 매번 호출된다. 코스 API 와 한도를 따로 센다.
 */
@Configuration
public class PlaceSummaryRateLimitConfig implements WebMvcConfigurer {

	private final boolean enabled;
	private final int clientBurst;
	private final int clientPerMinute;
	private final int globalBurst;
	private final int globalPerMinute;

	public PlaceSummaryRateLimitConfig(
		@Value("${rate-limit.summary.enabled}") boolean enabled,
		@Value("${rate-limit.summary.client-burst}") int clientBurst,
		@Value("${rate-limit.summary.client-per-minute}") int clientPerMinute,
		@Value("${rate-limit.summary.global-burst}") int globalBurst,
		@Value("${rate-limit.summary.global-per-minute}") int globalPerMinute) {
		this.enabled = enabled;
		this.clientBurst = clientBurst;
		this.clientPerMinute = clientPerMinute;
		this.globalBurst = globalBurst;
		this.globalPerMinute = globalPerMinute;
	}

	@Bean
	public RequestRateLimiter placeSummaryRateLimiter() {
		return new RequestRateLimiter(clientBurst, clientPerMinute, globalBurst, globalPerMinute);
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		if (enabled) {
			registry.addInterceptor(new RateLimitInterceptor(placeSummaryRateLimiter()))
				.addPathPatterns(V2PlaceSummaryController.PATH);
		}
	}
}
