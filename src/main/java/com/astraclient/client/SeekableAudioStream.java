package com.astraclient.client;

import net.minecraft.client.sound.AudioStream;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;

public class SeekableAudioStream implements AudioStream {
    private final AudioStream delegate;
    private final AudioFormat format;
    private final int bytesPerSample;
    private int samplesToSkip;
    private boolean skipActive;

    public SeekableAudioStream(AudioStream delegate) {
        this.delegate = delegate;
        this.format = delegate.getFormat();
        this.bytesPerSample = format.getFrameSize();
    }

    public void skipSamples(int samples) {
        this.samplesToSkip = Math.max(0, samples);
        this.skipActive = this.samplesToSkip > 0;
    }

    @Override
    public AudioFormat getFormat() {
        return format;
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        if (!skipActive) {
            return delegate.read(size);
        }

        int bytesToSkip = samplesToSkip * bytesPerSample;
        int totalSkipped = 0;

        while (totalSkipped < bytesToSkip) {
            int remaining = bytesToSkip - totalSkipped;
            int readSize = Math.min(size, Math.max(4096, remaining));
            ByteBuffer buf = delegate.read(readSize);
            if (buf == null || !buf.hasRemaining()) {
                break;
            }
            int bufBytes = buf.remaining();
            if (totalSkipped + bufBytes <= bytesToSkip) {
                totalSkipped += bufBytes;
            } else {
                int excess = (totalSkipped + bufBytes) - bytesToSkip;
                buf.position(buf.position() + bufBytes - excess);
                totalSkipped = bytesToSkip;
            }
        }

        samplesToSkip = 0;
        skipActive = false;

        return delegate.read(size);
    }

    @Override
    public void close() throws IOException {
        delegate.close();
    }
}
