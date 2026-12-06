package net.minecraftforge.fml.repackage.com.nothome.delta;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.file.Files;

/** Applies the GDIFF v4 binary patches used by Forge 1.12 coremods. */
public class GDiffPatcher {
    public GDiffPatcher() {}

    public void patch(File sourceFile, File patchFile, File outputFile) throws IOException {
        try (RandomAccessFile file = new RandomAccessFile(sourceFile, "r");
             InputStream patch = Files.newInputStream(patchFile.toPath());
             OutputStream out = Files.newOutputStream(outputFile.toPath())) {
            patch(new SeekableSource() {
                public void seek(long position) throws IOException { file.seek(position); }
                public int read(ByteBuffer target) throws IOException {
                    byte[] data = new byte[Math.min(target.remaining(), 8192)];
                    int n = file.read(data);
                    if (n > 0) target.put(data, 0, n);
                    return n;
                }
                public void close() {}
            }, patch, out);
        }
    }

    public void patch(byte[] source, InputStream patch, OutputStream out) throws IOException {
        patch(new SeekableSource() {
            int position;
            public void seek(long p) throws IOException {
                if (p < 0 || p > source.length) throw new IOException("Invalid GDIFF source offset " + p);
                position = (int) p;
            }
            public int read(ByteBuffer target) {
                if (position == source.length) return -1;
                int n = Math.min(target.remaining(), source.length - position);
                target.put(source, position, n);
                position += n;
                return n;
            }
            public void close() {}
        }, patch, out);
    }

    public byte[] patch(byte[] source, byte[] patch) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        patch(source, new ByteArrayInputStream(patch), out);
        return out.toByteArray();
    }

    public void patch(SeekableSource source, InputStream patch, OutputStream out) throws IOException {
        DataInputStream in = new DataInputStream(patch);
        if (in.readUnsignedByte() != 0xd1 || in.readUnsignedByte() != 0xff || in.readUnsignedByte() != 0xd1
                || in.readUnsignedByte() != 0xff || in.readUnsignedByte() != 4) throw new PatchException("Invalid GDIFF v4 header");
        byte[] buffer = new byte[8192];
        while (true) {
            int command = in.readUnsignedByte();
            if (command == 0) return;
            if (command <= 246) { append(in, out, command, buffer); continue; }
            if (command == 247) { append(in, out, in.readUnsignedShort(), buffer); continue; }
            if (command == 248) { append(in, out, in.readInt(), buffer); continue; }
            long offset = command <= 251 ? in.readUnsignedShort() : command <= 254 ? in.readInt() : in.readLong();
            int length = switch (command) {
                case 249, 252 -> in.readUnsignedByte();
                case 250, 253 -> in.readUnsignedShort();
                default -> in.readInt();
            };
            if (offset < 0 || length < 0) throw new IOException("Invalid GDIFF copy");
            source.seek(offset);
            while (length > 0) {
                ByteBuffer target = ByteBuffer.wrap(buffer, 0, Math.min(buffer.length, length));
                int n = source.read(target);
                if (n <= 0) throw new EOFException("Truncated GDIFF source");
                out.write(buffer, 0, n);
                length -= n;
            }
        }
    }

    private static void append(DataInputStream in, OutputStream out, int length, byte[] buffer) throws IOException {
        if (length < 0) throw new IOException("Invalid GDIFF literal length");
        while (length > 0) {
            int n = Math.min(buffer.length, length);
            in.readFully(buffer, 0, n);
            out.write(buffer, 0, n);
            length -= n;
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 3) throw new IllegalArgumentException("Expected source, patch and output paths");
        new GDiffPatcher().patch(new File(args[0]), new File(args[1]), new File(args[2]));
    }
}
