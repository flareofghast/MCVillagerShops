package io.github.flareofghast.villagershops.common.network;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Validate the envelope before the server touches a configuration file. */
public sealed interface EditorRequest {
	long revision();
	String job();

	record Save(long revision, String job, String scope, JsonObject config) implements EditorRequest {}
	record ResetWorld(long revision, String job) implements EditorRequest {}

	static EditorRequest parse(String json) {
		var root = JsonParser.parseString(json);
		if (!root.isJsonObject()) throw new IllegalArgumentException("Expected an editor request object");
		var request = root.getAsJsonObject();
		var number = request.get("revision");
		if (number == null || !number.isJsonPrimitive() || !number.getAsJsonPrimitive().isNumber()) {
			throw new IllegalArgumentException("Missing or invalid editor revision");
		}
		long revision;
		try {
			revision = Long.parseLong(number.getAsString());
		} catch (NumberFormatException ex) {
			throw new IllegalArgumentException("Expected a whole-number editor revision", ex);
		}
		if (revision < 0) throw new IllegalArgumentException("Negative editor revision");
		String job = request.has("job") ? string(request, "job") : "LIBRARIAN";
		if (job.length() > 64) throw new IllegalArgumentException("Invalid editor tab");
		return switch (string(request, "kind")) {
			case "reset_world" -> new ResetWorld(revision, job);
			case "save" -> {
				String scope = string(request, "scope");
				if (!scope.equals("global") && !scope.equals("world")) throw new IllegalArgumentException("Unknown scope");
				var config = request.get("config");
				if (config == null || !config.isJsonObject()) throw new IllegalArgumentException("Missing config object");
				yield new Save(revision, job, scope, config.getAsJsonObject());
			}
			default -> throw new IllegalArgumentException("Unknown editor action");
		};
	}

	private static String string(JsonObject input, String key) {
		var value = input.get(key);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
			throw new IllegalArgumentException("Expected a string for " + key);
		}
		return value.getAsString();
	}
}
