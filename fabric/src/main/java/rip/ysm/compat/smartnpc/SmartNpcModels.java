package rip.ysm.compat.smartnpc;

import com.elfmcys.yesstevemodel.model.ServerModelManager;
import com.elfmcys.yesstevemodel.model.format.ServerModelData;
import com.pla.smart_npc.compat.YesSteveModelCompat.ModelChoice;
import com.pla.smart_npc.compat.ysm.YsmModelFileIndex;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class SmartNpcModels {
    public static final String ALEX = "misc/1_alex";
    public static final String STEVE = "misc/2_steve";

    private static Map<String, ServerModelData> indexedRegistry;
    private static List<ModelChoice> candidates = List.of();
    private static Map<String, String> filenames = Map.of();

    private SmartNpcModels() {}

    public static boolean isSkinModel(String id) {
        return ALEX.equals(id) || STEVE.equals(id);
    }

    public static void clearIndex() {
        indexedRegistry = null;
        candidates = List.of();
        filenames = Map.of();
    }

    private static void updateIndex() {
        Map<String, ServerModelData> registry = ServerModelManager.getServerModelInfo();
        if (indexedRegistry == registry) {
            return;
        }
        List<ModelChoice> choices = new ArrayList<>();
        for (String id : registry.keySet()) {
            if (!isSkinModel(id)) {
                ModelChoice choice = choice(id, null);
                if (choice != null) {
                    choices.add(choice);
                }
            }
        }
        candidates = List.copyOf(choices);
        filenames = YsmModelFileIndex.build(choices.stream().map(ModelChoice::modelId).toList());
        indexedRegistry = registry;
    }

    public static ModelChoice randomModel(RandomSource random) {
        updateIndex();
        return candidates.isEmpty() ? null : candidates.get(random.nextInt(candidates.size()));
    }

    public static ModelChoice namedModelOrDefault(String filename) {
        updateIndex();
        ModelChoice requested = choice(filenames.get(filename), null);
        if (requested != null) {
            return requested;
        }
        var defaults = ServerModelManager.getDefaultModelConfig();
        ModelChoice fallback = choice(defaults.getLeft(), defaults.getRight());
        return fallback != null && !isSkinModel(fallback.modelId()) ? fallback : choice("default", null);
    }

    public static ModelChoice choice(String id, String texture) {
        ServerModelData model = eligibleModel(id);
        if (model == null) {
            return null;
        }
        List<String> textures = model.getModelInfo().getTextures();
        if (textures.isEmpty()) {
            return null;
        }
        if (texture == null || !textures.contains(texture)) {
            String preferred = model.getLoadedModelData().getModelProperties().getDefaultTexture();
            texture = textures.contains(preferred) ? preferred : textures.getFirst();
        }
        return new ModelChoice(id, texture);
    }

    public static boolean hasModel(String id, String texture) {
        ServerModelData model = eligibleModel(id);
        return model != null && model.getModelInfo().getTextures().contains(texture);
    }

    public static String emote(String id, RandomSource random) {
        ServerModelData model = eligibleModel(id);
        if (model == null) {
            return "";
        }
        var properties = model.getLoadedModelData().getModelProperties();
        var names = new LinkedHashSet<>(properties.getExtraAnimation().keySet());
        properties.getExtraAnimationClassify().values().forEach(group -> names.addAll(group.keySet()));
        names.removeIf(String::isBlank);
        return names.isEmpty() ? "" : new ArrayList<>(names).get(random.nextInt(names.size()));
    }

    private static ServerModelData eligibleModel(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        ServerModelData model = ServerModelManager.getServerModelInfo().get(id);
        return model != null && !model.isAuth() && !ServerModelManager.getAuthModels().contains(id) ? model : null;
    }
}
