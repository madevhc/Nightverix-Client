package net.nightverix.runtime;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;

final class NightverixTransformPipeline {
    /** GL_ONE_MINUS_DST_COLOR: solo se usa justo antes de dibujar la mira. */
    private static final int CROSSHAIR_BLEND_FACTOR = 775;

    private static final int NO_GRAPHICS = -1;
    private static final int CHAT_HISTORY = 100;
    private static final int EXTENDED_CHAT_HISTORY = 1_000;
    /** Hasta la 1.20.4, Forge dibuja el texto de F3 por su cuenta. */
    private static final String[] FORGE_OVERLAYS = {
            "net.minecraftforge.client.gui.ForgeIngameGui",
            "net.minecraftforge.client.gui.overlay.ForgeGui",
            "net.neoforged.neoforge.client.gui.overlay.ExtendedGui"};

    private final GameNames names;
    private final String entryClass;
    private final Map<String, List<Patch>> patches = new HashMap<>();

    NightverixTransformPipeline(GameNames names) {
        this.names = names;
        if (names.isLegacy()) {
            entryClass = names.name("Minecraft");
            patchLegacyGame();
        } else {
            entryClass = names.name("RenderSystem");
            patchModernGame();
        }
    }

    /** Minecraft 1.16.5 y posteriores, con LWJGL 3. */
    private void patchModernGame() {
        patch("RenderSystem.flipFrame", this::drawBeforeSwap);
        boolean groupsInput = names.has("KeyEvent");
        patch("MouseHandler.onButton", next -> returnEarly(next, "mouseButton",
                groupsInput ? accessor(3, "MouseButtonInfo", "button") : local(Opcodes.ILOAD, 3, Opcodes.I2D),
                local(Opcodes.ILOAD, 4, Opcodes.I2D)));
        patch("MouseHandler.onScroll", next -> returnEarly(next, "scroll", local(Opcodes.DLOAD, 5, Opcodes.NOP)));
        patch("MouseHandler.onMove", next -> returnEarly(next, "consumesInput"));
        patch("MouseHandler.handleAccumulatedMovement", next -> returnEarly(next, "consumesInput"));
        patch("KeyboardHandler.keyPress", next -> groupsInput
                ? returnEarly(next, "key", accessor(4, "KeyEvent", "key"), accessor(4, "KeyEvent", "scancode"),
                        local(Opcodes.ILOAD, 3, Opcodes.I2D))
                : returnEarly(next, "key", local(Opcodes.ILOAD, 3, Opcodes.I2D), local(Opcodes.ILOAD, 4, Opcodes.I2D),
                        local(Opcodes.ILOAD, 5, Opcodes.I2D)));
        patch("GameRenderer.getFov", next -> zoomView(next, 3));
        patch("LightTexture.updateLightTexture", this::brightenWorld);
        patch("Gui.renderCrosshair", next -> returnEarly(next, "hidesCrosshair"));
        patch("Gui.renderEffects", next -> returnEarly(next, "hidesEffects"));

        patch("Gui.displayScoreboardSidebar", next -> trackElement(next, "scoreboard", 1));
        patch("BossHealthOverlay.render", next -> trackElement(next, "bossbar", 1));
        patch("ChatComponent.render", next -> trackElement(next, "chat", NO_GRAPHICS));
        patch("GuiGraphics.fill", next -> returnEarly(next, "fill", rectangle(1)));
        patch("ChatComponent.addMessage", this::replaceChatMessage);
        extendChatHistory("ChatComponent", "ChatComponent.render");
        patch("DebugOverlay.drawGameInformation", next -> returnEarly(next, "hidesDebug"));
        patch("DebugOverlay.drawSystemInformation", next -> returnEarly(next, "hidesDebug"));
        patch("DebugOverlay.renderLines", next -> returnEarly(next, "hidesDebug"));
        for (String overlay : FORGE_OVERLAYS) {
            patch(overlay, (method, descriptor) -> method.equals("renderHUDText"), next -> returnEarly(next, "hidesDebug"));
        }
    }

