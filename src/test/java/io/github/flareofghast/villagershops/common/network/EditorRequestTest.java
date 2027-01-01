package io.github.flareofghast.villagershops.common.network;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class EditorRequestTest {
	@Test
	void worldSaveRetainsScopeRevisionAndTab() {
		var save = assertInstanceOf(EditorRequest.Save.class, EditorRequest.parse("""
				{"kind":"save","job":"FARMER","revision":12,"scope":"world","config":{"schemaVersion":1}}
				"""));
		assertEquals("world", save.scope());
		assertEquals(12, save.revision());
		assertEquals("FARMER", save.job());
		assertEquals(1, save.config().get("schemaVersion").getAsInt());
	}

	@Test
	void resetDoesNotNeedSaveFields() {
		var reset = EditorRequest.parse("""
				{"kind":"reset_world","revision":0}
				""");
		assertEquals(new EditorRequest.ResetWorld(0, "LIBRARIAN"), reset);
	}

	@ParameterizedTest
	@ValueSource(strings = {"null", "-1", "1.5", "\"1\"", "true", "[]", "9223372036854775808"})
	void invalidRevisionCannotBecomeAnAcceptedRevision(String value) {
		String request = "{\"kind\":\"reset_world\",\"revision\":" + value + "}";
		assertThrows(IllegalArgumentException.class, () -> EditorRequest.parse(request));
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"null", "[]", "{}", "{\"kind\":\"reset_world\"}",
			"{\"kind\":\"save\",\"revision\":1,\"config\":{}}",
			"{\"kind\":\"save\",\"revision\":1,\"scope\":\"world\",\"config\":[]}",
			"{\"kind\":\"save\",\"revision\":1,\"scope\":\"typo\",\"config\":{}}",
			"{\"kind\":\"reset_world\",\"revision\":1,\"job\":null}"
	})
	void invalidRequestsAreRejectedBeforeDispatch(String json) {
		assertThrows(IllegalArgumentException.class, () -> EditorRequest.parse(json));
	}
}
