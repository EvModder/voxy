package me.cortex.voxy.common;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

public class MixinConfig implements IMixinConfigPlugin {
    private final Predicate<String> modLoaded;
    private final BooleanSupplier legacyIris;
    private String prefix;

    public MixinConfig() {
        this(mod -> FabricLoader.getInstance().isModLoaded(mod), MixinConfig::isLegacyIris);
    }

    MixinConfig(Predicate<String> modLoaded) {
        this(modLoaded, () -> true);
    }

    MixinConfig(Predicate<String> modLoaded, BooleanSupplier legacyIris) {
        this.modLoaded = modLoaded;
        this.legacyIris = legacyIris;
    }

    // True when the installed Iris is the pre-1.12 line that Voxy's shader pipeline was written against.
    public static boolean isLegacyIris() {
        var iris = FabricLoader.getInstance().getModContainer("iris");
        if (iris.isEmpty()) return false;
        try {
            return VersionPredicate.parse("<1.12-").test(iris.get().getMetadata().getVersion());
        } catch (VersionParsingException e) {
            return false;
        }
    }

    @Override
    public void onLoad(String mixinPackage) {
        this.prefix = mixinPackage + ".";
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!mixinClassName.startsWith(this.prefix)) return true;
        String group = mixinClassName.substring(this.prefix.length()).split("\\.", 2)[0];
        // Only optional integrations are gated; vk is a backend, not a mod ID.
        return switch (group) {
            // Iris 1.12 replaced the internals these mixins target; they only fit the 1.11 line.
            case "iris" -> this.modLoaded.test(group) && this.legacyIris.getAsBoolean();
            case "flashback", "nvidium", "chunky" -> this.modLoaded.test(group);
            default -> true;
        };
    }

    // Explicit defaults also support the older Mixin API used by 26.2.
    @Override public String getRefMapperConfig() { return null; }
    @Override public List<String> getMixins() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
