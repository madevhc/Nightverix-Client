package net.nightverix.runtime.ui;

final class NightverixOverlay {
    private enum View { NONE, MENU, EDITOR }

    private static final int ZOOM_KEY = Keys.C;
    private static final float ZOOM_SPEED = 16F;

    private static final Platform PLATFORM = Platform.CURRENT;
    private static final GlState STATE = new GlState();
    private static final GameBridge GAME = GameBridge.create();
    private static final FrameMeter METER = new FrameMeter();
    private static final UiInput INPUT = new UiInput();
    private static UiCanvas canvas;
    private static HudLayer hud;
    private static GameElements elements;
    private static MenuView menu;
    private static EditorView editor;
    private static View view = View.NONE;
    private static boolean disabled;
    private static boolean particlesReduced;
    private static boolean hitboxesApplied;

    private NightverixOverlay() {
    }

    static boolean consumesInput() {
        return view != View.NONE;
    }

    static boolean onKey(int key, int scancode, int action) {
        if (disabled || canvas == null) return false;
        if (view == View.NONE) {
            if (key != Keys.RIGHT_SHIFT || action != Keys.PRESS || !PLATFORM.cursorCaptured()) return false;
            open();
            return true;
        }
        if (action == Keys.RELEASE) return false;
        if (key == Keys.RIGHT_SHIFT) {
            if (action == Keys.PRESS) close();
        } else if (key == Keys.ESCAPE) {
            if (action == Keys.PRESS) goBack();
        } else if (view == View.MENU) {
            menu.key(key, scancode);
        }
        return true;
    }

    static boolean onMouseButton(int button, int action) {
        if (disabled) return false;
        if (view == View.NONE) {
            if (action == Keys.PRESS) METER.click(button);
            return false;
        }
        INPUT.queueButton(button, action);
        return action == Keys.PRESS;
    }

    static boolean onScroll(double amount) {
        if (view == View.NONE) return false;
        INPUT.queueScroll(amount);
        return true;
    }

    static boolean beginElement(Object[] element) {
        return elements != null && !disabled && elements.begin((String) element[0], element[1], element[2]);
    }

    static void endElement() {
        if (elements != null) elements.end();
    }

    static boolean skipsFill(double[] edges) {
        return elements != null && elements.fill(edges[0], edges[1], edges[2], edges[3]);
    }

    static boolean hidesDebug() {
        return !disabled && RuntimeModuleRegistry.isActive("f3") && GAME.isDebugOpen();
    }

    static Object chatMessage(Object message) {
        RuntimeModule chat = RuntimeModuleRegistry.get("chat");
        return !disabled && chat.isActive() && chat.option("time") ? GAME.stampTime(message) : message;
    }

    static void pollInput() {
        if (!disabled && canvas != null) PLATFORM.pollInput();
    }

    static void render() {
        if (disabled) return;
        try {
            pollInput();
            renderFrame();
        } catch (Throwable failure) {
            disabled = true;
            GameHooks.zoomProgress = 0F;
            GameHooks.fullBrightness = false;
            GameHooks.customCrosshair = false;
            GameHooks.customEffects = false;
            if (view != View.NONE) close();
            System.err.println("[nightverix-runtime] interfaz desactivada tras un error: " + failure);
            failure.printStackTrace();
        }
    }

    private static void renderFrame() {
        if (!PLATFORM.refresh()) return;
        if (canvas == null) initialize();

        long now = System.nanoTime();
        METER.frame(now);
        GAME.readFrame();
        applyGameModules();

        boolean editing = view == View.EDITOR;
        boolean showHud = GAME.worldLoaded && !GAME.interfaceHidden && (!GAME.screenOpen || GAME.chatOpen) && hud.hasContent();
        boolean showDebug = GAME.worldLoaded && GAME.debugOpen && !GAME.hudHidden && !GAME.screenOpen
                && view == View.NONE && RuntimeModuleRegistry.isActive("f3");
        if (view == View.NONE && !showHud && !showDebug) {
            if (GAME.worldLoaded && hud.movesGameElements()) hud.update(now, false);
            return;
        }

        int width = PLATFORM.width();
        int height = PLATFORM.height();
        if (view != View.NONE) INPUT.beginFrame(PLATFORM.cursorX(), PLATFORM.cursorY(), METER.delta);

        hud.update(now, view != View.NONE);
        STATE.save();
        try {
            STATE.disableAlphaTest();
            canvas.begin(width, height);
            if (showHud && !editing) hud.draw(width, height, false);
            if (showDebug) hud.drawDebugPanel(height);
            if (view == View.MENU) drawMenu(width, height);
            else if (editing && editor.draw(width, height)) showMenu();
            canvas.end();
        } finally {
            canvas.clearClip();
            STATE.restore();
        }
    }

