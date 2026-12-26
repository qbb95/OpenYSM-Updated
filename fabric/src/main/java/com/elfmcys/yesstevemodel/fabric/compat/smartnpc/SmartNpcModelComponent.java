package com.elfmcys.yesstevemodel.fabric.compat.smartnpc;

import com.elfmcys.yesstevemodel.YesSteveModel;
import com.elfmcys.yesstevemodel.model.ServerModelManager;
import com.elfmcys.yesstevemodel.model.format.ServerModelData;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistryV3;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;
import org.ladysnake.cca.api.v3.entity.EntityComponentFactoryRegistry;

import java.util.List;
import java.util.Map;

public final class SmartNpcModelComponent implements AutoSyncedComponent, ServerTickingComponent {
    public static final ComponentKey<SmartNpcModelComponent> KEY = ComponentRegistryV3.INSTANCE.getOrCreate(
            Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, "smart_npc_model"), SmartNpcModelComponent.class);

    // OpenYSM replaces the registry map when a model load completes, on the server thread.
    private static Map<String, ServerModelData> indexedRegistry;
    private static Map<String, ServerModelData> stoppedServerRegistry;
    private static List<ServerModelData> eligibleModels = List.of();

    private final PlayerNpcEntity npc;
    private Map<String, ServerModelData> checkedRegistry;
    private String modelId = "";
    private String textureId = "";

    private SmartNpcModelComponent(PlayerNpcEntity npc) {
        this.npc = npc;
    }

    public static void register(EntityComponentFactoryRegistry registry) {
        registry.registerFor(PlayerNpcEntity.class, KEY, SmartNpcModelComponent::new);
    }

    public static void onServerStopped() {
        // OpenYSM retains its last registry between integrated servers while the next one loads.
        stoppedServerRegistry = ServerModelManager.getServerModelInfo();
        indexedRegistry = null;
        eligibleModels = List.of();
    }

    public String modelId() {
        return this.modelId;
    }

    public String textureId() {
        return this.textureId;
    }

    @Override
    public void serverTick() {
        Map<String, ServerModelData> registry = ServerModelManager.getServerModelInfo();
        if (registry == stoppedServerRegistry || registry == this.checkedRegistry) {
            return;
        }
        this.checkedRegistry = registry;
        // Keep a persisted assignment while the server is still loading its registry.
        if (registry.isEmpty()) {
            return;
        }
        ServerModelData current = registry.get(this.modelId);
        if (eligible(current) && current.getModelInfo().getTextures().contains(this.textureId)) {
            return;
        }
        if (registry != indexedRegistry) {
            eligibleModels = registry.values().stream().filter(SmartNpcModelComponent::eligible).toList();
            indexedRegistry = registry;
        }
        String nextModel = "";
        String nextTexture = "";
        if (!eligibleModels.isEmpty()) {
            ServerModelData selected = eligible(current) ? current
                    : eligibleModels.get(this.npc.getRandom().nextInt(eligibleModels.size()));
            List<String> textures = selected.getModelInfo().getTextures();
            nextModel = selected.getModelId();
            nextTexture = textures.get(this.npc.getRandom().nextInt(textures.size()));
        }
        if (!nextModel.equals(this.modelId) || !nextTexture.equals(this.textureId)) {
            this.modelId = nextModel;
            this.textureId = nextTexture;
            KEY.sync(this.npc);
        }
    }

    private static boolean eligible(ServerModelData model) {
        return model != null && !model.isAuth() && !model.isCustomSkinModel()
                && !ServerModelManager.getAuthModels().contains(model.getModelId())
                && !model.getModelInfo().getTextures().isEmpty();
    }

    @Override
    public boolean isRequiredOnClient() {
        return false;
    }

    @Override
    public void readData(ValueInput input) {
        this.modelId = input.getStringOr("Model", "");
        this.textureId = input.getStringOr("Texture", "");
        this.checkedRegistry = null;
    }

    @Override
    public void writeData(ValueOutput output) {
        if (!this.modelId.isEmpty()) {
            output.putString("Model", this.modelId);
            output.putString("Texture", this.textureId);
        }
    }
}