    /** Minecraft 1.12.2 y anteriores, con LWJGL 2. */
    private void patchLegacyGame() {
        patch("Minecraft.updateDisplay", this::drawBeforeSwap);
        patch("Minecraft.runTick", this::watchInput);
        patch("EntityRenderer.getFOVModifier", next -> zoomView(next, 2));
        patch("EntityRenderer.updateLightmap", this::brightenLegacyWorld);
        patch("GuiIngame.renderAttackIndicator", next -> returnEarly(next, "hidesCrosshair"));
        patch("GuiIngame.showCrosshair", next -> returnEarly(next, "hidesCrosshair", Opcodes.ICONST_0));
        if (!names.has("GuiIngame.renderAttackIndicator") && !names.has("GuiIngame.showCrosshair")) {
            patch("GuiIngame.renderGameOverlay", this::flattenCrosshair);
        }
        patch("GuiIngame.renderPotionEffects", next -> returnEarly(next, "hidesEffects"));

        patch("GuiIngame.renderScoreboard", next -> trackElement(next, "scoreboard", NO_GRAPHICS));
        patch("GuiIngame.renderBossHealth", next -> trackElement(next, "bossbar", NO_GRAPHICS));
        patch("GuiBossOverlay.renderBossHealth", next -> trackElement(next, "bossbar", NO_GRAPHICS));
        patch("GuiNewChat.drawChat", next -> trackElement(next, "chat", NO_GRAPHICS));
        patch("Gui.drawRect", next -> returnEarly(next, "fill", rectangle(0)));
        patch("GuiNewChat.printChatMessage", this::replaceChatMessage);
        extendChatHistory("GuiNewChat", "GuiNewChat.drawChat");
        if (names.has("GuiOverlayDebug.renderDebugInfoLeft")) {
            patch("GuiOverlayDebug.renderDebugInfoLeft", next -> returnEarly(next, "hidesDebug"));
            patch("GuiOverlayDebug.renderDebugInfoRight", next -> returnEarly(next, "hidesDebug"));
        } else {
            patch("GuiIngame.renderGameOverlay", this::hideInlineDebug);
        }
    }

    boolean handles(String className) {
        return patches.containsKey(className);
    }

