package net.minecraftforge.fml.repackage.com.nothome.delta;

import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;

/** A seekable input for Forge's GDIFF patcher. */
public interface SeekableSource extends Closeable {
    void seek(long position) throws IOException;
    int read(ByteBuffer target) throws IOException;
}
