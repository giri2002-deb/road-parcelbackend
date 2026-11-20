package com.rodie.parcel;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rodie.parcel.dto.AuthResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ParcelApplicationTests {

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void contextLoads() {
	}


	@Test
	void testAuthResponseSerializationForLogin() throws Exception {
		AuthResponse response = AuthResponse.builder()
				.token("test-token")
				.role("ROLE_USER")
				.id(123L)
				.roles(Collections.singletonList("ROLE_USER"))
				.build();

		String json = objectMapper.writeValueAsString(response);

		// Assert that token, role, id, and roles are in the JSON
		assertTrue(json.contains("\"token\":\"test-token\""));
		assertTrue(json.contains("\"role\":\"ROLE_USER\""));
		assertTrue(json.contains("\"user_id\":123"));
		assertTrue(json.contains("\"roles\":[\"ROLE_USER\"]"));

		// Assert that email is not in the JSON at all (since it is null and non-null values only are serialized)
		assertFalse(json.contains("\"email\""));
	}

	@Test
	void testAuthResponseSerializationForSignup() throws Exception {
		AuthResponse response = AuthResponse.builder()
				.token("test-token")
				.email("user@example.com")
				.role("ROLE_USER")
				.id(123L)
				.roles(Collections.singletonList("ROLE_USER"))
				.build();

		String json = objectMapper.writeValueAsString(response);

		// Assert that token, email, role, id, and roles are in the JSON
		assertTrue(json.contains("\"token\":\"test-token\""));
		assertTrue(json.contains("\"email\":\"user@example.com\""));
		assertTrue(json.contains("\"role\":\"ROLE_USER\""));
		assertTrue(json.contains("\"user_id\":123"));
		assertTrue(json.contains("\"roles\":[\"ROLE_USER\"]"));
	}
}