    byte[] apply(String className, byte[] original, ClassLoader loader) {
        List<Patch> methods = patches.get(className);
        if (methods == null) return original;
        if (entryClass.equals(className)) NightverixHooks.useGameLoader(loader);

        Set<Patch> applied = new HashSet<>();
        ClassReader reader = new ClassReader(original);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor next = super.visitMethod(access, name, descriptor, signature, exceptions);
                for (Patch patch : methods) {
                    if (!patch.target.test(name, descriptor)) continue;
                    applied.add(patch);
                    next = patch.change.apply(next);
                }
                return next;
            }
        }, 0);
        if (applied.size() < methods.size()) {
            System.err.printf("[nightverix-runtime] %s: %d de %d enganches encontrados%n",
                    className, applied.size(), methods.size());
        }
        return writer.toByteArray();
    }

    private void patch(String method, Function<MethodVisitor, MethodVisitor> change) {
        if (!names.has(method)) return;
        String owner = names.name(method.substring(0, method.indexOf('.')));
        patch(owner, (name, descriptor) -> names.matches(method, name, descriptor), change);
    }

    private void patch(String className, BiPredicate<String, String> target, Function<MethodVisitor, MethodVisitor> change) {
        patches.computeIfAbsent(className, ignored -> new ArrayList<>()).add(new Patch(target, change));
    }

    /** El límite de 100 mensajes está escrito en varios métodos del chat, distintos según la versión. */
    private void extendChatHistory(String chat, String render) {
        patch(names.name(chat), (method, descriptor) -> !method.equals("<init>") && !names.matches(render, method, descriptor),
                next -> new HookingVisitor(next) {
                    @Override
                    public void visitIntInsn(int opcode, int operand) {
                        super.visitIntInsn(opcode, operand);
                        if (opcode != Opcodes.BIPUSH || operand != CHAT_HISTORY) return;
                        callHook("extendsChatHistory");
                        unboxBoolean();
                        super.visitIntInsn(Opcodes.SIPUSH, EXTENDED_CHAT_HISTORY - CHAT_HISTORY);
                        super.visitInsn(Opcodes.IMUL);
                        super.visitInsn(Opcodes.IADD);
                    }
                });
    }

    private static final class Patch {
        final BiPredicate<String, String> target;
        final Function<MethodVisitor, MethodVisitor> change;

        Patch(BiPredicate<String, String> target, Function<MethodVisitor, MethodVisitor> change) {
            this.target = target;
            this.change = change;
        }
    }

    private MethodVisitor drawBeforeSwap(MethodVisitor next) {
        return new HookingVisitor(next) {
            @Override
            public void visitMethodInsn(int opcode, String owner, String method, String descriptor, boolean isInterface) {
                boolean swapsBuffers = "org/lwjgl/glfw/GLFW".equals(owner) && "glfwSwapBuffers".equals(method)
                        || "org/lwjgl/opengl/Display".equals(owner) && "update".equals(method);
                if (swapsBuffers) {
                    callHook("render");
                    super.visitInsn(Opcodes.POP);
                }
                super.visitMethodInsn(opcode, owner, method, descriptor, isInterface);
            }
        };
    }

    /** @param worldViewIndex variable que indica si se está dibujando el mundo o la mano */
    private MethodVisitor zoomView(MethodVisitor next, int worldViewIndex) {
        return new HookingVisitor(next) {
            @Override
            public void visitCode() {
                super.visitCode();
                callHook("beginFieldOfView", local(Opcodes.ILOAD, worldViewIndex, Opcodes.I2D));
                super.visitInsn(Opcodes.POP);
            }

            @Override
            public void visitInsn(int opcode) {
                if (opcode == Opcodes.FRETURN) replaceNumber("fieldOfView", "Float", "float", "F");
                if (opcode == Opcodes.DRETURN) replaceNumber("fieldOfView", "Double", "double", "D");
                super.visitInsn(opcode);
            }
        };
    }

    private MethodVisitor brightenWorld(MethodVisitor next) {
        String options = names.internalName("Options");
        boolean hasOptionObjects = names.has("OptionInstance");
        String option = hasOptionObjects ? names.internalName("OptionInstance") : "";
        return new HookingVisitor(next) {
            private boolean readingGamma;

            @Override
            public void visitFieldInsn(int opcode, String owner, String field, String descriptor) {
                super.visitFieldInsn(opcode, owner, field, descriptor);
                if (!hasOptionObjects && options.equals(owner) && names.name("Options.gammaValue").equals(field)) {
                    replaceNumber("brightness", "Double", "double", "D");
                }
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String method, String descriptor, boolean isInterface) {
                super.visitMethodInsn(opcode, owner, method, descriptor, isInterface);
                if (!hasOptionObjects) return;
                if (options.equals(owner)) {
                    readingGamma = names.name("Options.gamma").equals(method);
                } else if (readingGamma && option.equals(owner) && names.name("OptionInstance.get").equals(method)) {
                    readingGamma = false;
                    replaceTop("brightness");
                }
            }
        };
    }

    private MethodVisitor watchInput(MethodVisitor next) {
        return new HookingVisitor(next) {
            @Override
            public void visitCode() {
                super.visitCode();
                callHook("tick");
                super.visitInsn(Opcodes.POP);
            }
        };
    }

    private MethodVisitor brightenLegacyWorld(MethodVisitor next) {
        String settings = names.internalName("GameSettings");
        return new HookingVisitor(next) {
            @Override
            public void visitFieldInsn(int opcode, String owner, String field, String descriptor) {
                super.visitFieldInsn(opcode, owner, field, descriptor);
                if (settings.equals(owner) && names.name("GameSettings.gammaSetting").equals(field)) {
                    replaceNumber("brightness", "Float", "float", "F");
                }
            }
        };
    }

    /** En la 1.7.10 la mira no tiene un método propio: se dibuja con altura cero cuando hay otra. */
    private MethodVisitor flattenCrosshair(MethodVisitor next) {
        return new HookingVisitor(next) {
            private boolean crosshairNext;

            @Override
            public void visitIntInsn(int opcode, int operand) {
                super.visitIntInsn(opcode, operand);
                if (operand == CROSSHAIR_BLEND_FACTOR) crosshairNext = true;
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String method, String descriptor, boolean isInterface) {
                if (crosshairNext && names.matches("Gui.drawTexturedModalRect", method, descriptor)) {
                    crosshairNext = false;
                    callHook("hidesCrosshair");
                    unboxBoolean();
                    super.visitInsn(Opcodes.ICONST_1);
                    super.visitInsn(Opcodes.IXOR);
                    super.visitInsn(Opcodes.IMUL);
                }
                super.visitMethodInsn(opcode, owner, method, descriptor, isInterface);
            }
        };
    }

    /** En la 1.7.10 el texto de F3 tampoco tiene un método propio. */
    private MethodVisitor hideInlineDebug(MethodVisitor next) {
        String settings = names.internalName("GameSettings");
        return new HookingVisitor(next) {
            @Override
            public void visitFieldInsn(int opcode, String owner, String field, String descriptor) {
                super.visitFieldInsn(opcode, owner, field, descriptor);
                if (!settings.equals(owner) || !names.name("GameSettings.showDebugInfo").equals(field)) return;
                callHook("hidesDebug");
                unboxBoolean();
                super.visitInsn(Opcodes.ICONST_1);
                super.visitInsn(Opcodes.IXOR);
                super.visitInsn(Opcodes.IAND);
            }
        };
    }

    private MethodVisitor replaceChatMessage(MethodVisitor next) {
        String message = names.internalName(names.isLegacy() ? "IChatComponent" : "Component");
        return new HookingVisitor(next) {
            @Override
            public void visitCode() {
                super.visitCode();
                super.visitVarInsn(Opcodes.ALOAD, 1);
                replaceTop("chatMessage");
                super.visitTypeInsn(Opcodes.CHECKCAST, message);
                super.visitVarInsn(Opcodes.ASTORE, 1);
            }
        };
    }

    /**
     * Avisa cuando el juego empieza y termina de dibujar un elemento suyo, para moverlo o esconderlo.
     *
     * @param graphicsIndex variable con el objeto que usa el juego para dibujar, o NO_GRAPHICS
     */
    private static MethodVisitor trackElement(MethodVisitor next, String element, int graphicsIndex) {
        return new HookingVisitor(next) {
            @Override
            public void visitCode() {
                super.visitCode();
                callHookWithObjects("beginElement",
                        visitor -> visitor.visitLdcInsn(element),
                        visitor -> visitor.visitVarInsn(Opcodes.ALOAD, 0),
                        visitor -> {
                            if (graphicsIndex == NO_GRAPHICS) visitor.visitInsn(Opcodes.ACONST_NULL);
                            else visitor.visitVarInsn(Opcodes.ALOAD, graphicsIndex);
                        });
                returnIfTrue(Opcodes.NOP);
            }

            @Override
            public void visitInsn(int opcode) {
                if (opcode == Opcodes.RETURN) {
                    callHook("endElement");
                    super.visitInsn(Opcodes.POP);
                }
                super.visitInsn(opcode);
            }
        };
    }

    private static Argument[] rectangle(int firstIndex) {
        Argument[] edges = new Argument[4];
        for (int index = 0; index < edges.length; index++) {
            edges[index] = local(Opcodes.ILOAD, firstIndex + index, Opcodes.I2D);
        }
        return edges;
    }

    private static MethodVisitor returnEarly(MethodVisitor next, String hook, Argument... arguments) {
        return returnEarly(next, hook, Opcodes.NOP, arguments);
    }

    /** @param result instrucción que deja en la pila lo que devuelve el método, o NOP si no devuelve nada */
    private static MethodVisitor returnEarly(MethodVisitor next, String hook, int result, Argument... arguments) {
        return new HookingVisitor(next) {
            @Override
            public void visitCode() {
                super.visitCode();
                callHook(hook, arguments);
                returnIfTrue(result);
            }
        };
    }

    private static Argument local(int load, int index, int conversion) {
        return visitor -> {
            visitor.visitVarInsn(load, index);
            visitor.visitInsn(conversion);
        };
    }

    private Argument accessor(int index, String owner, String method) {
        String key = owner + '.' + method;
        return visitor -> {
            visitor.visitVarInsn(Opcodes.ALOAD, index);
            visitor.visitMethodInsn(Opcodes.INVOKEVIRTUAL, names.internalName(owner), names.name(key), "()I", false);
            visitor.visitInsn(Opcodes.I2D);
        };
    }

    /** Deja en la pila un double, o un objeto si el enganche recibe objetos. */
    @FunctionalInterface
    private interface Argument {
        void load(MethodVisitor visitor);
    }

    private abstract static class HookingVisitor extends MethodVisitor {
        private static final String FUNCTION = "java/util/function/BiFunction";

        HookingVisitor(MethodVisitor next) {
            super(Opcodes.ASM9, next);
        }

        final void callHook(String hook, Argument... arguments) {
            loadHooks();
            mv.visitLdcInsn(hook);
            mv.visitIntInsn(Opcodes.BIPUSH, arguments.length);
            mv.visitIntInsn(Opcodes.NEWARRAY, Opcodes.T_DOUBLE);
            for (int index = 0; index < arguments.length; index++) {
                mv.visitInsn(Opcodes.DUP);
                mv.visitIntInsn(Opcodes.BIPUSH, index);
                arguments[index].load(mv);
                mv.visitInsn(Opcodes.DASTORE);
            }
            apply();
        }

        final void callHookWithObjects(String hook, Argument... arguments) {
            loadHooks();
            mv.visitLdcInsn(hook);
            mv.visitIntInsn(Opcodes.BIPUSH, arguments.length);
            mv.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object");
            for (int index = 0; index < arguments.length; index++) {
                mv.visitInsn(Opcodes.DUP);
                mv.visitIntInsn(Opcodes.BIPUSH, index);
                arguments[index].load(mv);
                mv.visitInsn(Opcodes.AASTORE);
            }
            apply();
        }

        final void unboxBoolean() {
            mv.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Boolean");
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Boolean", "booleanValue", "()Z", false);
        }

        /** @param result lo mismo que en returnEarly */
        final void returnIfTrue(int result) {
            unboxBoolean();
            Label proceed = new Label();
            mv.visitJumpInsn(Opcodes.IFEQ, proceed);
            mv.visitInsn(result);
            mv.visitInsn(result == Opcodes.NOP ? Opcodes.RETURN : Opcodes.IRETURN);
            mv.visitLabel(proceed);
            mv.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
            mv.visitInsn(Opcodes.NOP);
        }

        final void replaceTop(String hook) {
            loadHooks();
            mv.visitInsn(Opcodes.SWAP);
            mv.visitLdcInsn(hook);
            mv.visitInsn(Opcodes.SWAP);
            apply();
        }

        /** Pasa por el enganche el número que hay en lo alto de la pila. */
        final void replaceNumber(String hook, String box, String primitive, String type) {
            String owner = "java/lang/" + box;
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, owner, "valueOf", "(" + type + ")L" + owner + ";", false);
            replaceTop(hook);
            mv.visitTypeInsn(Opcodes.CHECKCAST, owner);
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, primitive + "Value", "()" + type, false);
        }

        private void loadHooks() {
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "getProperties", "()Ljava/util/Properties;", false);
            mv.visitLdcInsn(NightverixHooks.PROPERTY);
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/Properties", "get",
                    "(Ljava/lang/Object;)Ljava/lang/Object;", false);
            mv.visitTypeInsn(Opcodes.CHECKCAST, FUNCTION);
        }

        private void apply() {
            mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, FUNCTION, "apply",
                    "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", true);
        }
    }
}
