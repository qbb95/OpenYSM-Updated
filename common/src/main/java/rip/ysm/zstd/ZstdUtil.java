package rip.ysm.zstd;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

import static sun.misc.Unsafe.ARRAY_BYTE_BASE_OFFSET;

public final class ZstdUtil {

    private ZstdUtil() {}

    public static byte[] compress(byte[] input, int level) {
        return compress(input, 0, input.length, level);
    }

    public static byte[] compress(byte[] input, int inputOffset, int inputLength, int level) {
        if (level < 3 || level > 4) {
            level = 3;
        }
        CompressionParameters parameters = CompressionParameters.compute(level, -1);
        ZstdCompressor compressor = new ZstdCompressor();
        byte[] buffer = new byte[compressor.maxCompressedLength(inputLength)];
        long inputAddress = ARRAY_BYTE_BASE_OFFSET + inputOffset;
        long inputLimit = inputAddress + inputLength;
        long outputAddress = ARRAY_BYTE_BASE_OFFSET;
        long outputLimit = outputAddress + buffer.length;

        long output = outputAddress;
        output += ZstdFrameCompressor.writeMagic(buffer, output, outputLimit);
        output += ZstdFrameCompressor.writeFrameHeader(buffer, output, outputLimit, inputLength, parameters.getWindowSize());
        output += ZstdFrameCompressor.compressFrame(input, inputAddress, inputLimit, buffer, output, outputLimit, parameters);
//        output += ZstdFrameCompressor.writeChecksum(buffer, output, outputLimit, input, inputAddress, inputLimit);

        int compressedSize = (int) (output - outputAddress);
        if (compressedSize == buffer.length) {
            return buffer;
        }
        byte[] result = new byte[compressedSize];
        System.arraycopy(buffer, 0, result, 0, compressedSize);
        return result;
    }

    public static byte[] decompress(byte[] input) {
        return decompress(input, 0, input.length);
    }

    public static byte[] decompress(byte[] input, int offset, int length) {
        return decompress(input, offset, length, null).bytes();
    }

    public record Decoded(byte[] bytes, int length) {}

    /** One scratch instance per parser thread. Consume each result before decoding again. */
    public static final class Scratch {
        private static final int MAX_RETAINED = 8 * 1024 * 1024;
        private byte[] buffer = new byte[0];

        private byte[] output(int size) {
            if (size > MAX_RETAINED) return new byte[size];
            if (buffer.length < size) {
                buffer = new byte[Math.max(size, Math.min(MAX_RETAINED, buffer.length * 2))];
            }
            return buffer;
        }
    }

    public static Decoded decompress(byte[] input, int offset, int length, Scratch scratch) {
        ZstdDecompressor decompressor = new ZstdDecompressor();
        long size = decompressor.getDecompressedSize(input, offset, length);
        if (size >= 0) {
            int expected = Math.toIntExact(size);
            byte[] output = scratch == null ? new byte[expected] : scratch.output(expected);
            int actual = decompressor.decompress(input, offset, length, output, 0, expected);
            if (actual != expected) throw new MalformedInputException(offset, "Unexpected decompressed size");
            return new Decoded(output, actual);
        }
        try (ZstdInputStream in = new ZstdInputStream(new ByteArrayInputStream(input, offset, length))) {
            TrimmableByteArrayOutputStream baos = new TrimmableByteArrayOutputStream(Math.max(64 * 1024, length * 2));
            byte[] buf = new byte[64 * 1024];
            int read;
            while ((read = in.read(buf)) != -1) {
                baos.write(buf, 0, read);
            }
            byte[] output = baos.toTrimmedArray();
            return new Decoded(output, output.length);
        } catch (IOException e) {
            throw new MalformedInputException(0, e.getMessage());
        }
    }

    private static final class TrimmableByteArrayOutputStream extends ByteArrayOutputStream {
        TrimmableByteArrayOutputStream(int size) {
            super(size);
        }

        byte[] toTrimmedArray() {
            if (count == buf.length) {
                return buf;
            }
            return Arrays.copyOf(buf, count);
        }
    }
}
