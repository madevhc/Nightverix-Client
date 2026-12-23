package net.nightverix.runtime;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public final class NightverixBootstrap {
    private NightverixBootstrap() {
    }

    public static void main(String[] args) throws Exception {
        NightverixLaunchPlan plan = NightverixLaunchPlan.parse(args);
        NightverixRuntimeCache cache = new NightverixRuntimeCache(plan.cacheDirectory);
        String fingerprint = cache.record(plan);

        System.err.printf("[nightverix-runtime] %s · classpath %s%n", plan.version, fingerprint.substring(0, 12));
        if (plan.dryRun) {
            System.err.printf("[nightverix-runtime] listo: %d bibliotecas, main %s%n",
                    plan.classpath.size(), plan.mainClass);
            return;
        }

        NightverixTransformPipeline transforms =
                new NightverixTransformPipeline(GameNames.use(GameNames.Loader.VANILLA, plan.version));
        NightverixHooks.install(null);
        try (NightverixClassLoader loader = new NightverixClassLoader(
                plan.classpath, transforms, NightverixBootstrap.class.getClassLoader())) {
            Thread.currentThread().setContextClassLoader(loader);
            invokeGameMain(loader, plan.mainClass, plan.gameArguments);
        }
    }

    private static void invokeGameMain(ClassLoader loader, String mainClass, String[] gameArguments) throws Exception {
        Class<?> gameMain = Class.forName(mainClass, true, loader);
        Method main = gameMain.getMethod("main", String[].class);
        try {
            main.invoke(null, (Object) gameArguments);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw new RuntimeException(cause);
        }
    }
}
