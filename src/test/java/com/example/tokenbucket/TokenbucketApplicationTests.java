package com.example.tokenbucket;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.tokenbucket.service.RedisBucketService;

@SpringBootTest
class TokenbucketApplicationTests {

	@Autowired
	private RedisBucketService bucketService;

	@Test
	void contextLoads() {
	}

	@Test
	void testRateLimiterLogic() {
		String userId = "test_user_unit";
		
		// First 5 requests should be allowed
		for (int i = 0; i < 5; i++) {
			assertTrue(bucketService.allowRequest(userId), "Request " + (i + 1) + " should be allowed");
		}
		
		// 6th request should be blocked
		assertFalse(bucketService.allowRequest(userId), "Request 6 should be rate limited");
	}
}
