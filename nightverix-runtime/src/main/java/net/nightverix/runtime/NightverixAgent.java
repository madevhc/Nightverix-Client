package net.nightverix.runtime;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.Locale;

/** Entrada para Fabric, Forge y NeoForge: se engancha a la partida sin instalar ningún mod. */
public final class NightverixAgent {
    private NightverixAgent() {
    }

    /** @param target cargador y versión del juego, por ejemplo {@code fabric@1.21.5} */
    public static void premain(String target, Instrumentation instrumentation) {
        String[] parts = target.split("@", 2);
        GameNames.Loader loader = GameNames.Loader.valueOf(parts[0].toUpperCase(Locale.ROOT));
        NightverixTransformPipeline transforms = new NightverixTransformPipeline(GameNames.use(loader, parts[1]));
        NightverixHooks.install(instrumentation);
        instrumentation.addTransformer(new GameTransformer(transforms));
        System.err.printf("[nightverix-runtime] interfaz preparada para %s %s%n", loader.title, parts[1]);
    }

    private static final class GameTransformer implements ClassFileTransformer {
        final NightverixTransformPipeline transforms;

        GameTransformer(NightverixTransformPipeline transforms) {
            this.transforms = transforms;
        }

        @Override
        public byte[] transform(ClassLoader loader, String internalName, Class<?> redefined,
                                ProtectionDomain domain, byte[] bytecode) {
            if (loader == null || internalName == null || redefined != null) return null;
            String className = internalName.replace('/', '.');
            if (!transforms.handles(className)) return null;
            try {
                return transforms.apply(className, bytecode, loader);
            } catch (Throwable failure) {
                System.err.println("[nightverix-runtime] no se pudo modificar " + className + ": " + failure);
                return null;
            }
        }
    }
}
