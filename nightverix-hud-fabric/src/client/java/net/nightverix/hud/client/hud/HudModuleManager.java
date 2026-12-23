package net.nightverix.hud.client.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HudModuleManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_PATH = FabricLoader.getInstance()
			.getConfigDir()
			.resolve("nightverix-hud.json");

	private static final HudModuleManager INSTANCE = new HudModuleManager();

	private final List<HudModule> modules = new ArrayList<>();
	private final Map<String, HudModuleState> state = new LinkedHashMap<>();

	private HudModuleManager() {
	}

	public static HudModuleManager get() {
		return INSTANCE;
	}

	public void register(HudModule module) {
		modules.add(module);
		state.computeIfAbsent(module.getId(),
				id -> new HudModuleState(module.isEnabledByDefault(), module.getDefaultX(), module.getDefaultY()));
	}

	public List<HudModule> getModules() {
		return modules;
	}

	public HudModule getById(String id) {
		for (HudModule module : modules) {
			if (module.getId().equals(id)) {
				return module;
			}
		}
		return null;
	}

	public HudModuleState stateOf(HudModule module) {
		return state.computeIfAbsent(module.getId(),
				id -> new HudModuleState(module.isEnabledByDefault(), module.getDefaultX(), module.getDefaultY()));
	}

	public boolean isEnabled(HudModule module) {
		if (module.hasExternalState()) {
			return module.isExternallyEnabled(MinecraftClient.getInstance());
		}
		return stateOf(module).enabled;
	}

	public void setEnabled(HudModule module, boolean enabled) {
		if (module.hasExternalState()) {
			module.toggleExternalState(MinecraftClient.getInstance());
			return;
		}
		stateOf(module).enabled = enabled;
	}

	public void setPosition(HudModule module, float x, float y) {
		HudModuleState s = stateOf(module);
		s.x = x;
		s.y = y;
	}

	public void resetToDefaults() {
		for (HudModule module : modules) {
			state.put(module.getId(), new HudModuleState(module.isEnabledByDefault(), module.getDefaultX(), module.getDefaultY()));
		}
	}

	public void load() {
		if (!Files.exists(CONFIG_PATH)) {
			return;
		}
		try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
			Type type = new TypeToken<Map<String, HudModuleState>>() {
			}.getType();
			Map<String, HudModuleState> loaded = GSON.fromJson(reader, type);
			if (loaded != null) {
				state.putAll(loaded);
			}
		} catch (IOException | JsonParseException e) {
			System.err.println("[nightverix-hud] no se pudo leer nightverix-hud.json, se usan los valores por defecto: " + e.getMessage());
		}
	}

	public void save() {
		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
				GSON.toJson(state, writer);
			}
		} catch (IOException e) {
			System.err.println("[nightverix-hud] no se pudo guardar nightverix-hud.json: " + e.getMessage());
		}
	}
}
