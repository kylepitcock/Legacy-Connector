package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;

/** A mod's copy of 1.7.10's IntCache hands out new arrays; methods that do anything else stay. */
class IntArrayPoolsTest {
    public static class Pool {
        public final List<int[]> free = new ArrayList<>();
        public final List<int[]> used = new ArrayList<>();

        public int[] get(int size) {
            int[] a = free.isEmpty() ? new int[256] : free.remove(free.size() - 1);
            used.add(a);
            return a;
        }

        public int[] other(int size) {
            return new int[size];
        }
    }

    @Test
    void poolReturnsNewArrays() throws Exception {
        ClassNode node = new ClassNode();
        try (InputStream in = Pool.class.getResourceAsStream("IntArrayPoolsTest$Pool.class")) {
            new ClassReader(in.readAllBytes()).accept(node, 0);
        }
        assertEquals(1, IntArrayPools.apply(node));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        node.accept(writer);
        byte[] bytes = writer.toByteArray();
        Class<?> cls = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() {
                return defineClass(Pool.class.getName(), bytes, 0, bytes.length);
            }

            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                return name.equals(Pool.class.getName()) ? define() : super.loadClass(name, resolve);
            }
        }.loadClass(Pool.class.getName());
        Object pool = cls.getDeclaredConstructor().newInstance();
        var get = cls.getMethod("get", int.class);
        int[] first = (int[]) get.invoke(pool, 4);
        assertEquals(256, first.length);
        assertNotSame(first, get.invoke(pool, 4));
        assertEquals(1000, ((int[]) get.invoke(pool, 1000)).length);
        assertEquals(List.of(), cls.getField("used").get(pool));
    }
}
