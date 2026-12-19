package me.cortex.voxy.common;

import com.google.gson.JsonParser;
import net.fabricmc.loader.api.Version;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MixinConfigTest {
    @Test
    void newerIrisSkipsOnlyShaderIntegration() throws Exception {
        assertTrue(MixinConfig.isLegacyIris(Version.parse("1.11.7+mc26.3")));
        for (String version : new String[]{"1.12.0-beta.1", "1.12.3+mc26.3", "2.0.0", "unknown"}) {
            var plugin = new MixinConfig(mod -> true, MixinConfig.isLegacyIris(Version.parse(version)));
            plugin.onLoad("client.mixin");
            assertFalse(plugin.shouldApplyMixin("unused", "client.mixin.iris.MixinIris"), version);
            assertTrue(plugin.shouldApplyMixin("unused", "client.mixin.vk.MixinSodiumOpaqueVkFrame"), version);
        }
    }

    @Test
    void optionalIntegrationsDoNotDisableRequiredHooks() throws Exception {
        var optional = Set.of("flashback", "iris", "nvidium", "chunky");
        for (String resource : new String[]{"client.voxy.mixins.json", "common.voxy.mixins.json"}) {
            try (var reader = new InputStreamReader(getClass().getClassLoader().getResourceAsStream(resource))) {
                var config = JsonParser.parseReader(reader).getAsJsonObject();
                assertEquals(MixinConfig.class.getName(), config.get("plugin").getAsString());
                String prefix = config.get("package").getAsString();
                var absent = new MixinConfig(mod -> false, false);
                var present = new MixinConfig(optional::contains, true);
                absent.onLoad(prefix);
                present.onLoad(prefix);
                for (var entry : config.getAsJsonArray(config.has("client") ? "client" : "mixins")) {
                    String name = entry.getAsString();
                    String group = name.substring(0, name.indexOf('.'));
                    assertEquals(!optional.contains(group), absent.shouldApplyMixin("unused", prefix + "." + name), name);
                    assertTrue(present.shouldApplyMixin("unused", prefix + "." + name), name);
                }
            }
        }
    }
}
