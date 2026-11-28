package com.rodie.parcel;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rodie.parcel.dto.AuthResponse;
import com.rodie.parcel.entity.TravelerDocument;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.TravelerDocumentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.lang.reflect.Method;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class ParcelApplicationTests {

	private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

	@Test
	void testAuthResponseSerializationForLogin() throws Exception {
		AuthResponse response = AuthResponse.builder()
				.token("test-token")
				.role("SENDER")
				.roleId(1L)
				.id(123L)
				.roles(Collections.singletonList("SENDER"))
				.build();

		String json = objectMapper.writeValueAsString(response);

		assertTrue(json.contains("\"token\":\"test-token\""));
		assertTrue(json.contains("\"role\":\"SENDER\""));
		assertTrue(json.contains("\"role_id\":1"));
		assertTrue(json.contains("\"user_id\":123"));
		assertTrue(json.contains("\"roles\":[\"SENDER\"]"));
		assertFalse(json.contains("\"email\""));
	}

	@Test
	void testAuthResponseSerializationForSignup() throws Exception {
		AuthResponse response = AuthResponse.builder()
				.token("test-token")
				.email("user@example.com")
				.role("TRAVELER")
				.roleId(2L)
				.id(123L)
				.roles(Collections.singletonList("TRAVELER"))
				.build();

		String json = objectMapper.writeValueAsString(response);

		assertTrue(json.contains("\"token\":\"test-token\""));
		assertTrue(json.contains("\"email\":\"user@example.com\""));
		assertTrue(json.contains("\"role\":\"TRAVELER\""));
		assertTrue(json.contains("\"role_id\":2"));
		assertTrue(json.contains("\"user_id\":123"));
		assertTrue(json.contains("\"roles\":[\"TRAVELER\"]"));
	}

	@Test
	void testTravelerDocumentSerializesUserIdAndRepositoryUsesExplicitQuery() throws Exception {
		User user = User.builder().id(456L).email("traveler@example.com").password("secret").build();
		TravelerDocument doc = TravelerDocument.builder()
				.id(1L)
				.user(user)
				.documentType("AADHAAR")
				.documentUrl("https://example.com/doc.png")
				.verificationStatus("PENDING")
				.build();

		String json = objectMapper.writeValueAsString(doc);
		assertTrue(json.contains("\"userId\":456"));

		Method findByUserId = TravelerDocumentRepository.class.getMethod("findByUserId", Long.class);
		Query query = findByUserId.getAnnotation(Query.class);
		assertNotNull(query);
		assertTrue(query.value().contains("d.user.id = :userId"));
	}
}
