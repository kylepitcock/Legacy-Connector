package org.kylepitcock.legacyconnector.v1_12_2.client;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import net.neoforged.fml.loading.ImmediateWindowHandler;
import net.neoforged.fml.loading.progress.ProgressMeter;
import net.neoforged.fml.loading.progress.StartupNotificationManager;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;

/** Repainters for the early window only while the initial pack-open call owns the render thread. */
public final class EarlyPackProgress {
    private static final long INTERVAL = 100_000_000L;
    private static final ThreadLocal<State> ACTIVE = new ThreadLocal<>();
    private static final class State { long next; ProgressMeter meter; Runnable repaint; long window; boolean ticking; Object provider; sun.misc.Unsafe unsafe; long widthOffset; long heightOffset; String stage; int total; }
    private EarlyPackProgress() {}

    public static void begin() {
        State state = new State();
        bindNativeRepaint(state);
        ACTIVE.set(state);
    }

    public static void stage(String label, int total) {
        State state = ACTIVE.get();
        if (state == null || state.repaint == null) return;
        try {
            if (state.meter != null) state.meter.complete();
            state.stage = label;
            state.total = total;
            state.meter = StartupNotificationManager.addProgressBar(label, Math.max(1, total));
            state.next = 0;
        } catch (RuntimeException | LinkageError ignored) { state.meter = null; }
    }

    public static void tick(int visited) {
        State state = ACTIVE.get();
        if (state == null || state.ticking || System.nanoTime() < state.next) return;
        state.next = System.nanoTime() + INTERVAL;
        state.ticking = true;
        try {
            if (state.meter != null) {
                state.meter.setAbsolute(visited);
                state.meter.label(state.stage + ": " + visited + "/" + state.total);
            }
            // Poll before saving GL state: a resize can recreate Minecraft framebuffer objects.
            GLFW.glfwPollEvents();
            if (state.repaint != null && GLFW.glfwGetCurrentContext() == state.window) {
                updateFramebufferSize(state);
                repaint(state.repaint);
            }
        } catch (RuntimeException | LinkageError ignored) {
            // A disabled or different early window cannot repaint here; loading still proceeds.
        } finally { state.ticking = false; }
    }

    /** NeoForge's public tick polls events as part of painting. The stock 4.0 display exposes no
     * repaint-only API, so bind its own runnable only when the exact expected provider and handoff
     * fields are present. Other providers still poll events but never use this private bridge. */
    private static void bindNativeRepaint(State state) {
        try {
            var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            unsafeField.setAccessible(true);
            var unsafe = (sun.misc.Unsafe) unsafeField.get(null);
            var providerField = ImmediateWindowHandler.class.getDeclaredField("provider");
            if (!Modifier.isStatic(providerField.getModifiers()) || providerField.getType().isPrimitive()) return;
            Object provider = unsafe.getObject(unsafe.staticFieldBase(providerField), unsafe.staticFieldOffset(providerField));
            if (provider == null || !provider.getClass().getName().equals("net.neoforged.fml.earlydisplay.DisplayWindow")) return;
            var owner = provider.getClass();
            var descriptor = owner.getModule().getDescriptor();
            if (descriptor == null || !"fml_earlydisplay".equals(descriptor.name())
                    || !"4.0.45".equals(descriptor.rawVersion().orElse(""))) return;
            Field tickField = owner.getDeclaredField("windowTick");
            Field repaintField = owner.getDeclaredField("repaintTick");
            Field windowField = owner.getDeclaredField("window");
            Field widthField = owner.getDeclaredField("fbWidth");
            Field heightField = owner.getDeclaredField("fbHeight");
            if (Modifier.isStatic(tickField.getModifiers()) || tickField.getType().isPrimitive()
                    || Modifier.isStatic(repaintField.getModifiers()) || repaintField.getType() != Runnable.class
                    || Modifier.isStatic(windowField.getModifiers()) || windowField.getType() != long.class
                    || Modifier.isStatic(widthField.getModifiers()) || widthField.getType() != int.class
                    || Modifier.isStatic(heightField.getModifiers()) || heightField.getType() != int.class) return;
            if (unsafe.getObject(provider, unsafe.objectFieldOffset(tickField)) != null) return; // still on its own thread
            Object repaint = unsafe.getObject(provider, unsafe.objectFieldOffset(repaintField));
            long window = unsafe.getLong(provider, unsafe.objectFieldOffset(windowField));
            if (repaint instanceof Runnable runnable && window != 0L && GLFW.glfwGetCurrentContext() == window) {
                state.window = window;
                state.provider = provider;
                state.unsafe = unsafe;
                state.widthOffset = unsafe.objectFieldOffset(widthField);
                state.heightOffset = unsafe.objectFieldOffset(heightField);
                state.repaint = runnable;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
    }

    private static void updateFramebufferSize(State state) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer width = stack.mallocInt(1), height = stack.mallocInt(1);
            GLFW.glfwGetFramebufferSize(state.window, width, height);
            if (width.get(0) > 0 && height.get(0) > 0) {
                state.unsafe.putInt(state.provider, state.widthOffset, width.get(0));
                state.unsafe.putInt(state.provider, state.heightOffset, height.get(0));
            }
        }
    }

    private static void repaint(Runnable repaint) {
        // EarlyDisplay paints with direct OpenGL calls. Restore the bindings and values it changes,
        // since callers of the legacy model loaders may use RenderSystem's cached state afterwards.
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int draw = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
            int read = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
            int program = GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM);
            int vao = GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING);
            int buffer = GL11C.glGetInteger(GL15C.GL_ARRAY_BUFFER_BINDING);
            int copyRead = GL11C.glGetInteger(GL31C.GL_COPY_READ_BUFFER);
            int active = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
            boolean blend = GL11C.glIsEnabled(GL11C.GL_BLEND);
            int srcRgb = GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB);
            int dstRgb = GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB);
            int srcAlpha = GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA);
            int dstAlpha = GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
            int texture0 = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
            IntBuffer viewport = stack.mallocInt(4);
            FloatBuffer clear = stack.mallocFloat(4);
            GL11C.glGetIntegerv(GL11C.GL_VIEWPORT, viewport);
            GL11C.glGetFloatv(GL11C.GL_COLOR_CLEAR_VALUE, clear);
            try {
                repaint.run();
            } finally {
                GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, draw);
                GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, read);
                GL20C.glUseProgram(program);
                GL30C.glBindVertexArray(vao);
                GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, buffer);
                GL15C.glBindBuffer(GL31C.GL_COPY_READ_BUFFER, copyRead);
                GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
                GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture0);
                GL13C.glActiveTexture(active);
                GL14C.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
                if (blend) GL11C.glEnable(GL11C.GL_BLEND); else GL11C.glDisable(GL11C.GL_BLEND);
                GL11C.glViewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
                GL11C.glClearColor(clear.get(0), clear.get(1), clear.get(2), clear.get(3));
            }
        }
    }

    public static void end() {
        State state = ACTIVE.get();
        ACTIVE.remove();
        if (state != null && state.meter != null) try {
            state.meter.complete();
        } catch (RuntimeException | LinkageError ignored) { }
    }
}
