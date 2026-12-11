package org.kylepitcock.legacyconnector.loader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.EnumSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Finds the features of a legacy jar that only work with an optional modern mod installed, so the player can be told at startup.
 * Reads the jar's own bytecode: no mod declares any of this.
 */
public final class OptionalModNeeds {
    public enum Need {
        /**
         * Resizes players, which is applied through Pehkui. Moving only the camera ({@code eyeHeight}) does not count: fake players
         * and ducts do that. Only detected in 1.7.10's names.
         */
        PEHKUI("Pehkui is not installed, so size changes from these mods will not work: {0}. Install Pehkui to enable them."),
        /** Has items worn in Baubles slots, which are Curios slots on 1.21.1. */
        CURIOS("Curios is not installed, so wearable items (rings, amulets, belts) from these mods cannot be equipped: {0}. "
                + "Install Curios API to enable them.");

        private final String message;

        Need(String message) {
            this.message = message;
        }

        /** The startup warning; {0} is the list of affected mods. */
        public String message() {
            return message;
        }
    }

    private static final Set<String> PLAYERS = Set.of("net/minecraft/entity/player/EntityPlayer", "net/minecraft/entity/player/EntityPlayerMP",
            "net/minecraft/client/entity/EntityPlayerSP", "net/minecraft/client/entity/EntityClientPlayerMP",
            "net/minecraft/client/entity/AbstractClientPlayer");
    /** {@code Entity.setSize}: protected, so a mod resizing a player calls it on one or reaches it by reflection with this name. */
    private static final String SET_SIZE = "func_70105_a";

    private OptionalModNeeds() {}

    /** The needs of {@code jar} among {@code wanted}; empty when it cannot be read. */
    public static Set<Need> scan(Path jar, Set<Need> wanted) {
        Set<Need> found = EnumSet.noneOf(Need.class);
        if (wanted.isEmpty()) return found;
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements() && !found.containsAll(wanted)) {
                ZipEntry entry = entries.nextElement();
                // the Baubles API itself, which many mods carry a copy of, is not a use of it
                if (!entry.getName().endsWith(".class") || entry.getName().startsWith("baubles/")) continue;
                byte[] bytes;
                try (InputStream in = zip.getInputStream(entry)) {
                    bytes = in.readAllBytes();
                }
                scanClass(bytes, wanted, found);
            }
        } catch (IOException | RuntimeException ignored) {
            // unreadable jar or class: no warning; translation reports real problems
        }
        return found;
    }

    static void scanClass(byte[] bytes, Set<Need> wanted, Set<Need> found) {
        String raw = new String(bytes, StandardCharsets.ISO_8859_1);
        boolean size = wanted.contains(Need.PEHKUI) && !found.contains(Need.PEHKUI) && raw.contains(SET_SIZE);
        boolean baubles = wanted.contains(Need.CURIOS) && !found.contains(Need.CURIOS) && raw.contains("baubles/api/");
        if (!size && !baubles) return;
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                if (!baubles || interfaces == null) return;
                for (String i : interfaces) {
                    // IBauble and Baubles Expanded's IBaubleExpanded
                    if (i.startsWith("baubles/api/") && i.substring(i.lastIndexOf('/') + 1).startsWith("IBauble")) found.add(Need.CURIOS);
                }
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                if (!size) return null;
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean isInterface) {
                        if (method.equals(SET_SIZE) && PLAYERS.contains(owner)) found.add(Need.PEHKUI);
                    }

                    @Override
                    public void visitLdcInsn(Object value) {
                        if (SET_SIZE.equals(value)) found.add(Need.PEHKUI);
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }
}
