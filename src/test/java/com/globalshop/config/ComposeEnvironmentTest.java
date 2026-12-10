package com.globalshop.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * docker-compose.yml's app service must pass every environment variable application.yml reads; a missing one
 * silently falls back to its default in containers (shop name, currency, shipping, support email...).
 */
class ComposeEnvironmentTest {

    /** Not passed on purpose: the container port is fixed by the port mapping; template reload is for development. */
    private static final Set<String> NOT_FOR_CONTAINERS = Set.of("PORT", "THYMELEAF_CACHE");

    private static final Pattern YML_VAR = Pattern.compile("\\$\\{([A-Z0-9_]+):([^}]*)}");
    private static final Pattern COMPOSE_ENTRY = Pattern.compile("^\\s+([A-Z0-9_]+):\\s*(.*)$", Pattern.MULTILINE);

    @Test
    void appServicePassesEveryVariableWithTheSameDefault() throws IOException {
        Map<String, String> ymlDefaults = new LinkedHashMap<>();
        Matcher m = YML_VAR.matcher(Files.readString(Path.of("src/main/resources/application.yml")));
        while (m.find()) {
            ymlDefaults.put(m.group(1), m.group(2));
        }
        assertThat(ymlDefaults).as("parsed application.yml").containsKeys("SHOP_NAME", "DB_PASSWORD");

        Map<String, String> compose = new LinkedHashMap<>();
        Matcher e = COMPOSE_ENTRY.matcher(appEnvironment(Files.readString(Path.of("docker-compose.yml"))));
        while (e.find()) {
            compose.put(e.group(1), e.group(2).strip());
        }

        for (var entry : ymlDefaults.entrySet()) {
            String name = entry.getKey();
            if (NOT_FOR_CONTAINERS.contains(name)) {
                continue;
            }
            assertThat(compose).as("docker-compose.yml app.environment must pass " + name).containsKey(name);
            String value = compose.get(name);
            String prefix = "${" + name + ":-";
            // Fixed container values (DB_URL, STORAGE_DIR) and required ones (${X:?...}) have no default to compare.
            if (value.startsWith(prefix)) {
                String composeDefault = value.substring(prefix.length(), value.length() - 1);
                assertThat(composeDefault).as("default of " + name + " in docker-compose.yml vs application.yml")
                        .isEqualTo(entry.getValue());
            }
        }
    }

    /** The lines of the app service's environment block. */
    private static String appEnvironment(String composeFile) {
        int app = composeFile.indexOf("\n  app:\n");
        assertThat(app).as("app service in docker-compose.yml").isPositive();
        int env = composeFile.indexOf("\n    environment:\n", app);
        StringBuilder block = new StringBuilder();
        for (String line : composeFile.substring(env + "\n    environment:\n".length()).split("\n")) {
            if (!line.startsWith("      ") && !line.isBlank()) {
                break;
            }
            block.append(line).append('\n');
        }
        return block.toString();
    }
}