    private static void drawMenu(int width, int height) {
        canvas.captureBackdrop();
        MenuView.Result result = menu.draw(width, height);
        if (result == MenuView.Result.CLOSE) close();
        else if (result == MenuView.Result.EDIT) showEditor();
    }

    private static void initialize() {
        long started = System.nanoTime();
        canvas = new UiCanvas();
        STATE.save();
        try {
            canvas.initialize(STATE);
        } finally {
            STATE.restore();
        }
        hud = new HudLayer(GAME, METER, canvas);
        elements = new GameElements(GAME, hud);
        menu = new MenuView(canvas, INPUT, hud);
        editor = new EditorView(canvas, INPUT, hud);
        System.err.printf("[nightverix-runtime] interfaz lista en %d ms (Mayús derecha para abrir).%n",
                (System.nanoTime() - started) / 1_000_000L);
    }

    private static void applyGameModules() {
        boolean playing = GAME.worldLoaded && !GAME.screenOpen && view == View.NONE;
        boolean zooming = playing && RuntimeModuleRegistry.isActive("zoom")
                && PLATFORM.keyDown(ZOOM_KEY);
        GameHooks.zoomProgress = Theme.approach(GameHooks.zoomProgress, zooming ? 1F : 0F, METER.delta, ZOOM_SPEED);
        GameHooks.fullBrightness = RuntimeModuleRegistry.isActive("fullbright");
        GameHooks.customCrosshair = RuntimeModuleRegistry.isActive("pointer") && !GAME.interfaceHidden;
        GameHooks.customEffects = RuntimeModuleRegistry.isActive("potions") && !GAME.interfaceHidden;
        GameHooks.extendedChatHistory = RuntimeModuleRegistry.isActive("chat")
                && RuntimeModuleRegistry.get("chat").option("history");

        if (!GAME.worldLoaded) return;
        applyHitboxes();
        applyParticles();
    }

    private static void applyHitboxes() {
        RuntimeModuleRegistry.Settings settings = RuntimeModuleRegistry.settings();
        boolean show = RuntimeModuleRegistry.isActive("hitbox");
        if (show == settings.hitboxesShown && (hitboxesApplied || GAME.remembersHitboxes())) return;
        hitboxesApplied = true;
        settings.hitboxesShown = show;
        GAME.showHitboxes(show);
        RuntimeModuleRegistry.markDirty();
    }

    private static void applyParticles() {
        RuntimeModuleRegistry.Settings settings = RuntimeModuleRegistry.settings();
        if (RuntimeModuleRegistry.isActive("particles")) {
            if (particlesReduced) return;
            if (settings.previousParticles < 0) settings.previousParticles = GAME.particles();
            GAME.setParticles(2);
            particlesReduced = true;
        } else if (settings.previousParticles >= 0) {
            GAME.setParticles(settings.previousParticles);
            settings.previousParticles = -1;
            particlesReduced = false;
        } else {
            return;
        }
        RuntimeModuleRegistry.markDirty();
    }

    private static void open() {
        INPUT.reset();
        showMenu();
        GAME.releaseInput();
        PLATFORM.releaseCursor();
    }

    private static void close() {
        view = View.NONE;
        PLATFORM.captureCursor();
        GAME.captureInput();
        hud.refresh();
        RuntimeModuleRegistry.saveIfDirty();
    }

    private static void goBack() {
        if (view == View.EDITOR) showMenu();
        else if (!menu.goBack()) close();
    }

    private static void showMenu() {
        view = View.MENU;
        menu.open();
        hud.refresh();
    }

    private static void showEditor() {
        view = View.EDITOR;
        editor.open();
        hud.refresh();
        RuntimeModuleRegistry.saveIfDirty();
    }
}
